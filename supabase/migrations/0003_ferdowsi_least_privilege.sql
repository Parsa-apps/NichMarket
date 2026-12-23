-- Explicit API grants for the self-hosted Postgres defaults.
-- RLS stays enabled; public clients never write purchase entitlements.
alter table public.purchase_entitlements drop constraint if exists purchase_entitlements_store_check;
alter table public.purchase_entitlements
  add constraint purchase_entitlements_store_check check (store in ('myket','bazaar'));

revoke all on table public.profiles, public.question_bank_releases,
 public.bookmarks, public.exam_attempts, public.purchase_entitlements,
 public.admin_roles from anon, authenticated;
grant usage on schema public to anon, authenticated, service_role;
grant select on public.question_bank_releases to anon;
grant select,insert,update on public.profiles to authenticated;
grant select,insert,update,delete on public.bookmarks to authenticated;
grant select,insert,update on public.exam_attempts to authenticated;
grant select,insert,update,delete on public.question_bank_releases to authenticated;
grant select on public.purchase_entitlements,public.admin_roles to authenticated;
grant all on public.profiles,public.question_bank_releases,public.bookmarks,
 public.exam_attempts,public.purchase_entitlements,public.admin_roles to service_role;
revoke all on function public.is_admin() from public;
grant execute on function public.is_admin() to anon,authenticated,service_role;
revoke all on function public.handle_new_user() from public,anon,authenticated;
grant execute on function public.handle_new_user() to service_role;
revoke all on function public.publish_question_bank_release(uuid) from public,anon;
grant execute on function public.publish_question_bank_release(uuid) to authenticated,service_role;
