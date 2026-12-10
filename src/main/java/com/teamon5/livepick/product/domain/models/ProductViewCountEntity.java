package com.teamon5.livepick.product.domain.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "product_view_count")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductViewCountEntity {

  @Id
  @Column(name = "product_id", nullable = false)
  private Long productId;

  @ColumnDefault("0")
  @Column(name = "view_count", nullable = false)
  private long viewCount;

  @ColumnDefault("CURRENT_TIMESTAMP")
  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME")
  private LocalDateTime updatedAt;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", insertable = false, updatable = false,
      foreignKey = @ForeignKey(name = "FK_product_TO_product_view_count_1"))
  private ProductEntity product;
}
