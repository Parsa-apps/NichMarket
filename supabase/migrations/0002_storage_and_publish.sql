-- NichMarket Supabase migration 0002
-- Run after 0001_initial_schema.sql in the Supabase SQL Editor.

insert into storage.buckets (id, name, public)
values ('question-banks', 'question-banks', false)
on conflict (id) do nothing;

drop policy if exists "published_question_banks_read" on storage.objects;
create policy "published_question_banks_read"
on storage.objects for select to anon, authenticated
using (
  bucket_id = 'question-banks'
  and exists (
    select 1
    from public.question_bank_releases r
    where r.storage_path = name
      and r.status = 'published'
  )
);

drop policy if exists "admins_manage_question_banks" on storage.objects;
create policy "admins_manage_question_banks"
on storage.objects for all to authenticated
using (bucket_id = 'question-banks' and public.is_admin())
with check (bucket_id = 'question-banks' and public.is_admin());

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
  where id = release_id and status in ('draft', 'published');

  if target_slug is null then
    raise exception 'release not found';
  end if;

  update public.question_bank_releases
  set status = 'retired'
  where bank_slug = target_slug
    and status = 'published'
    and id <> release_id;

  update public.question_bank_releases
  set status = 'published', published_at = now()
  where id = release_id;
end;
$$;

revoke all on function public.publish_question_bank_release(uuid) from public;
grant execute on function public.publish_question_bank_release(uuid) to authenticated;
