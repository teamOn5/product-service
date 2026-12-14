-- product_db 생성 DDL (상품 도메인, MySQL 8.0)
-- 출처: livepick-product-ddl.sql (원본: live_pick_completed (2).sql)
-- 통합 덤프(livepick_all_schemas_ddl.sql)의 product_db에는 테이블이 없어서 이 파일로 생성한다.
-- 검수 반영: 외부 참조(쇼핑몰·상품·옵션 조합 등)는 모두 UUID로 두고, 외부 식별자에 UNIQUE를 건다.

CREATE DATABASE IF NOT EXISTS `product_db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `product_db`;

-- 상품 원본과 옵션
CREATE TABLE `product` (
    `product_id`	BIGINT	NOT NULL	COMMENT '상품 고유 식별자 (내부 전용)',
    `product_uuid`	CHAR(36)	NOT NULL	COMMENT '상품 외부 식별용 UUID',
    `shop_uuid`	CHAR(36)	NOT NULL	COMMENT '상품을 판매하는 쇼핑몰 외부 식별자 (shop_db.shop_uuid)',
    `category_id`	CHAR(36)	NOT NULL	COMMENT '상품 카테고리 외부 식별자 (category_db)',
    `product_name`	VARCHAR(200)	NOT NULL	COMMENT '상품명',
    `product_description`	TEXT	NULL	COMMENT '상품 간단 설명',
    `detail_content`	LONGTEXT	NULL	COMMENT '상품 상세 설명 및 상세 페이지 내용',
    `regular_price`	BIGINT	NOT NULL	COMMENT '상품 정가',
    `sale_price`	BIGINT	NULL	COMMENT '상품 판매가',
    `product_status`	VARCHAR(30)	NOT NULL	DEFAULT 'DRAFT'	COMMENT '상품 판매 상태',
    `is_displayed`	TINYINT(1)	NOT NULL	DEFAULT 1	COMMENT '상품 노출 여부',
    `created_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '상품 등록 일시',
    `updated_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '상품 수정 일시',
    `deleted_at`	DATETIME	NULL	COMMENT '상품 삭제 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product` ADD CONSTRAINT `PK_PRODUCT` PRIMARY KEY (
    `product_id`
);
ALTER TABLE `product` MODIFY `product_id` BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE `product` ADD CONSTRAINT `UK_PRODUCT_UUID` UNIQUE (`product_uuid`);
ALTER TABLE `product` ADD INDEX `IDX_PRODUCT_SHOP_UUID` (`shop_uuid`);

