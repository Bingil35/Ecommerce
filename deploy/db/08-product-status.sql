-- Compatibility migration for the current backend ProductStatus enum.
-- The original idea schema in file 01 contains only ACTIVE and INACTIVE,
-- while the backend also queries/inserts PENDING and REJECTED.
-- Run this file by itself before sample file 09. Keep outside a transaction:
-- PostgreSQL requires newly added enum values to commit before they are used.

ALTER TYPE product_status_enum ADD VALUE IF NOT EXISTS 'PENDING' BEFORE 'ACTIVE';
ALTER TYPE product_status_enum ADD VALUE IF NOT EXISTS 'REJECTED' BEFORE 'ACTIVE';
