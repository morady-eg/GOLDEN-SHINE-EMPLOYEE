-- The counter behind Gold's daily cap. Run once, by the owner, in the SQL editor.
-- Nothing here touches existing data: one new table and one function, and no policy that lets a
-- client read or write it. Only the Edge Function calls gold_spend, with the service role.

create table if not exists public.gold_usage (
  day date not null,
  user_id uuid not null,
  calls int not null default 0,
  primary key (day, user_id)
);

alter table public.gold_usage enable row level security;
revoke all on public.gold_usage from anon, authenticated;

-- Counts one call and says whether it is allowed: 'ok', 'user' (this employee is over his cap) or
-- 'total' (the whole company is over today's ceiling, so the free tier cannot be blown by one person).
create or replace function public.gold_spend(p_user uuid, p_per_user int default 40, p_total int default 800)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare
  v_user int;
  v_total int;
begin
  insert into public.gold_usage (day, user_id, calls)
  values (current_date, p_user, 0)
  on conflict (day, user_id) do nothing;

  select calls into v_user from public.gold_usage where day = current_date and user_id = p_user for update;
  if v_user >= p_per_user then
    return 'user';
  end if;

  select coalesce(sum(calls), 0) into v_total from public.gold_usage where day = current_date;
  if v_total >= p_total then
    return 'total';
  end if;

  update public.gold_usage set calls = calls + 1 where day = current_date and user_id = p_user;
  return 'ok';
end;
$$;

revoke all on function public.gold_spend(uuid, int, int) from anon, authenticated;
