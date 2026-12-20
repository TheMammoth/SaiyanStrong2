-- VBT Coach summary: per-user daily quota for the vbt-summary Edge Function.
--
-- One row per (user, UTC day). Only the service role (the Edge Function) touches this table:
-- RLS is on with no policies, and the two functions below are executable by service_role only,
-- so a client can neither read nor reset its own count.

create table if not exists public.vbt_summary_usage (
  user_id uuid not null references auth.users(id) on delete cascade,
  day date not null default (now() at time zone 'utc')::date,
  count integer not null default 0 check (count >= 0),
  primary key (user_id, day)
);

alter table public.vbt_summary_usage enable row level security;

-- Atomically takes one summary from today's quota. Returns true when the user was under
-- [max_per_day] (and the count was incremented), false when the quota is used up.
create or replace function public.consume_vbt_summary_quota(uid uuid, max_per_day integer)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
  new_count integer;
begin
  insert into public.vbt_summary_usage as u (user_id, day, count)
  values (uid, (now() at time zone 'utc')::date, 1)
  on conflict (user_id, day) do update
    set count = u.count + 1
    where u.count < max_per_day
  returning u.count into new_count;
  return new_count is not null;
end;
$$;

-- Gives one back when the model call failed after the quota was taken, so failures don't
-- eat into the user's 30.
create or replace function public.refund_vbt_summary_quota(uid uuid)
returns void
language sql
security definer
set search_path = public
as $$
  update public.vbt_summary_usage
  set count = greatest(count - 1, 0)
  where user_id = uid and day = (now() at time zone 'utc')::date;
$$;

revoke all on function public.consume_vbt_summary_quota(uuid, integer) from public, anon, authenticated;
revoke all on function public.refund_vbt_summary_quota(uuid) from public, anon, authenticated;
grant execute on function public.consume_vbt_summary_quota(uuid, integer) to service_role;
grant execute on function public.refund_vbt_summary_quota(uuid) to service_role;
