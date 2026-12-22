CREATE TABLE auth.user_footprints (
    user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    region varchar(24) NOT NULL,
    recorded_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, region)
);
