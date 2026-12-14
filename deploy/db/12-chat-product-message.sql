-- Allow product cards as a first-class chat message type.
-- PostgreSQL enum values must be added outside a transaction before use.
ALTER TYPE message_type_enum ADD VALUE IF NOT EXISTS 'PRODUCT';
