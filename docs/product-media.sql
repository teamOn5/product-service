CREATE TABLE product_media (
    id CHAR(36) NOT NULL PRIMARY KEY,
    shop_uuid CHAR(36) NOT NULL,
    account_id CHAR(36) NOT NULL,
    original_file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(32) NOT NULL,
    file_size BIGINT NOT NULL,
    object_key VARCHAR(160) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    completed_at DATETIME(6),
    file_url VARCHAR(1000)
);

ALTER TABLE product_image ADD COLUMN media_id CHAR(36) NULL,
    ADD CONSTRAINT fk_product_image_media FOREIGN KEY (media_id) REFERENCES product_media(id);
