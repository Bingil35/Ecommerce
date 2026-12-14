-- INDEX --
-- =========================

-- Products

CREATE INDEX idx_products_shop_status
ON Products(shop_id, status);

CREATE INDEX idx_products_category_status
ON Products(category_id, status);

CREATE INDEX idx_products_brand_id
ON Products(brand_id);


-- Product Media

CREATE INDEX idx_product_media_product_sort
ON ProductMedia(product_id, sort_order);


-- Product Options

CREATE INDEX idx_product_options_product_sort
ON ProductOptions(product_id, sort_order);


-- Product Option Values

CREATE INDEX idx_product_option_values_option_sort
ON ProductOptionValues(product_option_id, sort_order);


-- Product Variants

CREATE INDEX idx_product_variants_product_status
ON ProductVariants(product_id, status);


-- Variant ↔ Option Value

CREATE INDEX idx_variant_option_values_option_value
ON ProductVariantOptionValues(option_value_id);


-- Categories

CREATE INDEX idx_categories_parent_id
ON Categories(parent_id);


-- Reviews

CREATE INDEX idx_reviews_product_created
ON ProductReviews(product_id, created_at DESC);


-- Chat

CREATE INDEX idx_conversations_customer_last_message
ON Conversations(customer_id, last_message_at DESC);

CREATE INDEX idx_conversations_shopowner_last_message
ON Conversations(shop_id, last_message_at DESC);

CREATE INDEX idx_messages_conversation_created
ON Messages(conversation_id, created_at);

CREATE INDEX idx_message_attachments_message
ON MessageAttachments(message_id);
