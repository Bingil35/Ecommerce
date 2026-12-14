-- Baseline for an empty database, without historical data cleanup.
CREATE UNIQUE INDEX IF NOT EXISTS uq_reviewreplies_review_id ON reviewreplies (review_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_conversations_customer_shop ON conversations (customer_id, shop_id);
