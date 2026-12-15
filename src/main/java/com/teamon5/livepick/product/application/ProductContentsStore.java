package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.application.ProductContents.Image;
import com.teamon5.livepick.product.application.ProductContents.Option;
import com.teamon5.livepick.product.application.ProductContents.Selection;
import com.teamon5.livepick.product.domain.models.ProductImageEntity;
import com.teamon5.livepick.product.domain.models.ProductInventoryEntity;
import com.teamon5.livepick.product.domain.models.ProductOptionCombinationEntity;
import com.teamon5.livepick.product.domain.models.ProductOptionCombinationValueEntity;
import com.teamon5.livepick.product.domain.models.ProductOptionKeyEntity;
import com.teamon5.livepick.product.domain.models.ProductOptionValueEntity;
import com.teamon5.livepick.product.infrastructure.ProductImageRepository;
import com.teamon5.livepick.product.infrastructure.ProductInventoryRepository;
import com.teamon5.livepick.product.infrastructure.ProductOptionCombinationRepository;
import com.teamon5.livepick.product.infrastructure.ProductOptionCombinationValueRepository;
import com.teamon5.livepick.product.infrastructure.ProductOptionKeyRepository;
import com.teamon5.livepick.product.infrastructure.ProductOptionValueRepository;
import com.teamon5.livepick.product.domain.models.ProductInventoryHistoryEntity;
import com.teamon5.livepick.product.infrastructure.ProductInventoryHistoryRepository;
import com.teamon5.livepick.product.domain.ProductInputException;
import com.teamon5.livepick.product.domain.ProductFailure;
import com.teamon5.livepick.product.domain.ProductFailure.Kind;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
class ProductContentsStore {

  private final ProductImageRepository images;
  private final ProductOptionCombinationRepository combinations;
  private final ProductOptionKeyRepository keys;
  private final ProductOptionValueRepository values;
  private final ProductOptionCombinationValueRepository links;
  private final ProductInventoryRepository inventory;
  private final ProductInventoryHistoryRepository history;
  private final ProductMediaService mediaUrls;

  ProductContentsStore(ProductImageRepository images, ProductOptionCombinationRepository combinations,
      ProductOptionKeyRepository keys, ProductOptionValueRepository values,
      ProductOptionCombinationValueRepository links, ProductInventoryRepository inventory,
      ProductInventoryHistoryRepository history, ProductMediaService mediaUrls) {
    this.history = history;
    this.images = images;
    this.combinations = combinations;
    this.keys = keys;
    this.values = values;
    this.links = links;
    this.inventory = inventory;
    this.mediaUrls = mediaUrls;
  }

  ProductContents get(long productId) {
    return getAll(List.of(productId)).getOrDefault(productId, ProductContents.empty());
  }

  Map<Long, ProductContents> getAll(Collection<Long> productIds) {
    if (productIds.isEmpty()) {
      return Map.of();
    }
    var byImage = images.findByProductIdInAndDeletedAtIsNullOrderBySortOrderAscProductImageIdAsc(
        productIds).stream().collect(Collectors.groupingBy(ProductImageEntity::getProductId));
    var active = activeCombinations(productIds);
    var byOption = readOptions(active);
    Map<Long, ProductContents> result = new HashMap<>();
    for (Long productId : productIds) {
      var rows = byImage.getOrDefault(productId, List.of());
      Image representative = rows.stream().filter(ProductImageEntity::isRepresentative)
          .map(ProductContentsStore::image).findFirst().orElse(null);
      List<Image> productImages = rows.stream()
          .filter(row -> !row.isRepresentative() && "PRODUCT".equals(row.getImageType()))
          .map(ProductContentsStore::image).toList();
      List<Image> detailImages = rows.stream().filter(row -> "DETAIL".equals(row.getImageType()))
          .map(ProductContentsStore::image).toList();
      result.put(productId, new ProductContents(representative, productImages, detailImages,
          byOption.getOrDefault(productId, List.of())));
    }
    return result;
  }

  Map<Long, List<Option>> readOptions(List<ProductOptionCombinationEntity> active) {
    if (active.isEmpty()) {
      return Map.of();
    }
    List<Long> ids = active.stream().map(ProductOptionCombinationEntity::getOptionCombinationId)
        .toList();
    var selected = selections(ids);
    var stock = inventory.findByOptionCombinationIdIn(ids).stream().collect(Collectors.toMap(
        ProductInventoryEntity::getOptionCombinationId, ProductInventoryEntity::getStockQuantity));
    return active.stream().collect(Collectors.groupingBy(ProductOptionCombinationEntity::getProductId,
        Collectors.mapping(option -> new Option(option.getCombinationUuid(),
            selected.getOrDefault(option.getOptionCombinationId(), List.of()),
            option.getAdditionalPrice(), stock.getOrDefault(option.getOptionCombinationId(), 0)),
            Collectors.toList())));
  }

