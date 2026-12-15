CREATE TABLE IF NOT EXISTS batch (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    filename TEXT NOT NULL,
    uploaded_at INTEGER NOT NULL,
    total INTEGER NOT NULL,
    valid_count INTEGER NOT NULL,
    invalid_count INTEGER NOT NULL,
    CHECK (total = valid_count + invalid_count)
);
CREATE INDEX IF NOT EXISTS batch_time ON batch(uploaded_at DESC, id DESC);

CREATE TABLE IF NOT EXISTS record (
    batch_id INTEGER NOT NULL REFERENCES batch(id) ON DELETE CASCADE,
    row_number INTEGER NOT NULL,
    name TEXT NOT NULL,
    email TEXT NOT NULL,
    department TEXT NOT NULL,
    errors TEXT NOT NULL,
    PRIMARY KEY(batch_id, row_number)
);
