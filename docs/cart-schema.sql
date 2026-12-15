CREATE TABLE IF NOT EXISTS cart_shop (
    cart_shop_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    cart_shop_uuid CHAR(36) NOT NULL,
    user_id CHAR(36) NOT NULL,
    shop_id CHAR(36) NOT NULL,
    coupon_mode VARCHAR(8) NOT NULL DEFAULT 'NONE',
    user_coupon_id CHAR(36),
    CONSTRAINT uk_cart_shop_uuid UNIQUE (cart_shop_uuid),
    CONSTRAINT uk_cart_member_shop UNIQUE (user_id, shop_id)
);

CREATE TABLE IF NOT EXISTS cart_items (
    cart_item_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    cart_item_uuid CHAR(36) NOT NULL,
    cart_shop_id BIGINT NOT NULL,
    product_id CHAR(36) NOT NULL,
    option_combination_id CHAR(36) NOT NULL,
    quantity INT NOT NULL,
    is_selected BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_cart_item_uuid UNIQUE (cart_item_uuid),
    CONSTRAINT uk_cart_shop_option UNIQUE (cart_shop_id, option_combination_id),
    CONSTRAINT fk_cart_item_shop FOREIGN KEY (cart_shop_id) REFERENCES cart_shop (cart_shop_id)
);