  void update(long productId, ProductContents input, UUID actor) {
    if (input.representativeImage() != null || input.images() != null || input.detailImages() != null) {
      updateImages(productId, input);
    }
    if (input.options() != null) {
      updateOptions(productId, input.options(), actor, true);
    }
  }

  void delete(long productId) {
    images.findByProductIdInAndDeletedAtIsNullOrderBySortOrderAscProductImageIdAsc(List.of(productId))
        .forEach(ProductImageEntity::delete);
    activeCombinations(List.of(productId)).forEach(ProductOptionCombinationEntity::deactivate);
  }

  private void updateImages(long productId, ProductContents input) {
    var existing =
        images.findByProductIdInAndDeletedAtIsNullOrderBySortOrderAscProductImageIdAsc(List.of(productId));
    for (var row : existing) {
      boolean changed = row.isRepresentative() ? input.representativeImage() != null
          : "DETAIL".equals(row.getImageType()) ? input.detailImages() != null : input.images() != null;
      if (changed) {
        row.delete();
      }
    }
    if (input.representativeImage() != null) {
      saveImage(productId, input.representativeImage(), "PRODUCT", true, 0);
    }
    saveImages(productId, input.images(), "PRODUCT");
    saveImages(productId, input.detailImages(), "DETAIL");
  }

  private void saveImages(long productId, List<Image> submitted, String type) {
    if (submitted == null) {
      return;
    }
    for (int index = 0; index < submitted.size(); index++) {
      saveImage(productId, submitted.get(index), type, false, index + 1);
    }
  }

  private void saveImage(long productId, Image image, String type, boolean representative, int index) {
    images.save(ProductImageEntity.create(productId, image.imageUrl(), image.contentType(),
        image.sizeBytes(), type, representative, index, image.mediaId()));
  }

  private Image image(ProductImageEntity row) {
    return new Image(row.getImageUuid(),
        mediaUrls.publicImageUrl(row.getMediaId(), row.getImageUrl(), row.getImagePath()),
        row.getContentType(), row.getSizeBytes(), row.getMediaId());
  }

  private List<ProductOptionCombinationEntity> activeCombinations(Collection<Long> productIds) {
    return combinations.findByProductIdInAndCombinationStatusOrderByOptionCombinationId(
        productIds, "ACTIVE");
  }

  Map<Long, List<Selection>> selections(List<Long> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return links.findSelections(ids).stream().collect(Collectors.groupingBy(
        ProductOptionCombinationValueRepository.OptionSelection::getCombinationId,
        Collectors.mapping(row -> new Selection(row.getName(), row.getValue()), Collectors.toList())));
  }

