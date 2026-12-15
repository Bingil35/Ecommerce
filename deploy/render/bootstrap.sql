-- All baseline DDL and its marker commit together. No SQL in this baseline
-- uses the newly added enum values before commit.
SELECT pg_advisory_xact_lock(1212761);

CREATE TABLE IF NOT EXISTS kala_render_schema (
    version integer PRIMARY KEY
);

SELECT EXISTS (SELECT FROM kala_render_schema WHERE version = 1) AS initialized \gset
\if :initialized
\else
    \ir db/01-enums.sql
    \ir db/02-tables.sql
    \ir db/03-indexes.sql
    \ir db/08-product-status.sql
    \ir db/10-unique-replies-and-conversations.sql
    \ir db/12-chat-product-message.sql
    \ir db/13-product-review-likes.sql
    INSERT INTO kala_render_schema (version) VALUES (1);
\endif
