begin;

do $$
begin
  if to_regclass('public.profiles') is null
     or to_regclass('public.conversations') is null then
    raise exception 'Required tables public.profiles or public.conversations are missing.';
  end if;
end $$;

create or replace function public.get_conversation_participant_profiles()
returns table (
  id uuid,
  full_name text,
  role text,
  department text
)
language sql
stable
security definer
set search_path = ''
as $$
  select
    p.id,
    p.full_name,
    p.role,
    p.department
  from public.profiles p
  where p.id = auth.uid()
     or exists (
       select 1
       from public.conversations c
       where (c.student_id = auth.uid() and c.faculty_id = p.id)
          or (c.faculty_id = auth.uid() and c.student_id = p.id)
     );
$$;

revoke all on function public.get_conversation_participant_profiles() from public, anon;
grant execute on function public.get_conversation_participant_profiles() to authenticated;

commit;
