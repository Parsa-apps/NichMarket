-- NichMarket / Supabase initial schema
-- Apply in Supabase SQL Editor after creating a project.
-- Security model: user-owned rows are isolated by RLS; entitlements are service-role only.

create extension if not exists pgcrypto;

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  display_name text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.question_bank_releases (
  id uuid primary key default gen_random_uuid(),
  bank_slug text not null,
  version integer not null check (version > 0),
  checksum_sha256 text not null check (checksum_sha256 ~ '^[a-fA-F0-9]{64}$'),
  storage_path text not null,
  status text not null default 'draft' check (status in ('draft','published','retired')),
  published_at timestamptz,
  created_at timestamptz not null default now(),
  unique (bank_slug, version)
);

create table if not exists public.bookmarks (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  pack_id text not null,
  question_id integer not null,
  created_at timestamptz not null default now(),
  unique (user_id, pack_id, question_id)
);

create table if not exists public.exam_attempts (
  id uuid primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  pack_id text not null,
  pack_title text not null,
  bank_version integer,
  completed_at bigint not null,
  correct_count integer not null check (correct_count >= 0),
  wrong_count integer not null check (wrong_count >= 0),
  blank_count integer not null check (blank_count >= 0),
  total_count integer not null check (total_count >= 0),
  spent_seconds integer not null check (spent_seconds >= 0),
  answers jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);

create table if not exists public.purchase_entitlements (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  store text not null check (store in ('myket')),
  product_id text not null,
  purchase_token_hash text not null,
  status text not null check (status in ('active','revoked','refunded','expired')),
  verified_at timestamptz not null default now(),
  expires_at timestamptz,
  created_at timestamptz not null default now(),
  unique (store, purchase_token_hash)
);

create table if not exists public.admin_roles (
  user_id uuid primary key references auth.users(id) on delete cascade,
  role text not null check (role in ('owner','editor','support')),
  created_at timestamptz not null default now()
);

create index if not exists idx_bookmarks_user on public.bookmarks(user_id);
create index if not exists idx_attempts_user_date on public.exam_attempts(user_id, completed_at desc);
create index if not exists idx_entitlements_user_status on public.purchase_entitlements(user_id, status);
create index if not exists idx_bank_release_publication on public.question_bank_releases(status, published_at desc);

create or replace function public.is_admin()
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1 from public.admin_roles
    where user_id = auth.uid()
  );
$$;

alter table public.profiles enable row level security;
alter table public.question_bank_releases enable row level security;
alter table public.bookmarks enable row level security;
alter table public.exam_attempts enable row level security;
alter table public.purchase_entitlements enable row level security;
alter table public.admin_roles enable row level security;

drop policy if exists "profile_select_own" on public.profiles;
create policy "profile_select_own" on public.profiles for select to authenticated
using (id = auth.uid() or public.is_admin());
drop policy if exists "profile_insert_own" on public.profiles;
create policy "profile_insert_own" on public.profiles for insert to authenticated
with check (id = auth.uid());
drop policy if exists "profile_update_own" on public.profiles;
create policy "profile_update_own" on public.profiles for update to authenticated
using (id = auth.uid() or public.is_admin())
with check (id = auth.uid() or public.is_admin());

drop policy if exists "published_banks_read" on public.question_bank_releases;
create policy "published_banks_read" on public.question_bank_releases for select to anon, authenticated
using (status = 'published' or public.is_admin());
drop policy if exists "admins_manage_banks" on public.question_bank_releases;
create policy "admins_manage_banks" on public.question_bank_releases for all to authenticated
using (public.is_admin()) with check (public.is_admin());

drop policy if exists "bookmarks_own_all" on public.bookmarks;
create policy "bookmarks_own_all" on public.bookmarks for all to authenticated
using (user_id = auth.uid() or public.is_admin())
with check (user_id = auth.uid() or public.is_admin());

drop policy if exists "attempts_own_all" on public.exam_attempts;
create policy "attempts_own_all" on public.exam_attempts for all to authenticated
using (user_id = auth.uid() or public.is_admin())
with check (user_id = auth.uid() or public.is_admin());

drop policy if exists "entitlements_read_own" on public.purchase_entitlements;
create policy "entitlements_read_own" on public.purchase_entitlements for select to authenticated
using (user_id = auth.uid() or public.is_admin());
-- Deliberately no client INSERT/UPDATE/DELETE policy for purchase_entitlements.
-- Only a trusted server/Edge Function using service_role may write verified entitlements.

drop policy if exists "admin_roles_read_self" on public.admin_roles;
create policy "admin_roles_read_self" on public.admin_roles for select to authenticated
using (user_id = auth.uid());

-- Create profile automatically after successful signup.
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  insert into public.profiles (id, display_name)
  values (new.id, nullif(new.raw_user_meta_data ->> 'display_name', ''))
  on conflict (id) do nothing;
  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
after insert on auth.users
for each row execute procedure public.handle_new_user();


-- Private storage bucket: only published releases are readable by app clients.
insert into storage.buckets (id, name, public)
values ('question-banks', 'question-banks', false)
on conflict (id) do nothing;

drop policy if exists "published_question_banks_read" on storage.objects;
create policy "published_question_banks_read" on storage.objects for select to anon, authenticated
using (
  bucket_id = 'question-banks'
  and exists (
    select 1 from public.question_bank_releases r
    where r.storage_path = name and r.status = 'published'
  )
);

drop policy if exists "admins_manage_question_banks" on storage.objects;
create policy "admins_manage_question_banks" on storage.objects for all to authenticated
using (bucket_id = 'question-banks' and public.is_admin())
with check (bucket_id = 'question-banks' and public.is_admin());

-- Publish one immutable release and retire the previous release atomically.
create or replace function public.publish_question_bank_release(release_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  target_slug text;
begin
  if not public.is_admin() then
    raise exception 'admin access required';
  end if;

  select bank_slug into target_slug
  from public.question_bank_releases
  where id = release_id and status in ('draft','published');

  if target_slug is null then
    raise exception 'release not found';
  end if;

  update public.question_bank_releases
  set status = 'retired'
  where bank_slug = target_slug and status = 'published' and id <> release_id;

  update public.question_bank_releases
  set status = 'published', published_at = now()
  where id = release_id;
end;
$$;

revoke all on function public.publish_question_bank_release(uuid) from public;
grant execute on function public.publish_question_bank_release(uuid) to authenticated;
