ALTER TABLE books ADD COLUMN archived_at timestamptz;
ALTER TABLE books ADD COLUMN pdf_key uuid;
ALTER TABLE books ADD COLUMN pdf_pages integer CHECK (pdf_pages BETWEEN 1 AND 500);

CREATE TABLE borrowing_policy (
    id integer PRIMARY KEY CHECK (id = 1),
    duration_days integer NOT NULL CHECK (duration_days BETWEEN 1 AND 365),
    alternate_days integer CHECK (alternate_days BETWEEN 1 AND 365),
    max_books integer NOT NULL CHECK (max_books BETWEEN 1 AND 100),
    extension_enabled boolean NOT NULL,
    extension_fee integer NOT NULL CHECK (extension_fee >= 0)
);
INSERT INTO borrowing_policy VALUES (1, 7, 14, 3, true, 5000);

CREATE TABLE loans (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    member_id varchar(254) NOT NULL REFERENCES app_users(email),
    book_id varchar(100) NOT NULL REFERENCES books(id),
    started_at timestamptz NOT NULL,
    due_at timestamptz NOT NULL CHECK (due_at > started_at),
    returned_at timestamptz,
    extended boolean NOT NULL DEFAULT false
);
CREATE INDEX loans_open_by_book ON loans(book_id, due_at) WHERE returned_at IS NULL;
CREATE INDEX loans_open_by_member ON loans(member_id, due_at) WHERE returned_at IS NULL;
CREATE INDEX loans_history_by_member ON loans(member_id, id DESC);

CREATE TABLE book_queue (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    member_id varchar(254) NOT NULL REFERENCES app_users(email),
    book_id varchar(100) NOT NULL REFERENCES books(id),
    joined_at timestamptz NOT NULL,
    claim_until timestamptz,
    UNIQUE (member_id, book_id)
);
CREATE INDEX book_queue_fifo ON book_queue(book_id, id);

CREATE TABLE loan_extensions (
    loan_id bigint PRIMARY KEY REFERENCES loans(id),
    fee_rupiah integer NOT NULL CHECK (fee_rupiah >= 0),
    new_due_at timestamptz NOT NULL,
    confirmed_at timestamptz NOT NULL
);

CREATE TABLE saved_books (
    member_id varchar(254) NOT NULL REFERENCES app_users(email),
    book_id varchar(100) NOT NULL REFERENCES books(id),
    PRIMARY KEY (member_id, book_id)
);

CREATE TABLE reading_progress (
    member_id varchar(254) NOT NULL REFERENCES app_users(email),
    book_id varchar(100) NOT NULL REFERENCES books(id),
    page integer NOT NULL CHECK (page > 0),
    updated_at timestamptz NOT NULL,
    PRIMARY KEY (member_id, book_id)
);

CREATE TABLE reading_schedules (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    member_id varchar(254) NOT NULL REFERENCES app_users(email),
    book_id varchar(100) NOT NULL REFERENCES books(id),
    starts_at timestamptz NOT NULL,
    duration_minutes integer NOT NULL CHECK (duration_minutes BETWEEN 1 AND 480),
    reminder_minutes integer CHECK (reminder_minutes IN (5, 10, 30)),
    target varchar(150) NOT NULL
);
CREATE INDEX reading_schedules_by_member ON reading_schedules(member_id, starts_at);

CREATE TABLE book_reviews (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    member_id varchar(254) NOT NULL REFERENCES app_users(email),
    book_id varchar(100) NOT NULL REFERENCES books(id),
    body varchar(1000) NOT NULL CHECK (length(btrim(body)) > 0),
    created_at timestamptz NOT NULL
);
CREATE INDEX book_reviews_by_book ON book_reviews(book_id, id DESC);

CREATE TABLE notifications (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    member_id varchar(254) NOT NULL REFERENCES app_users(email),
    event_key varchar(180) NOT NULL,
    kind varchar(24) NOT NULL,
    book_id varchar(100) NOT NULL REFERENCES books(id),
    target_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL,
    read_at timestamptz,
    UNIQUE (member_id, event_key)
);
CREATE INDEX notifications_by_member ON notifications(member_id, id DESC);
