package com.teamon5.livepick.product.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.teamon5.livepick.product.application.port.out.ProductImageStorage;
import com.teamon5.livepick.product.application.port.out.ProductImageStorage.Metadata;
import com.teamon5.livepick.product.domain.ProductFailure;
import com.teamon5.livepick.product.domain.models.ProductImageEntity;
import com.teamon5.livepick.product.domain.models.ProductMedia;
import com.teamon5.livepick.product.infrastructure.ProductImageRepository;
import com.teamon5.livepick.product.infrastructure.ProductMediaRepository;
import com.teamon5.livepick.product.infrastructure.ShopClient;
import com.teamon5.livepick.product.presentation.ProductMediaController;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProductMediaServiceTest {

  private final ProductMediaRepository repository = mock(ProductMediaRepository.class);
  private final ProductImageRepository images = mock(ProductImageRepository.class);
  private final ProductImageStorage storage = mock(ProductImageStorage.class);
  private final ProductMediaService service =
      new ProductMediaService(repository, images, storage, mock(ShopClient.class), 300, 120, "");
  private final UUID actor = UUID.randomUUID();
  private final UUID shop = UUID.randomUUID();
  private final UUID id = UUID.randomUUID();
  private final String key = "products/image.png";
  private final String url = ProductMediaService.READ_PATH + "/" + id;

  @Test
  void completesOnceAndResolvesOnlyVerifiedMetadata() {
    var row = pending(Instant.now().plusSeconds(60));
    when(storage.head(key)).thenReturn(Optional.of(new Metadata("image/png", 316481)));
    when(repository.findByIdAndShopUuidAndAccountId(id, shop, actor)).thenReturn(Optional.of(row));

    var result = service.complete(actor, shop, id);
    assertThat(service.complete(actor, shop, id)).isEqualTo(result);
    assertThat(result.mediaId()).isEqualTo(id);
    assertThat(result.fileUrl()).isEqualTo(url);
    assertThat(service.resolve(actor, shop, id).imageUrl()).isEqualTo(url);
    verify(storage).head(key);
  }

  @Test
  void redirectsCompletedMediaToAnExpiringUrlWithoutCaching() {
    var row = pending(Instant.now().plusSeconds(60));
    row.complete(Instant.now(), url);
    when(repository.findById(id)).thenReturn(Optional.of(row));
    var signed = URI.create("https://bucket.example.com/image.png?signature=temporary");
    when(storage.presignRead(key, Duration.ofSeconds(120))).thenReturn(signed);

    var response = new ProductMediaController(service).download(id);

    assertThat(response.getStatusCode().value()).isEqualTo(302);
    assertThat(response.getHeaders().getLocation()).isEqualTo(signed);
    assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
  }

  @Test
  void buildsPublicUrlFromImagePathFileId() {
    UUID fileId = UUID.fromString("908df440-9ebe-4aff-bdfd-30d19a1966cb");
    assertThat(service.publicImageUrl(null,
        "/api/v1/products/media/" + fileId,
        "product/" + fileId + ".jpg"))
        .isEqualTo(ProductMediaService.READ_PATH + "/" + fileId);
    assertThat(service.publicImageUrl(null,
        "/api/v1/product/media/" + fileId,
        "product/" + fileId + ".jpg"))
        .isEqualTo(ProductMediaService.READ_PATH + "/" + fileId);
  }

  @Test
  void redirectsUsingProductImagePathAsS3Key() {
    UUID fileId = UUID.fromString("908df440-9ebe-4aff-bdfd-30d19a1966cb");
    String objectKey = "product/" + fileId + ".jpg";
    var image = ProductImageEntity.create(1L, "/api/v1/products/media/" + fileId,
        "image/jpeg", 100, "PRODUCT", true, 0, null);
    setImagePath(image, objectKey);
    when(repository.findById(fileId)).thenReturn(Optional.empty());
    when(images.findFirstByFileId(fileId.toString())).thenReturn(Optional.of(image));
    var signed = URI.create("https://bucket.example.com/" + objectKey + "?signature=temporary");
    when(storage.presignRead(objectKey, Duration.ofSeconds(120))).thenReturn(signed);

    assertThat(service.getDownloadLocation(fileId)).isEqualTo(signed);
  }

  @Test
  void rejectsWhenProductImageHasNoPathOrMedia() {
    UUID fileId = UUID.randomUUID();
    var image = ProductImageEntity.create(1L, "/api/v1/products/media/" + fileId,
        "image/jpeg", 100, "PRODUCT", true, 0, null);
    when(repository.findById(fileId)).thenReturn(Optional.empty());
    when(images.findFirstByFileId(fileId.toString())).thenReturn(Optional.of(image));

    assertThatThrownBy(() -> service.getDownloadLocation(fileId))
        .isInstanceOf(ProductFailure.class).hasMessage("MEDIA_NOT_FOUND");
    verifyNoInteractions(storage);
  }

  @Test
  void pendingMediaDoesNotGetASignedReadUrl() {
    var row = pending(Instant.now().plusSeconds(60));
    when(repository.findById(id)).thenReturn(Optional.of(row));
    when(images.findFirstByFileId(id.toString())).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.getDownloadLocation(id))
        .isInstanceOf(ProductFailure.class).hasMessage("MEDIA_NOT_FOUND");
    verifyNoInteractions(storage);
  }

  @Test
  void rejectsMissingFileAndMetadataMismatch() {
    var row = pending(Instant.now().plusSeconds(60));
    when(storage.head(key)).thenReturn(Optional.empty(),
        Optional.of(new Metadata("image/png", 316482)));

    for (int attempt = 0; attempt < 2; attempt++) {
      assertThatThrownBy(() -> service.complete(actor, shop, id))
          .isInstanceOf(ProductFailure.class).hasMessage("MEDIA_UPLOAD_CONFLICT");
    }
    assertThat(row.getCompletedAt()).isNull();
  }

  @Test
  void rejectsExpiredUploadsAndUnknownOwnersBeforeCallingStorage() {
    pending(Instant.now().minusSeconds(1));

    assertThatThrownBy(() -> service.complete(actor, shop, id))
        .isInstanceOf(ProductFailure.class).hasMessage("MEDIA_UPLOAD_CONFLICT");
    assertThatThrownBy(() -> service.complete(UUID.randomUUID(), shop, id))
        .isInstanceOf(ProductFailure.class).hasMessage("MEDIA_NOT_FOUND");
    verifyNoInteractions(storage);
  }

  private ProductMedia pending(Instant expiresAt) {
    var row = new ProductMedia(id, shop, actor, "autumn.png", "image/png", 316481, key, expiresAt);
    when(repository.findForUpdateByIdAndShopUuidAndAccountId(id, shop, actor))
        .thenReturn(Optional.of(row));
    return row;
  }

  private static void setImagePath(ProductImageEntity image, String path) {
    try {
      var field = ProductImageEntity.class.getDeclaredField("imagePath");
      field.setAccessible(true);
      field.set(image, path);
    } catch (ReflectiveOperationException exception) {
      throw new IllegalStateException(exception);
    }
  }
}
