BEGIN;

DO $preflight$
DECLARE
    expected_table text;
BEGIN
    IF pg_catalog.to_regclass('public.zonepulse_migration_history') IS NULL THEN
        RAISE EXCEPTION 'Run 20261205185000_zonepulse_migration_history.sql first';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM public.zonepulse_migration_history
        WHERE version = '20261205190000'
    ) THEN
        RAISE EXCEPTION 'Run and verify 20261205190000_operator_accounts.sql first';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.zonepulse_migration_history
        WHERE version = '20261205193000'
    ) THEN
        RAISE EXCEPTION 'This migration is already recorded; do not rerun it';
    END IF;

    FOREACH expected_table IN ARRAY ARRAY[
        'operator_profiles',
        'operator_favorites',
        'community_reviews',
        'community_reports',
        'community_appeals'
    ]
    LOOP
        IF NOT EXISTS (
            SELECT 1
            FROM pg_catalog.pg_class AS c
            JOIN pg_catalog.pg_namespace AS n ON n.oid = c.relnamespace
            WHERE n.nspname = 'public'
              AND c.relname = expected_table
              AND c.relkind IN ('r', 'p')
              AND c.relrowsecurity
        ) THEN
            RAISE EXCEPTION
                'Expected RLS-enabled table public.% is missing; inspect before hardening',
                expected_table;
        END IF;
    END LOOP;
END;
$preflight$;

revoke all on public.operator_profiles from public, anon, authenticated;
grant select (id, operator_name, avatar_id)
    on public.operator_profiles to anon, authenticated;

revoke all on public.operator_favorites from public, anon, authenticated;
grant select, insert, update, delete
    on public.operator_favorites to authenticated;

revoke all on public.community_reviews from public, anon, authenticated;
grant select (
    id,
    user_id,
    content_type,
    content_id,
    rating,
    comment,
    status,
    created_at,
    updated_at
) on public.community_reviews to anon, authenticated;

revoke all on public.community_reports from public, anon, authenticated;
grant select on public.community_reports to authenticated;
grant insert (reporter_id, review_id, reason_category, details)
    on public.community_reports to authenticated;

drop policy if exists "Users submit reports under their own identity"
    on public.community_reports;
create policy "Users submit reports under their own identity"
    on public.community_reports for insert
    to authenticated
    with check ((select auth.uid()) = reporter_id);

drop policy if exists "Only permanent users may report"
    on public.community_reports;
create policy "Only permanent users may report"
    on public.community_reports as restrictive for insert
    to authenticated
    with check (
        coalesce((select (auth.jwt() ->> 'is_anonymous')::boolean), true) is false
        and exists (
            select 1
            from public.community_reviews as review
            where review.id = community_reports.review_id
              and review.status = 'PUBLISHED'
              and review.user_id <> (select auth.uid())
        )
    );

revoke all on public.community_appeals from public, anon, authenticated;
grant select on public.community_appeals to authenticated;
grant insert (user_id, moderation_action_id, statement)
    on public.community_appeals to authenticated;

drop policy if exists "Users submit appeals for themselves"
    on public.community_appeals;
create policy "Users submit appeals for themselves"
    on public.community_appeals for insert
    to authenticated
    with check ((select auth.uid()) = user_id);

drop policy if exists "Only permanent users may appeal"
    on public.community_appeals;
create policy "Only permanent users may appeal"
    on public.community_appeals as restrictive for insert
    to authenticated
    with check (
        coalesce((select (auth.jwt() ->> 'is_anonymous')::boolean), true) is false
        and exists (
            select 1
            from public.community_reviews as review
            where review.id = community_appeals.moderation_action_id
              and review.user_id = (select auth.uid())
              and review.status in ('REJECTED', 'REMOVED')
        )
    );

INSERT INTO public.zonepulse_migration_history (version, migration_name)
VALUES ('20261205193000', 'operator_accounts_access_hardening');

COMMIT;
