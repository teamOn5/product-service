-- 새 개발 DB 또는 검증된 마이그레이션에서만 적용한다.
-- product_uuid 중복 및 기존 BIGINT 채번 방식을 먼저 확인한다.
ALTER TABLE product
    MODIFY product_id BIGINT NOT NULL AUTO_INCREMENT,
    ADD COLUMN shop_id BIGINT NULL,
    ADD COLUMN registered_by CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN registration_request_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN registration_fingerprint BINARY(32) NULL,
    ADD CONSTRAINT uq_product_uuid UNIQUE (product_uuid),
    ADD CONSTRAINT uq_product_registration
        UNIQUE (shop_id, registered_by, registration_request_key);

-- 기존 상품의 쇼핑몰을 검증해 이관한 후, shop이 같은 DB에 있을 때 적용한다.
-- ALTER TABLE product
--     MODIFY shop_id BIGINT NOT NULL,
--     ADD CONSTRAINT fk_product_shop FOREIGN KEY (shop_id) REFERENCES shop (shop_id);