CREATE TABLE `product_image` (
    `product_image_id`	BIGINT	NOT NULL	COMMENT '상품 이미지 고유 식별자 (내부 전용)',
    `product_id`	BIGINT	NOT NULL	COMMENT '상품 고유 식별자 (내부 전용)',
    `image_uuid`	CHAR(36)	NOT NULL	COMMENT '상품 이미지 외부 식별용 UUID',
    `image_url`	VARCHAR(1000)	NOT NULL	COMMENT '상품 이미지 접근 URL',
    `image_path`	VARCHAR(1000)	NULL	COMMENT '상품 이미지 저장 경로',
    `original_name`	VARCHAR(255)	NULL	COMMENT '상품 이미지 원본 파일명',
    `image_type`	VARCHAR(30)	NOT NULL	DEFAULT 'PRODUCT'	COMMENT '상품 이미지 유형',
    `is_representative`	TINYINT(1)	NOT NULL	DEFAULT 0	COMMENT '대표 이미지 여부',
    `sort_order`	INT	NOT NULL	DEFAULT 0	COMMENT '상품 이미지 정렬 순서',
    `created_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '상품 이미지 등록 일시',
    `deleted_at`	DATETIME	NULL	COMMENT '상품 이미지 삭제 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_image` ADD CONSTRAINT `PK_PRODUCT_IMAGE` PRIMARY KEY (
    `product_image_id`
);
ALTER TABLE `product_image` MODIFY `product_image_id` BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE `product_image` ADD CONSTRAINT `UK_PRODUCT_IMAGE_UUID` UNIQUE (`image_uuid`);
ALTER TABLE `product_image` ADD INDEX `IDX_PRODUCT_IMAGE_PRODUCT` (`product_id`);

CREATE TABLE `product_option_key` (
    `option_key_id`	BIGINT	NOT NULL	COMMENT '상품 옵션 항목 고유 식별자 (내부 전용)',
    `product_id`	BIGINT	NOT NULL	COMMENT '상품 고유 식별자 (내부 전용)',
    `option_name`	VARCHAR(100)	NOT NULL	COMMENT '옵션 항목명',
    `option_depth`	INT	NOT NULL	DEFAULT 1	COMMENT '옵션 단계',
    `sort_order`	INT	NOT NULL	DEFAULT 0	COMMENT '옵션 항목 정렬 순서',
    `created_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '옵션 항목 등록 일시',
    `updated_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '옵션 항목 수정 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_option_key` ADD CONSTRAINT `PK_PRODUCT_OPTION_KEY` PRIMARY KEY (
    `option_key_id`
);
ALTER TABLE `product_option_key` MODIFY `option_key_id` BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE `product_option_key` ADD INDEX `IDX_PRODUCT_OPTION_KEY_PRODUCT` (`product_id`);

CREATE TABLE `product_option_value` (
    `option_value_id`	BIGINT	NOT NULL	COMMENT '상품 옵션 값 고유 식별자 (내부 전용)',
    `option_key_id`	BIGINT	NOT NULL	COMMENT '상품 옵션 항목 식별자 (내부 전용)',
    `option_value_name`	VARCHAR(100)	NOT NULL	COMMENT '옵션 값 이름',
    `sort_order`	INT	NOT NULL	DEFAULT 0	COMMENT '옵션 값 정렬 순서',
    `created_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '옵션 값 등록 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_option_value` ADD CONSTRAINT `PK_PRODUCT_OPTION_VALUE` PRIMARY KEY (
    `option_value_id`
);
ALTER TABLE `product_option_value` MODIFY `option_value_id` BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE `product_option_value` ADD INDEX `IDX_PRODUCT_OPTION_VALUE_KEY` (`option_key_id`);

CREATE TABLE `product_option_combination` (
    `option_combination_id`	BIGINT	NOT NULL	COMMENT '상품 판매 옵션 조합 고유 식별자 (내부 전용)',
    `combination_uuid`	CHAR(36)	NOT NULL	COMMENT '상품 판매 옵션 조합 외부 식별용 UUID',
    `product_id`	BIGINT	NOT NULL	COMMENT '상품 고유 식별자 (내부 전용)',
    `combination_name`	VARCHAR(200)	NULL	COMMENT '옵션 조합 표시명',
    `sku`	VARCHAR(100)	NULL	COMMENT '옵션 조합 상품 관리 코드',
    `additional_price`	BIGINT	NOT NULL	DEFAULT 0	COMMENT '옵션 조합 추가 금액',
    `combination_status`	VARCHAR(30)	NOT NULL	DEFAULT 'ACTIVE'	COMMENT '옵션 조합 상태',
    `created_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '옵션 조합 등록 일시',
    `updated_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '옵션 조합 수정 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_option_combination` ADD CONSTRAINT `PK_PRODUCT_OPTION_COMBINATION` PRIMARY KEY (
    `option_combination_id`
);
ALTER TABLE `product_option_combination` MODIFY `option_combination_id` BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE `product_option_combination` ADD CONSTRAINT `UK_PRODUCT_OPTION_COMBINATION_UUID` UNIQUE (`combination_uuid`);
ALTER TABLE `product_option_combination` ADD INDEX `IDX_PRODUCT_OPTION_COMBINATION_PRODUCT` (`product_id`);

CREATE TABLE `product_option_combination_value` (
    `option_combination_id`	BIGINT	NOT NULL	COMMENT '상품 옵션 조합 고유 식별자 (내부 전용)',
    `option_value_id`	BIGINT	NOT NULL	COMMENT '옵션 조합에 포함된 옵션 값 식별자 (내부 전용)'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_option_combination_value` ADD CONSTRAINT `PK_PRODUCT_OPTION_COMBINATION_VALUE` PRIMARY KEY (
    `option_combination_id`,
    `option_value_id`
);

-- 재고, 조회 수, 일괄 작업
CREATE TABLE `product_inventory` (
    `inventory_id`	BIGINT	NOT NULL	COMMENT '재고 고유 식별자 (내부 전용)',
    `option_combination_id`	BIGINT	NOT NULL	COMMENT '재고 대상 옵션 조합 식별자 (내부 전용)',
    `stock_quantity`	INT	NOT NULL	DEFAULT 0	COMMENT '현재 판매 가능 재고 수량',
    `updated_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '재고 수정 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_inventory` ADD CONSTRAINT `PK_PRODUCT_INVENTORY` PRIMARY KEY (
    `inventory_id`
);
ALTER TABLE `product_inventory` MODIFY `inventory_id` BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE `product_inventory` ADD CONSTRAINT `UK_PRODUCT_INVENTORY_COMBINATION` UNIQUE (`option_combination_id`);

CREATE TABLE `product_inventory_history` (
    `inventory_history_id`	BIGINT	NOT NULL	COMMENT '재고 변경 이력 고유 식별자 (내부 전용)',
    `option_combination_id`	BIGINT	NOT NULL	COMMENT '재고 대상 옵션 조합 식별자 (내부 전용)',
    `movement_type`	VARCHAR(30)	NOT NULL	COMMENT '재고 변경 유형',
    `quantity_change`	INT	NOT NULL	COMMENT '재고 증감 수량',
    `quantity_after`	INT	NOT NULL	COMMENT '변경 후 재고 수량',
    `related_event_uuid`	CHAR(36)	NULL	COMMENT '관련 이벤트 외부 식별자',
    `reason`	VARCHAR(500)	NULL	COMMENT '재고 변경 사유',
    `created_by`	CHAR(36)	NULL	COMMENT '재고 변경 처리자 UUID',
    `created_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '재고 변경 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_inventory_history` ADD CONSTRAINT `PK_PRODUCT_INVENTORY_HISTORY` PRIMARY KEY (
    `inventory_history_id`
);
ALTER TABLE `product_inventory_history` MODIFY `inventory_history_id` BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE `product_inventory_history` ADD INDEX `IDX_PRODUCT_INVENTORY_HISTORY_COMBINATION` (`option_combination_id`);

CREATE TABLE `product_inventory_alert_setting` (
    `inventory_alert_setting_id`	BIGINT	NOT NULL	COMMENT '재고 알림 설정 고유 식별자 (내부 전용)',
    `option_combination_id`	BIGINT	NOT NULL	COMMENT '알림 대상 옵션 조합 식별자 (내부 전용)',
    `threshold_quantity`	INT	NOT NULL	DEFAULT 0	COMMENT '재고 부족 알림 기준 수량',
    `is_enabled`	TINYINT(1)	NOT NULL	DEFAULT 1	COMMENT '재고 부족 알림 활성 여부',
    `last_alerted_at`	DATETIME	NULL	COMMENT '마지막 재고 알림 발송 일시',
    `updated_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '재고 알림 설정 수정 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_inventory_alert_setting` ADD CONSTRAINT `PK_PRODUCT_INVENTORY_ALERT_SETTING` PRIMARY KEY (
    `inventory_alert_setting_id`
);
ALTER TABLE `product_inventory_alert_setting` MODIFY `inventory_alert_setting_id` BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE `product_inventory_alert_setting` ADD CONSTRAINT `UK_PRODUCT_INVENTORY_ALERT_COMBINATION` UNIQUE (`option_combination_id`);

CREATE TABLE `product_view_count` (
    `product_id`	BIGINT	NOT NULL	COMMENT '상품 고유 식별자 (내부 전용)',
    `view_count`	BIGINT	NOT NULL	DEFAULT 0	COMMENT '상품 누적 조회 수',
    `updated_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '상품 조회 수 수정 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_view_count` ADD CONSTRAINT `PK_PRODUCT_VIEW_COUNT` PRIMARY KEY (
    `product_id`
);

CREATE TABLE `product_bulk_job` (
    `bulk_job_id`	BIGINT	NOT NULL	COMMENT '상품 일괄 작업 고유 식별자 (내부 전용)',
    `bulk_job_uuid`	CHAR(36)	NOT NULL	COMMENT '상품 일괄 작업 외부 식별용 UUID',
    `job_type`	VARCHAR(32)	NOT NULL	COMMENT '일괄 작업 유형',
    `job_status`	VARCHAR(32)	NOT NULL	DEFAULT 'PENDING'	COMMENT '일괄 작업 상태',
    `total_count`	INT	NOT NULL	DEFAULT 0	COMMENT '전체 처리 대상 건수',
    `success_count`	INT	NOT NULL	DEFAULT 0	COMMENT '처리 성공 건수',
    `failure_count`	INT	NOT NULL	DEFAULT 0	COMMENT '처리 실패 건수',
    `file_name`	VARCHAR(255)	NULL	COMMENT '일괄 등록 또는 수정 파일명',
    `created_by`	CHAR(36)	NOT NULL	COMMENT '일괄 작업 요청자 UUID',
    `started_at`	DATETIME	NULL	COMMENT '일괄 작업 시작 일시',
    `completed_at`	DATETIME	NULL	COMMENT '일괄 작업 완료 일시',
    `created_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '일괄 작업 등록 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_bulk_job` ADD CONSTRAINT `PK_PRODUCT_BULK_JOB` PRIMARY KEY (
    `bulk_job_id`
);
ALTER TABLE `product_bulk_job` MODIFY `bulk_job_id` BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE `product_bulk_job` ADD CONSTRAINT `UK_PRODUCT_BULK_JOB_UUID` UNIQUE (`bulk_job_uuid`);

CREATE TABLE `product_bulk_job_result` (
    `bulk_job_result_id`	BIGINT	NOT NULL	COMMENT '일괄 작업 결과 고유 식별자 (내부 전용)',
    `bulk_job_id`	BIGINT	NOT NULL	COMMENT '상품 일괄 작업 고유 식별자 (내부 전용)',
    `row_number`	INT	NOT NULL	COMMENT '처리 대상 파일 행 번호',
    `product_uuid`	CHAR(36)	NULL	COMMENT '처리 상품 외부 식별자',
    `result_status`	VARCHAR(32)	NOT NULL	COMMENT '행별 처리 결과 상태',
    `error_message`	VARCHAR(1000)	NULL	COMMENT '행별 처리 실패 사유',
    `created_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '처리 결과 등록 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_bulk_job_result` ADD CONSTRAINT `PK_PRODUCT_BULK_JOB_RESULT` PRIMARY KEY (
    `bulk_job_result_id`
);
ALTER TABLE `product_bulk_job_result` MODIFY `bulk_job_result_id` BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE `product_bulk_job_result` ADD INDEX `IDX_PRODUCT_BULK_JOB_RESULT_JOB` (`bulk_job_id`);

-- 상품 조회 모델 (쇼핑몰 참조는 shop_uuid로 통일)
CREATE TABLE `product_list_read` (
    `product_id`	BIGINT	NOT NULL	COMMENT '상품 고유 식별자 (내부 전용)',
    `product_uuid`	CHAR(36)	NOT NULL	COMMENT '상품 외부 식별용 UUID',
    `shop_uuid`	CHAR(36)	NOT NULL	COMMENT '쇼핑몰 외부 식별자 (shop_db.shop_uuid)',
    `shop_name`	VARCHAR(100)	NULL	COMMENT '쇼핑몰 이름',
    `category_id`	CHAR(36)	NOT NULL	COMMENT '상품 카테고리 외부 식별자',
    `category_name`	VARCHAR(100)	NULL	COMMENT '상품 카테고리명',
    `brand_name`	VARCHAR(100)	NULL	COMMENT '상품 브랜드명',
    `product_name`	VARCHAR(200)	NOT NULL	COMMENT '상품명',
    `product_status`	VARCHAR(30)	NOT NULL	COMMENT '상품 판매 상태',
    `is_displayed`	TINYINT(1)	NOT NULL	DEFAULT 1	COMMENT '상품 노출 여부',
    `min_price`	BIGINT	NOT NULL	DEFAULT 0	COMMENT '옵션 포함 최저 판매 가격',
    `max_price`	BIGINT	NOT NULL	DEFAULT 0	COMMENT '옵션 포함 최고 판매 가격',
    `representative_image_url`	VARCHAR(1000)	NULL	COMMENT '상품 대표 이미지 URL',
    `rating_avg`	DECIMAL(3, 2)	NOT NULL	DEFAULT 0	COMMENT '상품 평균 평점',
    `review_count`	BIGINT	NOT NULL	DEFAULT 0	COMMENT '상품 리뷰 수',
    `sales_count`	BIGINT	NOT NULL	DEFAULT 0	COMMENT '상품 누적 판매 수량',
    `updated_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '조회 모델 갱신 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_list_read` ADD CONSTRAINT `PK_PRODUCT_LIST_READ` PRIMARY KEY (
    `product_id`
);
ALTER TABLE `product_list_read` ADD CONSTRAINT `UK_PRODUCT_LIST_READ_UUID` UNIQUE (`product_uuid`);
ALTER TABLE `product_list_read` ADD INDEX `IDX_PRODUCT_LIST_READ_SHOP` (`shop_uuid`, `is_displayed`);

CREATE TABLE `product_detail_read` (
    `product_id`	BIGINT	NOT NULL	COMMENT '상품 고유 식별자 (내부 전용)',
    `product_uuid`	CHAR(36)	NOT NULL	COMMENT '상품 외부 식별용 UUID',
    `shop_uuid`	CHAR(36)	NOT NULL	COMMENT '쇼핑몰 외부 식별자 (shop_db.shop_uuid)',
    `shop_name`	VARCHAR(100)	NULL	COMMENT '쇼핑몰 이름',
    `category_id`	CHAR(36)	NOT NULL	COMMENT '상품 카테고리 외부 식별자',
    `product_name`	VARCHAR(200)	NOT NULL	COMMENT '상품명',
    `product_description`	TEXT	NULL	COMMENT '상품 간단 설명',
    `detail_content`	LONGTEXT	NULL	COMMENT '상품 상세 설명 및 상세 페이지 내용',
    `regular_price`	BIGINT	NOT NULL	COMMENT '상품 정가',
    `sale_price`	BIGINT	NULL	COMMENT '상품 판매가',
    `product_status`	VARCHAR(30)	NOT NULL	COMMENT '상품 판매 상태',
    `is_displayed`	TINYINT(1)	NOT NULL	DEFAULT 1	COMMENT '상품 노출 여부',
    `representative_image_url`	VARCHAR(1000)	NULL	COMMENT '상품 대표 이미지 URL',
    `image_list`	JSON	NULL	COMMENT '상품 이미지 목록 조회 데이터',
    `option_list`	JSON	NULL	COMMENT '상품 옵션 목록 조회 데이터',
    `stock_quantity`	INT	NOT NULL	DEFAULT 0	COMMENT '상품 전체 판매 가능 재고 수량',
    `view_count`	BIGINT	NOT NULL	DEFAULT 0	COMMENT '상품 누적 조회 수',
    `rating_avg`	DECIMAL(3, 2)	NOT NULL	DEFAULT 0	COMMENT '상품 평균 평점',
    `review_count`	BIGINT	NOT NULL	DEFAULT 0	COMMENT '상품 리뷰 수',
    `updated_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '조회 모델 갱신 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_detail_read` ADD CONSTRAINT `PK_PRODUCT_DETAIL_READ` PRIMARY KEY (
    `product_id`
);
ALTER TABLE `product_detail_read` ADD CONSTRAINT `UK_PRODUCT_DETAIL_READ_UUID` UNIQUE (`product_uuid`);

CREATE TABLE `product_option_read` (
    `option_combination_id`	BIGINT	NOT NULL	COMMENT '← product_option_combination.option_combination_id (내부 전용)',
    `combination_uuid`	CHAR(36)	NOT NULL	COMMENT '← product_option_combination.combination_uuid (API optionCombinationId)',
    `product_id`	BIGINT	NOT NULL	COMMENT '← product.product_id (내부 전용)',
    `product_uuid`	CHAR(36)	NOT NULL	COMMENT '← product.product_uuid (API productId)',
    `shop_uuid`	CHAR(36)	NOT NULL	COMMENT '← product.shop_uuid (쇼핑몰 외부 식별자)',
    `product_name`	VARCHAR(200)	NOT NULL	COMMENT '← product.product_name',
    `option_label`	VARCHAR(200)	NOT NULL	COMMENT '← combination_name, 비어 있으면 옵션 값 이름을 " / "로 연결',
    `option_values`	JSON	NULL	COMMENT '{"key":"색상","value":"그레이"} ← option_key · option_value · combination_value',
    `representative_image_url`	VARCHAR(1000)	NULL	COMMENT '← product_image (is_representative = 1, deleted_at IS NULL)',
    `regular_unit_price`	BIGINT	NOT NULL	COMMENT 'product.regular_price + additional_price',
    `sale_unit_price`	BIGINT	NOT NULL	COMMENT 'COALESCE(product.sale_price, product.regular_price) + additional_price',
    `stock_quantity`	INT	NOT NULL	DEFAULT 0	COMMENT '← product_inventory.stock_quantity',
    `product_status`	VARCHAR(30)	NOT NULL	COMMENT '← product.product_status',
    `combination_status`	VARCHAR(30)	NOT NULL	COMMENT '← product_option_combination.combination_status',
    `is_displayed`	TINYINT(1)	NOT NULL	COMMENT '← product.is_displayed',
    `availability`	VARCHAR(20)	NOT NULL	COMMENT 'AVAILABLE / SOLD_OUT / NOT_FOR_SALE',
    `last_event_at`	DATETIME(6)	NOT NULL	COMMENT '마지막 반영 이벤트 발생 시각',
    `updated_at`	DATETIME(6)	NOT NULL	DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_option_read` ADD CONSTRAINT `PK_PRODUCT_OPTION_READ` PRIMARY KEY (
    `option_combination_id`
);
ALTER TABLE `product_option_read` ADD CONSTRAINT `UK_PRODUCT_OPTION_READ_UUID` UNIQUE (`combination_uuid`);
ALTER TABLE `product_option_read` ADD INDEX `IDX_PRODUCT_OPTION_READ_PRODUCT` (`product_id`);

-- 이벤트 발행과 소비 기록
CREATE TABLE `product_outbox` (
    `outbox_id`	BIGINT	NOT NULL	COMMENT '아웃박스 이벤트 고유 식별자 (내부 전용)',
    `event_uuid`	CHAR(36)	NOT NULL	COMMENT '이벤트 외부 식별용 UUID',
    `aggregate_type`	VARCHAR(100)	NOT NULL	COMMENT '이벤트 발생 도메인 유형',
    `aggregate_id`	BIGINT	NOT NULL	COMMENT '이벤트 발생 도메인 식별자 (내부 전용)',
    `event_type`	VARCHAR(100)	NOT NULL	COMMENT '발행할 이벤트 유형',
    `payload`	JSON	NOT NULL	COMMENT '이벤트 데이터 JSON',
    `event_status`	VARCHAR(30)	NOT NULL	DEFAULT 'PENDING'	COMMENT '이벤트 발행 상태',
    `created_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '이벤트 생성 일시',
    `published_at`	DATETIME	NULL	COMMENT '이벤트 발행 완료 일시',
    `retry_count`	INT	NOT NULL	DEFAULT 0	COMMENT '이벤트 발행 재시도 횟수',
    `last_error`	VARCHAR(1000)	NULL	COMMENT '마지막 이벤트 발행 오류 내용'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `product_outbox` ADD CONSTRAINT `PK_PRODUCT_OUTBOX` PRIMARY KEY (
    `outbox_id`
);
ALTER TABLE `product_outbox` MODIFY `outbox_id` BIGINT NOT NULL AUTO_INCREMENT;
ALTER TABLE `product_outbox` ADD CONSTRAINT `UK_PRODUCT_OUTBOX_EVENT_UUID` UNIQUE (`event_uuid`);
ALTER TABLE `product_outbox` ADD INDEX `IDX_PRODUCT_OUTBOX_STATUS` (`event_status`, `created_at`);

CREATE TABLE `catalog_processed_events` (
    `event_id`	CHAR(36)	NOT NULL	COMMENT '처리 완료 이벤트 외부 식별자',
    `event_type`	VARCHAR(100)	NOT NULL	COMMENT '처리한 이벤트 유형',
    `processed_at`	DATETIME	NOT NULL	DEFAULT CURRENT_TIMESTAMP	COMMENT '이벤트 처리 완료 일시'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `catalog_processed_events` ADD CONSTRAINT `PK_CATALOG_PROCESSED_EVENTS` PRIMARY KEY (
    `event_id`
);

-- 상품 도메인 내부 외래 키 (원본에서 선언한 것)
ALTER TABLE `product_option_combination_value` ADD CONSTRAINT `FK_PRODUCT_OPTION_COMBINATION_VALUE_COMBINATION` FOREIGN KEY (
    `option_combination_id`
)
REFERENCES `product_option_combination` (
    `option_combination_id`
);

ALTER TABLE `product_option_combination_value` ADD CONSTRAINT `FK_product_option_value_TO_product_option_combination_value_1` FOREIGN KEY (
    `option_value_id`
)
REFERENCES `product_option_value` (
    `option_value_id`
);

ALTER TABLE `product_view_count` ADD CONSTRAINT `FK_product_TO_product_view_count_1` FOREIGN KEY (
    `product_id`
)
REFERENCES `product` (
    `product_id`
);
