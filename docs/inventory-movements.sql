-- Apply once to existing product_db before deploying inventory commands.
ALTER TABLE product_inventory_history
    ADD COLUMN request_uuid CHAR(36) NULL,
    ADD COLUMN reference_uuid CHAR(36) NULL,
    ADD CONSTRAINT uq_inventory_request UNIQUE (request_uuid),
    ADD INDEX idx_inventory_reference (reference_uuid, movement_type);
