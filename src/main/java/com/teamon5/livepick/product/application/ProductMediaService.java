package com.teamon5.livepick.product.application;

import com.teamon5.livepick.product.application.ProductContents.Image;
import com.teamon5.livepick.product.application.port.out.ProductImageStorage;
import com.teamon5.livepick.product.domain.ProductFailure;
import com.teamon5.livepick.product.domain.ProductFailure.Kind;
import com.teamon5.livepick.product.domain.ProductInputException;
import com.teamon5.livepick.product.domain.models.ProductImageEntity;
import com.teamon5.livepick.product.domain.models.ProductMedia;
import com.teamon5.livepick.product.infrastructure.ProductImageRepository;
import com.teamon5.livepick.product.infrastructure.ProductMediaRepository;
import com.teamon5.livepick.product.infrastructure.ShopClient;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductMediaService {

  public static final int MAX_BYTES = 10 * 1024 * 1024;
  public static final String READ_PATH = "/api/v1/products/media";
  private static final Pattern FILE_ID =
      Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

  private final ProductMediaRepository media;
  private final ProductImageRepository images;
  private final ProductImageStorage storage;
  private final ShopClient shops;
  private final Duration uploadTtl;
  private final Duration downloadTtl;
  private final String mediaApiOrigin;

  public ProductMediaService(ProductMediaRepository media, ProductImageRepository images,
      ProductImageStorage storage, ShopClient shops,
      @Value("${MEDIA_UPLOAD_TTL_SECONDS:300}") long uploadTtlSeconds,
      @Value("${MEDIA_DOWNLOAD_TTL_SECONDS:600}") long downloadTtlSeconds,
      @Value("${MEDIA_API_ORIGIN:}") String mediaApiOrigin) {
    this.media = media;
    this.images = images;
    this.storage = storage;
    this.shops = shops;
    this.uploadTtl = signatureDuration(uploadTtlSeconds);
    this.downloadTtl = signatureDuration(downloadTtlSeconds);
    this.mediaApiOrigin = mediaApiOrigin.strip().replaceAll("/+$", "");
    if (!this.mediaApiOrigin.isEmpty()) {
      var origin = URI.create(this.mediaApiOrigin);
      if (!("https".equalsIgnoreCase(origin.getScheme())
          || "http".equalsIgnoreCase(origin.getScheme())) || origin.getHost() == null
          || !origin.getRawPath().isEmpty() || origin.getRawQuery() != null
          || origin.getRawFragment() != null || origin.getRawUserInfo() != null
          || this.mediaApiOrigin.length() > 900) {
        throw new IllegalArgumentException("MEDIA_API_ORIGIN must be an HTTP(S) origin");
      }
    }
  }

  public enum Purpose { PRODUCT_IMAGE }

  public record Issued(UUID uploadId, String uploadUrl, String mediaKey, long expiresIn,
                       Map<String, String> requiredHeaders) {}

  public record Completed(UUID mediaId, String mediaKey, String fileUrl, String originalFileName,
                          String contentType, long fileSize, Purpose purpose, Instant createdAt) {}

  @Transactional
  public Issued issue(UUID actor, UUID shop, String filename, String contentType, long size) {
    shops.authorizedShopName(actor, shop);
    var id = UUID.randomUUID();
    String extension = switch (contentType) {
      case "image/jpeg" -> ".jpg";
      case "image/png" -> ".png";
      case "image/webp" -> ".webp";
      default -> throw new ProductInputException("지원하지 않는 이미지 형식입니다.");
    };
    String key = "products/" + shop + "/" + id + extension;
    Instant expiresAt = Instant.now().plus(uploadTtl);
    var upload = storage.presign(key, contentType, uploadTtl);
    media.save(new ProductMedia(id, shop, actor, filename, contentType, size, key, expiresAt));
    return new Issued(id, upload.url(), key, uploadTtl.toSeconds(), upload.headers());
  }

  @Transactional
  public Completed complete(UUID actor, UUID shop, UUID id) {
    shops.authorizedShopName(actor, shop);
    var row = media.findForUpdateByIdAndShopUuidAndAccountId(id, shop, actor)
        .orElseThrow(() -> new ProductFailure(Kind.MEDIA_NOT_FOUND));
    if (row.getCompletedAt() == null) {
      if (!row.getExpiresAt().isAfter(Instant.now())) {
        throw new ProductFailure(Kind.MEDIA_UPLOAD_CONFLICT);
      }
      var object = storage.head(row.getObjectKey())
          .orElseThrow(() -> new ProductFailure(Kind.MEDIA_UPLOAD_CONFLICT));
      if (object.size() != row.getFileSize() || !row.getContentType().equals(object.contentType())) {
        throw new ProductFailure(Kind.MEDIA_UPLOAD_CONFLICT);
      }
      row.complete(Instant.now().truncatedTo(ChronoUnit.MICROS), fileUrl(id));
    }
    return new Completed(row.getId(), row.getObjectKey(), fileUrl(id),
        row.getOriginalFileName(), row.getContentType(), row.getFileSize(), Purpose.PRODUCT_IMAGE,
        row.getCompletedAt());
  }

  @Transactional(readOnly = true)
  public Image resolve(UUID actor, UUID shop, UUID id) {
    var row = media.findByIdAndShopUuidAndAccountId(id, shop, actor)
        .orElseThrow(() -> new ProductFailure(Kind.MEDIA_NOT_FOUND));
    if (row.getCompletedAt() == null) {
      throw new ProductFailure(Kind.MEDIA_UPLOAD_CONFLICT);
    }
    return new Image(null, fileUrl(id), row.getContentType(), row.getFileSize(), row.getId());
  }

  /**
   * 상품 응답 imageUrl. `/api/v1/products/media/{fileId}` 만 사용한다.
   * fileId 는 media_id, image_path 파일명, 또는 저장된 image_url 에서 뽑는다.
   */
  public String publicImageUrl(UUID mediaId, String storedUrl, String imagePath) {
    if (mediaId != null) {
      return fileUrl(mediaId);
    }
    return extractFileId(imagePath)
        .or(() -> extractFileId(storedUrl))
        .map(this::fileUrl)
        .orElse(storedUrl);
  }

  @Transactional(readOnly = true)
  public URI getDownloadLocation(UUID id) {
    var completed = media.findById(id).filter(candidate -> candidate.getCompletedAt() != null);
    if (completed.isPresent()) {
      return storage.presignRead(completed.get().getObjectKey(), downloadTtl);
    }

    ProductImageEntity image = images.findFirstByFileId(id.toString())
        .orElseThrow(() -> new ProductFailure(Kind.MEDIA_NOT_FOUND));
    if (image.getImagePath() != null && !image.getImagePath().isBlank()) {
      return storage.presignRead(image.getImagePath(), downloadTtl);
    }
    if (image.getMediaId() != null) {
      var row = media.findById(image.getMediaId())
          .filter(candidate -> candidate.getCompletedAt() != null)
          .orElseThrow(() -> new ProductFailure(Kind.MEDIA_NOT_FOUND));
      return storage.presignRead(row.getObjectKey(), downloadTtl);
    }
    throw new ProductFailure(Kind.MEDIA_NOT_FOUND);
  }

  private Optional<UUID> extractFileId(String value) {
    if (value == null || value.isBlank()) {
      return Optional.empty();
    }
    Matcher matcher = FILE_ID.matcher(value);
    if (!matcher.find()) {
      return Optional.empty();
    }
    try {
      return Optional.of(UUID.fromString(matcher.group()));
    } catch (IllegalArgumentException ignored) {
      return Optional.empty();
    }
  }

  private String fileUrl(UUID mediaId) {
    return mediaApiOrigin + READ_PATH + "/" + mediaId;
  }

  private static Duration signatureDuration(long seconds) {
    if (seconds < 1 || seconds > 604_800) {
      throw new IllegalArgumentException("Product media URL TTL must be 1–604800 seconds");
    }
    return Duration.ofSeconds(seconds);
  }
}
