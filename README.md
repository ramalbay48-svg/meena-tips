# MEENA TIPS

MEENA TIPS is a separate two-app Android project:
- **Customer app:** enters the current shared daily password and views published tips, history, combined odds and results.
- **Admin app:** signs in securely, rotates the shared password, creates/edits/deletes match tips, publishes days and settles results.

## Design
Midnight navy, emerald green and white.

## Supabase backend
To avoid requiring another paid Supabase project, MEENA TIPS will use the existing Supabase project already used by IDEAS APP. Its database objects are isolated with MEENA-specific names and policies; this setup does not modify IDEAS APP tables.

The schema is in `supabase/schema.sql`. It must be reviewed and applied once in the existing Supabase project's SQL Editor. Then create the admin's Supabase Auth account and add its UUID to `public.meena_admins` as described at the end of the SQL file.

The customer app retrieves published tips only through a password-checking RPC. The admin can replace the shared password; the previous password stops working immediately.

## Security
- Never put a Supabase service-role or secret key in either APK or in Git.
- Android clients use only the project URL and publishable/anon key.
- Admin operations require a Supabase Auth user UUID allowlisted in `public.meena_admins`.

## Project status
Repository and initial backend schema are in place. The SQL still needs to be applied in Supabase, then the Android Customer and Admin apps and APK build workflow need to be implemented and tested.
