CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ENUMS --
CREATE TYPE user_status_enum AS
ENUM (
	'ACTIVE',   -- Hoạt động --
	'INACTIVE' -- Ngừng hoạt động --
);

CREATE TYPE shop_status_enum AS
ENUM (
	'PENDING', -- Chờ xác nhận --
	'ACTIVE',  -- Hoạt động --
	'CLOSED'   -- Ngừng hoạt động --
);

CREATE TYPE category_status_enum AS
ENUM (
	'ACTIVE',
	'INACTIVE'
);

CREATE TYPE product_status_enum AS
ENUM (
	'ACTIVE',       -- Đang bán --
	'INACTIVE'      -- Ngừng bán - sản phẩm ngừng bán sẽ không thể hiển thị trên Web khách hàng --
);

CREATE TYPE media_type_enum AS
ENUM (
	'IMAGE',
	'VIDEO'
);

CREATE TYPE coupon_status_enum AS
ENUM (
	'ACTIVE',   -- Hoạt động
	'INACTIVE', -- Không hoạt động
	'EXPIRED'   -- Hết hạn
);

CREATE TYPE discount_type_enum AS
ENUM (
	'PERCENTAGE',  -- Phần trăm
	'FIXED_AMOUNT' -- Giá trị cụ thể
);

CREATE TYPE coupon_scope_enum AS
ENUM (
    'PLATFORM',
    'SHOP'
);

CREATE TYPE order_status_enum AS
ENUM (
	'PENDING',    -- Chờ xác nhận --
	'CONFIRMED',  -- Xác nhận --
	'SHIPPING',   -- Đang vận chuyển --
	'DELIVERED',  -- Đã giao --
	'CANCELLED'  -- Đã hủy --
);

CREATE TYPE payment_method_enum AS
ENUM (
	'COD',
	'VNPAY',
	'MOMO'
);

-- Có thể sẽ sử dụng ở bản 2.x
-- CREATE TYPE payment_status_enum AS
-- ENUM (
-- 	'PENDING',
-- 	'PAID',
-- 	'FAILED',
-- 	'REFUNDED'
-- );

-- CREATE TABLE review_status_enum AS
-- ENUM (
-- 	'VISIBLE',
-- 	'HIDDEN'
-- );

CREATE TYPE banner_status_enum AS
ENUM (
	'ACTIVE',
	'INACTIVE'
);

-- CREATE TYPE banner_link_type_enum AS ENUM (
--     'NONE',
--     'PRODUCT',
--     'CATEGORY',
--     'SHOP',
--     'URL'
-- );

CREATE TYPE notification_type_enum AS
ENUM (
    'ORDER',        -- Đơn hàng --
    'PROMOTION',    -- Giám giá sản phẩm --
    'SYSTEM',       -- Hệ thống --
    'CHAT',         -- Chat --
    'REVIEW'        -- Review --
);

CREATE TYPE message_type_enum AS ENUM (
    'TEXT',
    'IMAGE',
    'VIDEO',
    'FILE'
);

CREATE TYPE attachment_type_enum AS ENUM (
    'IMAGE',
    'VIDEO',
    'FILE'
);

-- Trong trường hợp muốn lưu activity --
-- CREATE TYPE activity_target_type_enum AS ENUM (
--     'PRODUCT',
--     'ORDER',
--     'SHOP',
--     'USER',
--     'COUPON'
-- );

-- CREATE TYPE address_type_enum AS ENUM (
--     'HOME',
--     'OFFICE',
--     'OTHER'
-- );

-- CREATE TYPE conversation_status_enum AS ENUM (
--     'ACTIVE',
--     'CLOSED'
-- );
