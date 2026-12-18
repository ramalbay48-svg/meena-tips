# MEENA TIPS build plan

1. Configure the separate Supabase project URL and anon key as GitHub Actions secrets.
2. Add secure server-side functions for daily-password rotation and customer access verification. Store only password hashes; never return the hash to the customer app.
3. Establish an admin role and enforce it server-side for all tip and password mutations.
4. Build two separate Android packages:
   - MEENA TIPS Customer
   - MEENA TIPS Admin
5. Add CI builds and publish installable APK artifacts.
6. Test password replacement, expiry, tip publishing, combined odds, historical browsing and result settlement.

The schema intentionally denies direct anonymous table access until the secure RPC/Edge Function layer is installed.
