BEGIN;

DO $preflight$
BEGIN
    IF pg_catalog.to_regclass('public.zonepulse_migration_history') IS NOT NULL THEN
        RAISE EXCEPTION
            'public.zonepulse_migration_history already exists; inspect it before proceeding';
    END IF;
END;
$preflight$;

CREATE TABLE public.zonepulse_migration_history (
    version text PRIMARY KEY
        CHECK (version ~ '^[0-9]{14}$'),
    migration_name text NOT NULL UNIQUE,
    applied_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    applied_by text NOT NULL DEFAULT current_user::text
);

ALTER TABLE public.zonepulse_migration_history ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.zonepulse_migration_history FROM PUBLIC, anon, authenticated;

INSERT INTO public.zonepulse_migration_history (version, migration_name)
VALUES ('20261205185000', 'zonepulse_migration_history');

COMMIT;
