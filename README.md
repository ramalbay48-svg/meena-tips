# MEENA TIPS

MEENA TIPS is a two-app daily football tips platform.

## Applications
- **Customer app**: enter the current shared daily access password, view today's tips, previous tips, combined odds and settled results.
- **Admin app**: securely sign in, change the daily customer password, create/edit/delete tips, publish daily tips and settle results.

## Design
Midnight navy, emerald green and white.

## Backend
A separate Supabase project is used for MEENA TIPS. Apply `supabase/schema.sql` in the Supabase SQL Editor. Configure the frontend with:
- `VITE_SUPABASE_URL`
- `VITE_SUPABASE_ANON_KEY`

Never put a Supabase service-role key in the app or repository.

## Current status
Project foundation and database schema are being prepared. APK packaging and live Supabase connection require the project URL and public anon key to be configured as GitHub Actions secrets.
