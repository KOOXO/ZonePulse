BEGIN;

DO $preflight$
DECLARE
    object_name text;
BEGIN
    IF pg_catalog.to_regclass('public.zonepulse_migration_history') IS NULL THEN
        RAISE EXCEPTION 'Run 20261205185000_zonepulse_migration_history.sql first';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM public.zonepulse_migration_history
        WHERE version = '20261205185000'
    ) THEN
        RAISE EXCEPTION 'Migration history bootstrap is not recorded';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.zonepulse_migration_history
        WHERE version = '20261205190000'
    ) THEN
        RAISE EXCEPTION 'This migration is already recorded; do not rerun it';
    END IF;

    FOREACH object_name IN ARRAY ARRAY[
        'operator_profiles',
        'reserved_operator_names',
        'operator_favorites',
        'operator_moderators',
        'community_bans',
        'community_reviews',
        'community_reports',
        'community_appeals',
        'moderation_audit'
    ]
    LOOP
        IF pg_catalog.to_regclass('public.' || object_name) IS NOT NULL THEN
            RAISE EXCEPTION
                'Unexpected existing object public.%; inspect the database before applying the base migration',
                object_name;
        END IF;
    END LOOP;

    IF pg_catalog.to_regprocedure('public.reserve_operator_name(text,text)') IS NOT NULL
       OR pg_catalog.to_regprocedure('public.set_operator_avatar(text)') IS NOT NULL
       OR pg_catalog.to_regprocedure('public.submit_community_review(text,text,smallint,text)') IS NOT NULL
       OR pg_catalog.to_regprocedure('public.delete_own_community_review(uuid)') IS NOT NULL
       OR pg_catalog.to_regprocedure('public.request_account_deletion()') IS NOT NULL THEN
        RAISE EXCEPTION
            'An expected operator function already exists; inspect the database before applying the base migration';
    END IF;
END;
$preflight$;

