CREATE TABLE queue_joins (
    queue_id bigint PRIMARY KEY,
    joined_at timestamptz NOT NULL
);

INSERT INTO queue_joins (queue_id, joined_at)
    SELECT id, joined_at FROM book_queue;

CREATE INDEX queue_joins_by_date ON queue_joins (joined_at);
CREATE INDEX queue_ready_by_date ON notifications (created_at) WHERE kind = 'QUEUE_READY';

CREATE FUNCTION record_queue_join() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO queue_joins (queue_id, joined_at) VALUES (NEW.id, NEW.joined_at)
    ON CONFLICT (queue_id) DO NOTHING;
    RETURN NEW;
END;
$$;

CREATE TRIGGER record_queue_join_after_insert AFTER INSERT ON book_queue
    FOR EACH ROW EXECUTE FUNCTION record_queue_join();
