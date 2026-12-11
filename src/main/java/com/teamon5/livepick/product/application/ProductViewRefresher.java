package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.domain.ProductInputException;
import com.teamon5.livepick.product.domain.models.ProductDetailReadEntity;
import com.teamon5.livepick.product.domain.models.ProductEntity;
import com.teamon5.livepick.product.domain.models.ProductListReadEntity;
import com.teamon5.livepick.product.domain.models.ProductOptionReadEntity;
import com.teamon5.livepick.product.infrastructure.ProductDetailReadRepository;
import com.teamon5.livepick.product.infrastructure.ProductListReadRepository;
import com.teamon5.livepick.product.infrastructure.ProductOptionCombinationRepository;
import com.teamon5.livepick.product.infrastructure.ProductOptionReadRepository;
import java.util.ArrayList;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class ProductViewRefresher {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final ProductListReadRepository productList;
  private final ProductDetailReadRepository productDetails;
  private final ProductOptionCombinationRepository options;
  private final ProductOptionReadRepository optionReads;
  private final ProductContentsStore contents;

  public void refreshInventory(ProductEntity product) {
    if (product.getDeletedAt() == null) {
      refreshViews(product, null, null, contents.get(product.getProductId()));
    }
  }

  void refreshViews(ProductEntity product, String shopName, String categoryName,
      ProductContents snapshot) {
    long id = product.getProductId();
    long base = product.getSalePrice() == null ? product.getRegularPrice() : product.getSalePrice();
    int stock;
    long minPrice;
    long maxPrice;
    try {
      var prices = snapshot.options().stream()
          .mapToLong(option -> Math.addExact(base, option.additionalPrice())).summaryStatistics();
      minPrice = prices.getCount() == 0 ? base : prices.getMin();
      maxPrice = prices.getCount() == 0 ? base : prices.getMax();
      stock = snapshot.options().stream().mapToInt(ProductContents.Option::stockQuantity)
          .reduce(0, Math::addExact);
      for (var option : snapshot.options()) {
        Math.addExact(product.getRegularPrice(), option.additionalPrice());
      }
    } catch (ArithmeticException ex) {
      throw new ProductInputException("옵션 포함 가격 또는 전체 재고가 저장 범위를 초과했습니다.");
    }
    String representativeUrl = snapshot.representativeImage() == null
        ? null : snapshot.representativeImage().imageUrl();
    var list = productList.findById(id).orElseGet(
        () -> productList.save(ProductListReadEntity.fromRegistration(product, shopName, categoryName)));
    list.sync(product, categoryName, minPrice, maxPrice);
    list.changeRepresentativeImage(representativeUrl);

    var detail = productDetails.findById(id).orElseGet(
        () -> productDetails.save(ProductDetailReadEntity.fromRegistration(product, shopName)));
    detail.sync(product);
    var imageRows = new ArrayList<ImageProjection>();
    if (snapshot.representativeImage() != null) {
      imageRows.add(new ImageProjection("PRODUCT", true, snapshot.representativeImage()));
    }
    snapshot.images().forEach(image -> imageRows.add(new ImageProjection("PRODUCT", false, image)));
    snapshot.detailImages().forEach(image -> imageRows.add(new ImageProjection("DETAIL", false, image)));
    detail.updateContents(representativeUrl, JSON.writeValueAsString(imageRows),
        JSON.writeValueAsString(snapshot.options()), stock);

    var byUuid = snapshot.options().stream().collect(Collectors.toMap(
        ProductContents.Option::combinationUuid, Function.identity()));
    var existing = optionReads.findByProductId(id).stream().collect(Collectors.toMap(
        ProductOptionReadEntity::getCombinationUuid, Function.identity()));
    for (var combination : options.findByProductId(id)) {
      var info = byUuid.get(combination.getCombinationUuid());
      if (info == null) {
        continue;
      }
      var row = existing.remove(combination.getCombinationUuid());
      if (row == null) {
        row = ProductOptionReadEntity.fromProduct(product, combination);
        row.refresh(product, combination, JSON.writeValueAsString(info.values()),
            representativeUrl, info.stockQuantity());
        optionReads.save(row);
      } else {
        row.refresh(product, combination, JSON.writeValueAsString(info.values()),
            representativeUrl, info.stockQuantity());
      }
    }
    optionReads.deleteAll(existing.values());
  }

  private record ImageProjection(String type, boolean representative, ProductContents.Image image) {}

}
