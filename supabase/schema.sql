-- MEENA TIPS schema
create extension if not exists pgcrypto;

create table if not exists public.daily_access (
  id uuid primary key default gen_random_uuid(),
  password_hash text not null,
  active_from date not null default current_date,
  active_until date,
  is_active boolean not null default true,
  created_at timestamptz not null default now(),
  created_by uuid references auth.users(id)
);

create unique index if not exists daily_access_one_active
  on public.daily_access (is_active) where is_active = true;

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

create index if not exists match_tips_day_idx on public.match_tips(tip_day_id, sort_order);

alter table public.daily_access enable row level security;
alter table public.tip_days enable row level security;
alter table public.match_tips enable row level security;

-- No direct public table access. Customer password verification and tip retrieval
-- must be performed through carefully validated server-side RPC/Edge Functions.
-- Admin operations require authenticated admin authorization, added after the
-- first admin account is established. Do not expose password hashes to clients.

revoke all on public.daily_access from anon, authenticated;
revoke all on public.tip_days from anon, authenticated;
revoke all on public.match_tips from anon, authenticated;
