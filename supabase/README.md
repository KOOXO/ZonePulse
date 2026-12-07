# Supabase database migrations

## Project safety gate

The Supabase dashboard was reported to show `main – PRODUCTION`. Treat that
project as production unless its identity and isolation are independently
confirmed. Do not run these scripts there. Use a separate Supabase Free project
with its own project reference, database, URL, and publishable key for staging.
Do not use a production-derived preview branch as staging unless its data
isolation and plan/cost implications have been explicitly verified.

## Staging migration order

Run each file as a complete script in the Supabase SQL Editor, in this order:

1. `migrations/20261205185000_zonepulse_migration_history.sql`
2. `migrations/20261205190000_operator_accounts.sql`
3. `migrations/20261205193000_operator_accounts_access_hardening.sql`
4. `migrations/20261205194500_operator_accounts_anonymous_first.sql`

Each script runs in a transaction, checks its prerequisites, refuses to run if
its version is already recorded, and records its version only after its DDL
succeeds. The baseline script also refuses to proceed if any expected operator
table or function already exists. If a script fails, do not rerun it blindly:
inspect the migration ledger and object catalog first.

The project did not have Supabase CLI migration metadata when inventoried.
`public.zonepulse_migration_history` is a ZonePulse-owned ledger, not a manually
created replacement for Supabase's internal `supabase_migrations` schema. It is
private to database roles: RLS is enabled and no client role has table grants.
New database changes should be added as a new, timestamped SQL file and applied
once, in order, with a matching ledger insert inside the same transaction.
Never edit a migration after it has been applied; create a follow-up migration.

## Read-only migration status

Run this query only after the first migration has created the ZonePulse ledger.

```sql
SELECT expected.version,
       expected.migration_name,
       history.applied_at,
       history.applied_by,
       CASE WHEN history.version IS NULL THEN 'NOT APPLIED' ELSE 'APPLIED' END AS status
FROM (
    VALUES
        ('20261205185000', 'zonepulse_migration_history'),
        ('20261205190000', 'operator_accounts'),
        ('20261205193000', 'operator_accounts_access_hardening'),
        ('20261205194500', 'operator_accounts_anonymous_first')
) AS expected(version, migration_name)
LEFT JOIN public.zonepulse_migration_history AS history
    ON history.version = expected.version
   AND history.migration_name = expected.migration_name
ORDER BY expected.version;
```

This ledger records manual SQL Editor execution. It does not claim that a
migration is successful until the matching post-migration schema, grants, RLS
policies, and behavior have also been independently verified.

## Local validation coverage

The four scripts were run in order against an isolated PGlite PostgreSQL-WASM
instance with test-only `auth.users`, `auth.uid()`, and `auth.jwt()` definitions.
Checks covered anonymous profile creation, case-insensitive name conflicts,
per-user favorite isolation and forged-owner rejection, private profile-column
grants, pending-review visibility, direct moderation-status and ban writes,
moderation-field visibility, anonymous report/appeal rejection, and second-run
refusal for every script. All passed in that local harness.

This is PostgreSQL SQL/runtime validation, not a full Supabase local stack:
the Auth schema/functions were compatibility stubs, and there was no live
Supabase project migration or PostgREST integration test. Run the same
post-migration checks on a separate Free staging project before considering
the migrations approved for deployment.
