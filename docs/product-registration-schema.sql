-- 01-product-db-ddl.sql을 적용한 product_db에 중복 요청 방지 컬럼을 추가한다.
-- 이전 shop_id 기반 변경안을 적용한 DB에는 이 스크립트를 그대로 실행하지 않는다.
ALTER TABLE product
    ADD COLUMN registered_by CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN registration_request_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN registration_fingerprint BINARY(32) NULL,
    ADD CONSTRAINT uq_product_registration
        UNIQUE (shop_uuid, registered_by, registration_request_key);