  Set<UUID> updateOptions(long productId, List<Option> submitted, UUID actor, boolean replaceAll) {
    if (submitted.isEmpty()) {
      throw new ProductInputException("상품에는 하나 이상의 판매 옵션이 필요합니다.");
    }
    var previous = activeCombinations(List.of(productId));
    var namesById = selections(previous.stream()
        .map(ProductOptionCombinationEntity::getOptionCombinationId).toList());
    var byUuid = previous.stream().collect(Collectors.toMap(
        ProductOptionCombinationEntity::getCombinationUuid, Function.identity()));
    var bySelection = new HashMap<Map<String, String>, ProductOptionCombinationEntity>();
    for (var option : previous) {
      bySelection.putIfAbsent(selectionKey(namesById.getOrDefault(option.getOptionCombinationId(),
          List.of())), option);
    }
    var requiredNames = selectionKey(submitted.get(0).values()).keySet();
    if (!replaceAll && bySelection.keySet().stream()
        .anyMatch(selection -> !selection.keySet().equals(requiredNames))) {
      throw new ProductInputException("상품의 모든 옵션 조합은 같은 항목으로 구성해야 합니다.");
    }
    var optionKeys = keys.findByProductIdOrderByOptionKeyId(productId);
    var keysByName = optionKeys.stream().collect(Collectors.toMap(
        ProductOptionKeyEntity::getOptionName, Function.identity(), (first, duplicate) -> first));
    Map<Long, Map<String, ProductOptionValueEntity>> valuesByKey = new HashMap<>();
    if (!optionKeys.isEmpty()) {
      var keyIds = optionKeys.stream().map(ProductOptionKeyEntity::getOptionKeyId).toList();
      for (var value : values.findByOptionKeyIdInOrderByOptionValueId(keyIds)) {
        valuesByKey.computeIfAbsent(value.getOptionKeyId(), ignored -> new HashMap<>())
            .putIfAbsent(value.getOptionValueName(), value);
      }
    }
    Set<Map<String, String>> suppliedSelections = new HashSet<>();
    Set<UUID> retained = new HashSet<>();
    for (Option input : submitted) {
      var key = selectionKey(input.values());
      if (!key.keySet().equals(requiredNames)) {
        throw new ProductInputException("상품의 모든 옵션 조합은 같은 항목으로 구성해야 합니다.");
      }
      if (!suppliedSelections.add(key)) {
        throw new ProductFailure(Kind.DUPLICATE_OPTION);
      }
      var option = input.combinationUuid() == null
          ? bySelection.get(key) : byUuid.get(input.combinationUuid());
      if (input.combinationUuid() != null && (option == null || !Objects.equals(key,
          selectionKey(namesById.getOrDefault(option.getOptionCombinationId(), List.of()))))) {
        throw new ProductInputException("기존 옵션의 값은 바꿀 수 없습니다. 새 옵션으로 추가해 주세요.");
      }
      if (!replaceAll && option != null && input.combinationUuid() == null) {
        throw new ProductFailure(Kind.DUPLICATE_OPTION);
      }
      boolean creating = option == null;
      if (creating) {
        if (input.expectedQuantity() != null) {
          throw new ProductInputException("새 옵션에는 기존 수량을 지정할 수 없습니다.");
        }
        option = createOption(productId, input, keysByName, valuesByKey);
      }
      option.changePrice(input.additionalPrice());
      retained.add(option.getCombinationUuid());
      long id = option.getOptionCombinationId();
      if (replaceAll) {
        setStock(id, input.stockQuantity(), creating ? Integer.valueOf(0) : input.expectedQuantity(), actor);
      }
    }
    if (replaceAll) {
      previous.stream().filter(option -> !retained.contains(option.getCombinationUuid()))
          .forEach(ProductOptionCombinationEntity::deactivate);
    }
    return retained;
  }

  void setStock(long id, int quantity, Integer expected, UUID actor) {
    if (expected == null || expected < 0 || quantity < 0) {
      throw new ProductInputException("기존 수량과 목표 수량에 0 이상의 정수를 입력해 주세요.");
    }
    var row = inventory.findByOptionCombinationId(id)
        .orElseGet(() -> inventory.save(ProductInventoryEntity.create(id, 0)));
    int before = row.getStockQuantity();
    if (before != expected) {
      throw new ProductFailure(Kind.STOCK_CONFLICT);
    }
    if (before != quantity) {
      row.changeStock(quantity);
      history.save(ProductInventoryHistoryEntity.adjustment(id, before, quantity, actor));
    }
  }

  private ProductOptionCombinationEntity createOption(long productId, Option input,
      Map<String, ProductOptionKeyEntity> keysByName,
      Map<Long, Map<String, ProductOptionValueEntity>> valuesByKey) {
    String label = input.values().stream().map(Selection::value).collect(Collectors.joining(" / "));
    if (label.length() > 200) {
      throw new ProductInputException("옵션 조합 표시명은 200자 이하여야 합니다.");
    }
    var option = combinations.save(ProductOptionCombinationEntity.create(
        productId, label.isEmpty() ? "기본" : label, input.additionalPrice()));
    for (Selection selection : input.values()) {
      var key = keysByName.computeIfAbsent(selection.name(),
          name -> keys.save(ProductOptionKeyEntity.create(productId, name, keysByName.size())));
      var choices = valuesByKey.computeIfAbsent(key.getOptionKeyId(), ignored -> new HashMap<>());
      var value = choices.computeIfAbsent(selection.value(),
          name -> values.save(ProductOptionValueEntity.create(key.getOptionKeyId(), name, choices.size())));
      links.save(ProductOptionCombinationValueEntity.link(option, value));
    }
    return option;
  }

  private static Map<String, String> selectionKey(List<Selection> selected) {
    Map<String, String> key = new HashMap<>();
    for (Selection value : selected) {
      if (value.name() == null || value.name().isBlank()
          || value.value() == null || value.value().isBlank()) {
        throw new ProductInputException("옵션 항목과 값을 입력해 주세요.");
      }
      if (key.putIfAbsent(value.name(), value.value()) != null) {
        throw new ProductInputException("한 옵션 조합에 같은 옵션 항목을 두 번 넣을 수 없습니다.");
      }
    }
    return key;
  }
}
