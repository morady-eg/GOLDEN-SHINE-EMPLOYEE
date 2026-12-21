-- CURRENT RULE RECORD: supersedes the Dec 11, 2026 advance guard; deployed Dec 13, 2026.
-- Only stages 0 and 1 (pending) and 2 (approved) count toward one advance per Cairo day.
-- The transaction below is the exact deployed payload (3,641 bytes, excluding this header).
-- SHA-256 of payload: b40e64ec1124e197886d4255624e2c42f19d41e806e16021e8cf746a84aa0c36
-- This is a one-time transition from the recorded Dec 11 definitions, not an idempotent installer.
-- It fails closed if the function, trigger, or index do not match that starting state.
-- On an already migrated project, a rerun is expected to stop and roll back, not reapply the rule.
-- Do not run it to inspect the live rule, and do not remove the precondition checks.

begin;
set local lock_timeout = '5s';
set local search_path = pg_catalog, public;
lock table public.chain_requests in share row exclusive mode;

do $migration$
declare
  v_stages constant text := '0, 1, 2';
  v_body constant text := $record$
begin
  if new.kind = 'advance' then
    if exists (
      select 1 from public.chain_requests c
      where c.employee_id = new.employee_id
        and c.kind = 'advance'
        and (c.created_at at time zone 'Africa/Cairo')::date = (new.created_at at time zone 'Africa/Cairo')::date
    ) then
      raise exception 'advance_twice_today' using errcode = '23505';
    end if;
  end if;
  return new;
end;
$record$;
  v_fn oid := to_regprocedure('public.chain_one_advance_per_day()');
  v_idx oid := to_regclass('public.chain_requests_one_advance_per_day');
  v_indexdef text;
begin
  if not exists (
    select 1 from pg_proc p join pg_language l on l.oid = p.prolang
    where p.oid = v_fn and p.prosrc = v_body
      and p.prorettype = 'pg_catalog.trigger'::regtype
      and l.lanname = 'plpgsql' and not p.prosecdef
      and p.provolatile = 'v' and p.proconfig is null
  ) then
    raise exception 'Advance guard does not match the recorded function. No changes applied.';
  end if;

  if not exists (
    select 1 from pg_trigger t
    where t.tgrelid = 'public.chain_requests'::regclass
      and t.tgname = 'chain_one_advance_per_day' and t.tgfoid = v_fn
      and t.tgtype = 7 and t.tgenabled = 'O' and not t.tgisinternal
      and t.tgqual is null and t.tgnargs = 0
  ) then
    raise exception 'Advance trigger registration has changed. No changes applied.';
  end if;

  select pg_get_indexdef(i.indexrelid) into v_indexdef
  from pg_index i
  where i.indexrelid = v_idx and i.indrelid = 'public.chain_requests'::regclass
    and i.indisunique and i.indisvalid and i.indisready and i.indislive
    and i.indnkeyatts = 2 and i.indnatts = 2
    and not exists (select 1 from pg_constraint c where c.conindid = i.indexrelid);
  if v_indexdef is null
     or regexp_replace(v_indexdef, '[[:space:]()]', '', 'g') <> 'CREATEUNIQUEINDEXchain_requests_one_advance_per_dayONpublic.chain_requestsUSINGbtreeemployee_id,created_atATTIMEZONE''Africa/Cairo''::text::dateWHEREkind=''advance''::text'
     or array(select m[1] from regexp_matches(v_indexdef, '''([^'']*)''', 'g') as m) is distinct from array['Africa/Cairo', 'advance'] then
    raise exception 'Advance index is missing, invalid, or differs from the recorded definition. No changes applied.';
  end if;

  execute format($idx$
    create unique index chain_requests_one_advance_per_day_next
      on public.chain_requests (employee_id, ((created_at at time zone 'Africa/Cairo')::date))
      where kind = 'advance' and stage in (%s)
  $idx$, v_stages);

  execute format($ddl$
    create or replace function public.chain_one_advance_per_day()
    returns trigger
    language plpgsql
    as $guard$
    begin
      if new.kind = 'advance' and new.stage in (%1$s) then
        if exists (
          select 1 from public.chain_requests c
          where c.employee_id = new.employee_id
            and c.kind = 'advance'
            and c.stage in (%1$s)
            and (c.created_at at time zone 'Africa/Cairo')::date = (new.created_at at time zone 'Africa/Cairo')::date
        ) then
          raise exception 'advance_twice_today' using errcode = '23505';
        end if;
      end if;
      return new;
    end;
    $guard$;
  $ddl$, v_stages);
end;
$migration$;

drop index public.chain_requests_one_advance_per_day;
alter index public.chain_requests_one_advance_per_day_next rename to chain_requests_one_advance_per_day;
commit;