create table public.operator_profiles (
    id uuid primary key references auth.users (id) on delete cascade,
    operator_name text not null,
    operator_name_normalized text generated always as (lower(btrim(operator_name))) stored,
    avatar_id text not null default 'signal'
        check (avatar_id in ('signal', 'recon', 'medic', 'breach')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint operator_name_format check (operator_name ~ '^[A-Za-z0-9_]{3,20}$'),
    constraint operator_name_unique unique (operator_name_normalized)
);

create table public.reserved_operator_names (
    name_normalized text primary key
);

insert into public.reserved_operator_names (name_normalized) values
    ('admin'),
    ('administrator'),
    ('moderator'),
    ('mod'),
    ('official'),
    ('support'),
    ('system'),
    ('zonepulse');

alter table public.reserved_operator_names enable row level security;
revoke all on public.reserved_operator_names from public, anon, authenticated;

alter table public.operator_profiles enable row level security;
revoke all on public.operator_profiles from public, anon, authenticated;
grant select (id, operator_name, avatar_id)
    on public.operator_profiles to anon, authenticated;

create policy "Public operator identity only"
    on public.operator_profiles for select
    to anon, authenticated
    using (true);

create or replace function public.reserve_operator_name(
    requested_name text,
    requested_avatar_id text default 'signal'
)
returns setof public.operator_profiles
language plpgsql
security definer
set search_path = ''
as $$
declare
    normalized_name text := lower(btrim(requested_name));
    current_user_id uuid := auth.uid();
begin
    if current_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    if not exists (
        select 1
        from auth.users as auth_user
        where auth_user.id = current_user_id
          and auth_user.email_confirmed_at is not null
    ) then
        raise exception 'Verified email required' using errcode = '42501';
    end if;

    if normalized_name is null or normalized_name !~ '^[a-z0-9_]{3,20}$' then
        raise exception 'Invalid operator name' using errcode = '22023';
    end if;

    if requested_avatar_id is null
       or requested_avatar_id not in ('signal', 'recon', 'medic', 'breach') then
        raise exception 'Invalid avatar' using errcode = '22023';
    end if;

    if exists (
        select 1
        from public.reserved_operator_names as reserved
        where reserved.name_normalized = normalized_name
    ) then
        raise exception 'Operator name is reserved' using errcode = '23505';
    end if;

    return query
    insert into public.operator_profiles as profile (id, operator_name, avatar_id)
    values (current_user_id, btrim(requested_name), requested_avatar_id)
    on conflict (id) do update
        set operator_name = excluded.operator_name,
            avatar_id = excluded.avatar_id,
            updated_at = now()
    returning profile.*;
end;
$$;

create or replace function public.set_operator_avatar(requested_avatar_id text)
returns setof public.operator_profiles
language plpgsql
security definer
set search_path = ''
as $$
begin
    if auth.uid() is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    if requested_avatar_id not in ('signal', 'recon', 'medic', 'breach') then
        raise exception 'Invalid avatar' using errcode = '22023';
    end if;

    return query
    update public.operator_profiles as profile
       set avatar_id = requested_avatar_id,
           updated_at = now()
     where profile.id = auth.uid()
    returning profile.*;
end;
$$;

revoke all on function public.reserve_operator_name(text, text) from public, anon;
revoke all on function public.set_operator_avatar(text) from public, anon;
grant execute on function public.reserve_operator_name(text, text) to authenticated;
grant execute on function public.set_operator_avatar(text) to authenticated;

create table public.operator_favorites (
    user_id uuid not null references auth.users (id) on delete cascade,
    content_type text not null check (
        content_type in (
            'WEAPON',
            'BLUEPRINT',
            'ATTACHMENT',
            'BUILD',
            'LOADOUT',
            'META_RECOMMENDATION',
            'POI'
        )
    ),
    content_id text not null check (length(btrim(content_id)) between 1 and 160),
    created_at timestamptz not null default now(),
    primary key (user_id, content_type, content_id)
);

alter table public.operator_favorites enable row level security;
revoke all on public.operator_favorites from public, anon, authenticated;
grant select, insert, delete on public.operator_favorites to authenticated;

create policy "Users read their own favorites"
    on public.operator_favorites for select
    to authenticated
    using ((select auth.uid()) = user_id);

create policy "Users add their own favorites"
    on public.operator_favorites for insert
    to authenticated
    with check ((select auth.uid()) = user_id);

create policy "Users remove their own favorites"
    on public.operator_favorites for delete
    to authenticated
    using ((select auth.uid()) = user_id);

create policy "Users update their own favorites"
    on public.operator_favorites for update
    to authenticated
    using ((select auth.uid()) = user_id)
    with check ((select auth.uid()) = user_id);

create table public.operator_moderators (
    user_id uuid primary key references auth.users (id) on delete cascade,
    role text not null check (role in ('MODERATOR', 'ADMIN')),
    created_at timestamptz not null default now()
);

create table public.community_bans (
    user_id uuid primary key references auth.users (id) on delete cascade,
    reason_category text not null,
    starts_at timestamptz not null default now(),
    expires_at timestamptz,
    created_by uuid references auth.users (id) on delete set null,
    created_at timestamptz not null default now(),
    check (expires_at is null or expires_at > starts_at)
);

create table public.community_reviews (
    id uuid primary key default pg_catalog.gen_random_uuid(),
    user_id uuid not null references auth.users (id) on delete cascade,
    content_type text not null check (content_type in ('WEAPON', 'BUILD', 'LOADOUT')),
    content_id text not null check (length(btrim(content_id)) between 1 and 160),
    rating smallint check (rating between 1 and 5),
    comment text check (comment is null or length(btrim(comment)) between 1 and 2000),
    status text not null default 'PENDING'
        check (status in ('PENDING', 'PUBLISHED', 'REJECTED', 'REMOVED')),
    moderation_provider text,
    moderation_rule_version text,
    moderation_reason text,
    reviewed_by uuid references auth.users (id) on delete set null,
    reviewed_at timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint review_has_content check (rating is not null or comment is not null),
    constraint review_unique_per_user unique (user_id, content_type, content_id)
);

create index community_reviews_published_target
    on public.community_reviews (content_type, content_id, created_at desc)
    where status = 'PUBLISHED';

alter table public.community_reviews enable row level security;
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

create policy "Only published community reviews are public"
    on public.community_reviews for select
    to anon, authenticated
    using (status = 'PUBLISHED');

create policy "Users can also read their own pending reviews"
    on public.community_reviews for select
    to authenticated
    using ((select auth.uid()) = user_id);

create table public.community_reports (
    id uuid primary key default pg_catalog.gen_random_uuid(),
    reporter_id uuid not null references auth.users (id) on delete cascade,
    review_id uuid not null references public.community_reviews (id) on delete cascade,
    reason_category text not null
        check (reason_category in ('ABUSE', 'HARASSMENT', 'THREATS', 'HATE', 'SPAM', 'PERSONAL_ATTACK', 'OTHER')),
    details text check (details is null or length(details) <= 1000),
    status text not null default 'OPEN' check (status in ('OPEN', 'REVIEWED', 'DISMISSED', 'ACTIONED')),
    created_at timestamptz not null default now(),
    unique (reporter_id, review_id)
);

alter table public.community_reports enable row level security;
revoke all on public.community_reports from public, anon, authenticated;
grant select on public.community_reports to authenticated;
grant insert (reporter_id, review_id, reason_category, details)
    on public.community_reports to authenticated;

create policy "Users submit reports under their own identity"
    on public.community_reports for insert
    to authenticated
    with check (
        (select auth.uid()) = reporter_id
    );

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

create policy "Users see their own reports"
    on public.community_reports for select
    to authenticated
    using ((select auth.uid()) = reporter_id);

create table public.community_appeals (
    id uuid primary key default pg_catalog.gen_random_uuid(),
    user_id uuid not null references auth.users (id) on delete cascade,
    moderation_action_id uuid not null references public.community_reviews (id) on delete cascade,
    statement text not null check (length(btrim(statement)) between 1 and 2000),
    status text not null default 'PENDING' check (status in ('PENDING', 'UPHELD', 'REVERSED')),
    created_at timestamptz not null default now(),
    reviewed_at timestamptz,
    reviewed_by uuid references auth.users (id) on delete set null
);

alter table public.community_appeals enable row level security;
revoke all on public.community_appeals from public, anon, authenticated;
grant select on public.community_appeals to authenticated;
grant insert (user_id, moderation_action_id, statement)
    on public.community_appeals to authenticated;

create policy "Users submit appeals for themselves"
    on public.community_appeals for insert
    to authenticated
    with check ((select auth.uid()) = user_id);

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

create policy "Users see their own appeals"
    on public.community_appeals for select
    to authenticated
    using ((select auth.uid()) = user_id);

create table public.moderation_audit (
    id bigint generated always as identity primary key,
    action_type text not null,
    actor_id uuid references auth.users (id) on delete set null,
    subject_user_id uuid references auth.users (id) on delete set null,
    review_id uuid references public.community_reviews (id) on delete set null,
    reason_category text not null,
    decision text not null,
    rule_version text,
    created_at timestamptz not null default now()
);

alter table public.operator_moderators enable row level security;
alter table public.community_bans enable row level security;
alter table public.moderation_audit enable row level security;
revoke all on public.operator_moderators, public.community_bans, public.moderation_audit
    from public, anon, authenticated;

create or replace function public.submit_community_review(
    requested_content_type text,
    requested_content_id text,
    requested_rating smallint,
    requested_comment text
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    current_user_id uuid := auth.uid();
    review_id uuid;
begin
    if current_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    if not exists (
        select 1
        from auth.users as auth_user
        join public.operator_profiles as profile on profile.id = auth_user.id
        where auth_user.id = current_user_id
          and auth_user.email_confirmed_at is not null
    ) then
        raise exception 'Verified email and operator profile required' using errcode = '42501';
    end if;

    if exists (
        select 1
        from public.community_bans as ban
        where ban.user_id = current_user_id
          and ban.starts_at <= now()
          and (ban.expires_at is null or ban.expires_at > now())
    ) then
        raise exception 'Community access is restricted' using errcode = '42501';
    end if;

    if requested_content_type not in ('WEAPON', 'BUILD', 'LOADOUT') then
        raise exception 'Unsupported review target' using errcode = '22023';
    end if;

    if requested_content_id is null or length(btrim(requested_content_id)) not between 1 and 160 then
        raise exception 'Review target id is invalid' using errcode = '22023';
    end if;

    if requested_rating is not null and requested_rating not between 1 and 5 then
        raise exception 'Rating must be between 1 and 5' using errcode = '22023';
    end if;

    if requested_comment is not null and length(btrim(requested_comment)) not between 1 and 2000 then
        raise exception 'Comment length is invalid' using errcode = '22023';
    end if;

    insert into public.community_reviews (
        user_id,
        content_type,
        content_id,
        rating,
        comment,
        status
    )
    values (
        current_user_id,
        requested_content_type,
        btrim(requested_content_id),
        requested_rating,
        nullif(btrim(requested_comment), ''),
        'PENDING'
    )
    on conflict (user_id, content_type, content_id) do update
        set rating = excluded.rating,
            comment = excluded.comment,
            status = 'PENDING',
            moderation_provider = null,
            moderation_rule_version = null,
            moderation_reason = null,
            reviewed_by = null,
            reviewed_at = null,
            updated_at = now()
    returning id into review_id;

    return review_id;
end;
$$;

create or replace function public.delete_own_community_review(requested_review_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
    delete from public.community_reviews
    where id = requested_review_id
      and user_id = auth.uid();
end;
$$;

revoke all on function public.submit_community_review(text, text, smallint, text) from public, anon;
revoke all on function public.delete_own_community_review(uuid) from public, anon;
grant execute on function public.submit_community_review(text, text, smallint, text) to authenticated;
grant execute on function public.delete_own_community_review(uuid) to authenticated;

create or replace function public.request_account_deletion()
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
    deleted_users integer;
begin
    if auth.uid() is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    delete from auth.users
    where id = auth.uid();

    get diagnostics deleted_users = row_count;
    if deleted_users <> 1 then
        raise exception 'Account deletion failed' using errcode = 'P0001';
    end if;
end;
$$;

revoke all on function public.request_account_deletion() from public, anon;
grant execute on function public.request_account_deletion() to authenticated;

INSERT INTO public.zonepulse_migration_history (version, migration_name)
VALUES ('20261205190000', 'operator_accounts');

COMMIT;
