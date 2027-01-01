DO $$
BEGIN
    IF current_user <> 'adfontes_migration'
        OR current_schema <> 'public'
        OR NOT has_schema_privilege('public', 'CREATE')
        OR current_setting('is_superuser') <> 'off' THEN
        RAISE EXCEPTION 'Unexpected Flyway role or schema privileges';
    END IF;
END $$;
