DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema() AND table_name = 'users' AND column_name = 'login_name'
    ) THEN
        LOCK TABLE users IN ACCESS EXCLUSIVE MODE;

        -- Prefer the latest authorization snapshot over an older, locally edited name.
        CREATE TEMP TABLE username_migration ON COMMIT DROP AS
        SELECT id, desired_name,
               row_number() OVER (
                   PARTITION BY desired_name
                   ORDER BY (login_name IS NOT NULL) DESC, profile_event_id DESC NULLS LAST, id
               ) AS priority
        FROM (
            SELECT id, username, login_name, profile_event_id,
                   COALESCE(login_name, username) AS desired_name
            FROM users
        ) names;

        -- Move affected rows out of the way first, including on schemas with a pre-existing unique constraint.
        UPDATE users u
        SET username = '~migration-' || gen_random_uuid()
        FROM username_migration m
        WHERE u.id = m.id AND (m.priority > 1 OR u.username <> m.desired_name);

        UPDATE users u
        SET username = m.desired_name
        FROM username_migration m
        WHERE u.id = m.id AND m.priority = 1 AND u.username <> m.desired_name;

        ALTER TABLE users DROP COLUMN login_name;
    END IF;
END
$$@@
