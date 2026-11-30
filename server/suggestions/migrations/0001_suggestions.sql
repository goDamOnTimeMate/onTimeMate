CREATE TABLE suggestions (
    request_id TEXT PRIMARY KEY NOT NULL,
    message TEXT NOT NULL CHECK(length(message) BETWEEN 1 AND 2000),
    received_at INTEGER NOT NULL DEFAULT (unixepoch())
);

CREATE INDEX suggestions_received_at ON suggestions(received_at);
