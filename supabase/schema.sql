-- MEENA TIPS isolated schema.
-- Apply in the existing Supabase project (the same project used by IDEAS APP).
-- All MEENA TIPS objects use dedicated names and do not alter IDEAS APP tables.

create extension if not exists pgcrypto with schema extensions;

create table if not exists public.meena_admins (
  user_id uuid primary key references auth.users(id) on delete cascade,
  created_at timestamptz not null default now()
);

create table if not exists public.tip_days (
  id uuid primary key default gen_random_uuid(),
  tip_date date not null unique,
  title text not null default 'Daily Tips',
  is_published boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.match_tips (
  id uuid primary key default gen_random_uuid(),
  tip_day_id uuid not null references public.tip_days(id) on delete cascade,
  home_team text not null,
  away_team text not null,
  competition text,
  kickoff_at timestamptz,
  prediction text not null,
  odds numeric(10,2) not null check (odds > 1),
  result text not null default 'PENDING' check (result in ('PENDING','WON','LOST')),
  sort_order integer not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists match_tips_day_idx
  on public.match_tips(tip_day_id, sort_order);

create table if not exists public.daily_access (
  id boolean primary key default true check (id = true),
  password_hash text not null,
  updated_at timestamptz not null default now(),
  updated_by uuid references auth.users(id)
);

alter table public.meena_admins enable row level security;
alter table public.tip_days enable row level security;
alter table public.match_tips enable row level security;
alter table public.daily_access enable row level security;

-- Security-definer helper avoids recursive RLS checks on meena_admins.
create or replace function public.meena_is_admin()
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1 from public.meena_admins a where a.user_id = auth.uid()
  );
$$;

revoke all on function public.meena_is_admin() from public;
grant execute on function public.meena_is_admin() to authenticated;

drop policy if exists "MEENA admins read own admin membership" on public.meena_admins;
create policy "MEENA admins read own admin membership"
on public.meena_admins for select to authenticated
using (user_id = auth.uid());

drop policy if exists "MEENA admins manage tip days" on public.tip_days;
create policy "MEENA admins manage tip days"
on public.tip_days for all to authenticated
using (public.meena_is_admin())
with check (public.meena_is_admin());

drop policy if exists "MEENA admins manage match tips" on public.match_tips;
create policy "MEENA admins manage match tips"
on public.match_tips for all to authenticated
using (public.meena_is_admin())
with check (public.meena_is_admin());

-- No direct access to password hashes or customer data tables.
revoke all on public.daily_access from anon, authenticated;
revoke all on public.tip_days from anon, authenticated;
revoke all on public.match_tips from anon, authenticated;
revoke all on public.meena_admins from anon, authenticated;

-- PostgREST table privileges are required in addition to RLS policies.
-- RLS still limits these table operations to the allowlisted admin.
grant select on public.meena_admins to authenticated;
grant select, insert, update, delete on public.tip_days to authenticated;
grant select, insert, update, delete on public.match_tips to authenticated;

-- Customer app calls this RPC. The current password is checked on every request,
-- so replacing it immediately invalidates the previous password.
create or replace function public.meena_customer_get_tips(p_password text)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_hash text;
  v_result jsonb;
begin
  select password_hash into v_hash
  from public.daily_access where id = true;

  if v_hash is null or p_password is null
     or extensions.crypt(p_password, v_hash) <> v_hash then
    raise exception 'Invalid daily password';
  end if;

  select coalesce(jsonb_agg(
    jsonb_build_object(
      'id', d.id,
      'tip_date', d.tip_date,
      'title', d.title,
      'tips', coalesce((
        select jsonb_agg(jsonb_build_object(
          'id', t.id,
          'home_team', t.home_team,
          'away_team', t.away_team,
          'competition', t.competition,
          'kickoff_at', t.kickoff_at,
          'prediction', t.prediction,
          'odds', t.odds,
          'result', t.result,
          'sort_order', t.sort_order
        ) order by t.sort_order, t.created_at)
        from public.match_tips t where t.tip_day_id = d.id
      ), '[]'::jsonb)
    ) order by d.tip_date desc
  ), '[]'::jsonb)
  into v_result
  from public.tip_days d
  where d.is_published = true;

  return v_result;
end;
$$;

-- Admin rotates the one shared customer password. Only an allowlisted admin
-- authenticated with Supabase Auth can call this function.
create or replace function public.meena_set_daily_password(p_new_password text)
returns void
language plpgsql
security definer
set search_path = public, extensions
as $$
begin
  if auth.uid() is null or not public.meena_is_admin() then
    raise exception 'Admin access required';
  end if;

  if p_new_password is null or length(trim(p_new_password)) < 6 then
    raise exception 'Password must contain at least 6 characters';
  end if;

  insert into public.daily_access(id, password_hash, updated_at, updated_by)
  values (true, extensions.crypt(p_new_password, extensions.gen_salt('bf')), now(), auth.uid())
  on conflict (id) do update
    set password_hash = excluded.password_hash,
        updated_at = excluded.updated_at,
        updated_by = excluded.updated_by;
end;
$$;

revoke all on function public.meena_customer_get_tips(text) from public;
grant execute on function public.meena_customer_get_tips(text) to anon, authenticated;
revoke all on function public.meena_set_daily_password(text) from public;
grant execute on function public.meena_set_daily_password(text) to authenticated;

-- ONE-TIME ADMIN SETUP:
-- 1. Create the admin's account using Supabase Auth.
-- 2. Find that account's UUID in Authentication -> Users.
-- 3. Run this in SQL Editor, replacing the placeholder:
--    insert into public.meena_admins(user_id)
--    values ('PASTE-ADMIN-AUTH-USER-UUID-HERE');
-- 4. Sign into the Admin app and set the first shared customer password.
