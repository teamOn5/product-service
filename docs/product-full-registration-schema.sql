-- Apply after 01-product-db-ddl.sql when managing the schema outside Hibernate.
-- Legacy records keep NULL until their original registration metadata is known.
ALTER TABLE product ADD COLUMN seller_uuid CHAR(36) NULL;
ALTER TABLE product_image
    ADD COLUMN content_type VARCHAR(50) NULL,
    ADD COLUMN size_bytes BIGINT NULL;
