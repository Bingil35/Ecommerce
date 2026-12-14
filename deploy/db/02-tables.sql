CREATE TABLE Users(
	id uuid primary key default gen_random_uuid(),
	full_name varchar(255),
	email varchar(255) unique,
	phone varchar(20) unique,
	password_hash text,
	avatar_url text,
	status user_status_enum default 'ACTIVE',
	last_login_at timestamptz not null default NOW(),
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE Roles(
	id smallserial primary key,
	name varchar(255),
	description text,
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE UserRoles(
	id uuid primary key default gen_random_uuid(),
	user_id uuid references Users(id),
	role_id smallserial references Roles(id),
	created_at timestamptz not null default NOW()
);

CREATE TABLE UserAddresses (
	id uuid primary key default gen_random_uuid(),
	recipient_name varchar(255),
	recipient_phone varchar(10),
	province_city text,
	ward text,
	address_detail text,
	is_default bool,
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

-- Membership Module --
CREATE TABLE MembershipLevels(
	id smallserial primary key,
	name varchar(255),
	minimum_spending numeric(18, 2),
	minimum_orders integer,
	discount_percent numeric(5,2),
	icon_url text,
	description text,
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE UserMemberships(
	id uuid primary key default gen_random_uuid(),
	user_id uuid references Users(id),
	membership_level_id smallserial references MembershipLevels(id),
	current_spending numeric(18, 2),
	total_order integer,
	joined_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE MembershipHistories(
	id uuid primary key default gen_random_uuid(),
	user_id uuid references Users(id),
	old_level_id smallserial references MembershipLevels(id),
	new_level_id smallserial references MembershipLevels(id),
	changed_at timestamptz not null default NOW()
);

-- Shop Module --
CREATE TABLE Shops(
	id uuid primary key default gen_random_uuid(),
	owner_user_id uuid references Users(id),
	shop_name varchar(255),
	slug varchar(255) not null unique,
	logo_url text,
	banner_url text,
	phone varchar(10),
	email varchar(255),
	rating_average numeric(2,1),
	rating_count integer default 0,
	followers_count integer default 0,
	status shop_status_enum default 'ACTIVE',
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE ShopFollowers(
	id uuid primary key default gen_random_uuid(),
	shop_id uuid references Shops(id),
	user_id uuid references Users(id),
	created_at timestamptz not null default NOW()
);

-- Category Module --
CREATE TABLE Categories(
	id uuid primary key default gen_random_uuid(),
	parent_id uuid null references Categories(id),
	name varchar(255),
	slug varchar(255) not null unique,
	image_url text,
	status category_status_enum default 'ACTIVE',
	sort_order smallint,
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

-- Brand module --
CREATE TABLE Brands(
	id uuid primary key default gen_random_uuid(),
	name varchar(255),
	slug varchar(255) not null unique,
	logo_url text,
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

-- Product Module --
CREATE TABLE Products(
	id uuid primary key default gen_random_uuid(),
	shop_id uuid references Shops(id),
	category_id uuid references Categories(id),
	brand_id uuid references Brands(id),
	thumbnail_url text,
	name varchar(255),
	slug varchar(255) not null unique,
	description text,
	status product_status_enum default 'ACTIVE',
	is_featured bool,
	rating_average numeric(2, 1),
	rating_count integer default 0,
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE ProductMedia(
	id uuid primary key default gen_random_uuid(),
	product_id uuid references Products(id),
	media_type media_type_enum,
	url text,
	sort_order smallint,
	created_at timestamptz not null default NOW()
);

CREATE TABLE ProductOptions(
	id uuid primary key default gen_random_uuid(),
	product_id uuid references Products(id),
	name varchar(255),
	sort_order smallint
);

CREATE TABLE ProductOptionValues(
	id uuid primary key default gen_random_uuid(),
	product_option_id uuid references ProductOptions(id),
	value text,
	sort_order smallint
);

CREATE TABLE ProductVariants(
	id uuid primary key default gen_random_uuid(),
	product_id uuid references Products(id),
	primary_media_id uuid references ProductMedia(id),
	sku varchar(255),
	price numeric(18, 2),
	compare_price numeric(18, 2),
	cost_price numeric(18, 2),
	status product_status_enum default 'ACTIVE',
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE ProductVariantOptionValues(
	id uuid primary key default gen_random_uuid(),
	variant_id uuid references ProductVariants(id),
	option_value_id uuid references ProductOptionValues(id)
);

CREATE TABLE Inventories(
	id uuid primary key default gen_random_uuid(),
	variant_id uuid references ProductVariants(id),
	quantity integer default 0,
	reserved_quantity integer default 0,
	sold_quantity integer default 0,
	low_stock_threshold integer,
	updated_at timestamptz not null default NOW()
);

-- Product Tag --
CREATE TABLE ProductTags(
	id uuid primary key default gen_random_uuid(),
	name varchar(255),
	slug varchar(255) not null unique,
	created_at timestamptz not null default NOW()
);

CREATE TABLE ProductTagMappings(
	id uuid primary key default gen_random_uuid(),
	product_id uuid references Products(id),
	tag_id uuid references ProductTags(id)
);

-- Wishlist --
CREATE TABLE Wishlists(
	id uuid primary key default gen_random_uuid(),
	user_id uuid references Users(id),
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE WishlistItems(
	id uuid primary key default gen_random_uuid(),
	wishlist_id uuid references Wishlists(id),
	product_id uuid references Products(id),
	created_at timestamptz not null default NOW()
);

-- Cart --
CREATE TABLE Carts(
	id uuid primary key default gen_random_uuid(),
	user_id uuid references Users(id),
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE SubCarts(
	id uuid primary key default gen_random_uuid(),
	cart_id uuid references Carts(id),
	shop_id uuid references Shops(id),
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE CartDetails(
	id uuid primary key default gen_random_uuid(),
	subcart_id uuid references SubCarts(id),
	variant_id uuid references ProductVariants(id),
	quantity integer default 0,
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

-- OrderAddresses: Địa chỉ giao hàng --
CREATE TABLE OrderAddresses(
	id uuid primary key default gen_random_uuid(),
	recipient_name varchar(255),
	recipient_phone varchar(10),
	recipient_city text,
	ward text,
	address_detail text,
	is_default bool
);

-- Payment --
CREATE TABLE Payments(
	id uuid primary key default gen_random_uuid(),
	payment_method payment_method_enum default 'COD',
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

-- Order --
CREATE TABLE Orders(
	id uuid primary key default gen_random_uuid(),
	user_id uuid references Users(id),
	payment_id uuid references Payments(id),
	order_code varchar(255),
	subtotal numeric(18, 2),
	discount_amount numeric(18, 2),
	total_amount numeric(18, 2),
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE SubOrders(
	id uuid primary key default gen_random_uuid(),
	order_id uuid references Orders(id),
	shop_id uuid references Shops(id),
	order_address_id uuid references OrderAddresses(id),
	subtotal numeric(18, 2),
	discount_amount numeric(18, 2),
	total_amount numeric(18, 2),
	status order_status_enum default 'PENDING',
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE OrderDetails(
	id uuid primary key default gen_random_uuid(),
	suborder_id uuid references SubOrders(id),
	variant_id uuid references ProductVariants(id),
	product_name varchar(255),
	price numeric(18, 2),
	quantity integer default 0,
	discount_amount numeric(18, 2),
	total_amount numeric(18, 2)
);

CREATE TABLE OrderStatusHistories(
	id uuid primary key default gen_random_uuid(),
	suborder_id uuid references SubOrders(id),
	old_status order_status_enum,
	new_status order_status_enum,
	changed_by uuid references Users(id),
	note text,
	created_at timestamptz not null default NOW()
);

-- Coupon --
CREATE TABLE Coupons(
	id uuid primary key default gen_random_uuid(),
	shop_id uuid null references Shops(id),
	code varchar(30),
	scope coupon_scope_enum NOT NULL,
	discount_type discount_type_enum,
	discount_value integer default 0,
	minimum_order numeric(18, 2),
	maximum_discount numeric(18, 2),
	usage_limit integer,
	used_count integer default 0,
	start_at timestamptz,
	end_at timestamptz,
	status coupon_status_enum,
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE CouponRedemtions(
	id uuid primary key default gen_random_uuid(),
	coupon_id uuid not null references Coupons(id),
	user_id uuid not null references Users(id),
	order_id uuid null references Orders(id),
	suborder_id uuid null references SubOrders(id),
	redeemed_at timestamptz not null default NOW()
);

-- Review --
CREATE TABLE ProductReviews(
	id uuid primary key default gen_random_uuid(),
	product_id uuid references Products(id),
	variant_id uuid references ProductVariants(id),
	user_id uuid references Users(id),
	suborder_id uuid references SubOrders(id),
	rating smallint check (rating between 1.0 and 5.0),
	content text null,
	created_at timestamptz not null default NOW(),
	updated_at timestamptz not null default NOW()
);

CREATE TABLE ReviewReplies(
	id uuid primary key default gen_random_uuid(),
	review_id uuid references ProductReviews(id),
	shop_id uuid references Shops(id),
	content text,
	created_at timestamptz not null default NOW()
);

CREATE TABLE ReviewLikes(
	id uuid primary key default gen_random_uuid(),
	review_id uuid references ProductReviews(id),
	user_id uuid references Users(id),
	created_at timestamptz not null default NOW()
);

-- Chat --
CREATE TABLE Conversations(
	id uuid primary key default gen_random_uuid(),
	customer_id uuid references Users(id),
	shop_id uuid references Shops(id),
	last_message_at timestamptz,
	created_at timestamptz not null default NOW()

	-- CONSTRAINT
	-- CONSTRAINT uq_conversations_customer_shop
 --    UNIQUE (customer_id, shop_id)
);

CREATE TABLE Messages(
	id uuid primary key default gen_random_uuid(),
	conversation_id uuid references Conversations(id),
	sender_id uuid,
	reply_message_id uuid references Messages(id),
	message_type message_type_enum default 'TEXT',
	content text null,
	is_read boolean not null default FALSE,
	created_at timestamptz not null default NOW(),

	-- CONSTRAINT --
	CONSTRAINT chk_message_not_reply_itself
    CHECK (reply_message_id IS NULL OR reply_message_id <> id)
);

CREATE TABLE MessageAttachments(
	id uuid primary key default gen_random_uuid(),
	message_id uuid references Messages(id),
	file_type attachment_type_enum NOT NULL,
	file_url text,
	file_size bigint not null,
	duration integer null,
	created_at timestamptz not null default NOW(),

	-- CONSTRAINT --
	CONSTRAINT chk_file_size
    CHECK (file_size >= 0),

    CONSTRAINT chk_duration
    CHECK (duration IS NULL OR duration >= 0)
);

-- Banner --
CREATE TABLE SystemBanners(
	id uuid primary key default gen_random_uuid(),
	title varchar(255),
	image_url text,
	priority smallint,
	status banner_status_enum default 'ACTIVE',
	created_at timestamptz not null default NOW()
);


-- Notification --
CREATE TABLE Notifications(
	id uuid primary key default gen_random_uuid(),
	user_id uuid references Users(id),
	title varchar(255),
	content text,
	reference_type notification_type_enum default 'SYSTEM',
	reference_id uuid,
	is_read bool,
	created_at timestamptz not null default NOW()
);

-- Recently Viewed --
CREATE TABLE RecentlyViewedProduct(
	id uuid primary key default gen_random_uuid(),
	user_id uuid references Users(id),
	product_id uuid references Products(id),
	viewed_at timestamptz not null default NOW()
);

-- Activity Log --
-- CREATE TABLE ActivityLogs(
-- 	id uuid primary key default gen_random_uuid(),
-- 	user_id uuid references Users(id),
-- 	action varchar(255),
-- 	target_type enum,
-- 	target_id uuid,
-- 	ip_address inet,
-- 	created_at timestamptz,
-- );
