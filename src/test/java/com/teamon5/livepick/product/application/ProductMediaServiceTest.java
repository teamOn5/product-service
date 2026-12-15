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
import com.teamon5.livepick.product.domain.models.ProductMedia;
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
  private final ProductImageStorage storage = mock(ProductImageStorage.class);
  private final ProductMediaService service =
      new ProductMediaService(repository, storage, mock(ShopClient.class), 300, 120, "");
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
  void pendingMediaDoesNotGetASignedReadUrl() {
    var row = pending(Instant.now().plusSeconds(60));
    when(repository.findById(id)).thenReturn(Optional.of(row));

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
}
