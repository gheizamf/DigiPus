CREATE TABLE app_users (
    email varchar(254) PRIMARY KEY,
    display_name varchar(120) NOT NULL,
    password_hash varchar(255) NOT NULL,
    role varchar(16) NOT NULL CHECK (role IN ('MEMBER', 'STAFF')),
    email_verified boolean NOT NULL DEFAULT false,
    CONSTRAINT app_users_email_normalized CHECK (email = lower(btrim(email)))
);

CREATE TABLE books (
    id varchar(100) PRIMARY KEY,
    title varchar(200) NOT NULL,
    author varchar(180) NOT NULL,
    category varchar(100) NOT NULL,
    isbn varchar(24),
    synopsis text NOT NULL,
    copies integer NOT NULL CHECK (copies BETWEEN 1 AND 999),
    lending_enabled boolean NOT NULL DEFAULT true
);
