CREATE TABLE cart_member_lock (
    user_uuid CHAR(36) NOT NULL PRIMARY KEY
) ENGINE=InnoDB;

CREATE TABLE cart_shop (
    cart_shop_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    cart_shop_uuid CHAR(36) NOT NULL,
    user_uuid CHAR(36) NOT NULL,
    shop_id BIGINT NOT NULL,
    user_coupon_id BIGINT NULL,
    coupon_mode VARCHAR(10) NOT NULL DEFAULT 'AUTO',
    CONSTRAINT uk_cart_shop_uuid UNIQUE (cart_shop_uuid),
    CONSTRAINT uk_cart_member_shop UNIQUE (user_uuid, shop_id)
) ENGINE=InnoDB;

CREATE TABLE cart_items (
    cart_item_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    cart_item_uuid CHAR(36) NOT NULL,
    cart_shop_id BIGINT NOT NULL,
    product_uuid CHAR(36) NOT NULL,
    option_combination_uuid CHAR(36) NOT NULL,
    quantity INT NOT NULL CHECK (quantity > 0),
    is_selected BOOLEAN NOT NULL DEFAULT TRUE,
    order_deleted_at DATETIME(6) NULL,
    active_option_uuid CHAR(36) GENERATED ALWAYS AS
        (CASE WHEN order_deleted_at IS NULL THEN option_combination_uuid ELSE NULL END) STORED,
    CONSTRAINT uk_cart_item_uuid UNIQUE (cart_item_uuid),
    CONSTRAINT uk_cart_active_option UNIQUE (cart_shop_id, active_option_uuid),
    CONSTRAINT fk_cart_item_shop FOREIGN KEY (cart_shop_id) REFERENCES cart_shop (cart_shop_id)
) ENGINE=InnoDB;

CREATE TABLE cart_shipping_policy (
    shop_id BIGINT NOT NULL PRIMARY KEY,
    base_fee BIGINT NOT NULL CHECK (base_fee >= 0),
    free_shipping_threshold BIGINT NULL CHECK (free_shipping_threshold > 0),
    delivery_description VARCHAR(255) NULL
) ENGINE=InnoDB;
