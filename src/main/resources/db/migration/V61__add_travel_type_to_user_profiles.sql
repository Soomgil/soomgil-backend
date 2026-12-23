ALTER TABLE auth.user_profiles
    ADD COLUMN travel_type varchar(4)
    CHECK (travel_type IN ('REST', 'SNAP', 'TREK', 'BITE'));
