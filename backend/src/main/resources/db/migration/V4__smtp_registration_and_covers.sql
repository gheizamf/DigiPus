CREATE TABLE member_registration (
                                     email varchar(254) PRIMARY KEY,
                                     token uuid NOT NULL UNIQUE,
                                     sent_at timestamptz NOT NULL DEFAULT now(),
                                     expires_at timestamptz NOT NULL
);

ALTER TABLE books ADD COLUMN cover_jpeg bytea
    CHECK (octet_length(cover_jpeg) BETWEEN 1 AND 2097152);