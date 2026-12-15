package com.teamon5.livepick.product.infrastructure;

import com.teamon5.livepick.product.application.port.out.ProductImageStorage;
import com.teamon5.livepick.product.domain.ProductFailure;
import com.teamon5.livepick.product.domain.ProductFailure.Kind;
import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Component
class S3ProductImageStorage implements ProductImageStorage {

  private final String bucket;
  private final ProfileCredentialsProvider profileCredentials;
  private final S3Client client;
  private final S3Presigner presigner;

  S3ProductImageStorage(@Value("${AWS_S3_BUCKET:}") String bucket,
      @Value("${AWS_S3_REGION:ap-northeast-2}") String region,
      @Value("${AWS_PROFILE:}") String profile) {
    this.bucket = bucket;
    if (bucket.isBlank()) {
      profileCredentials = null;
      client = null;
      presigner = null;
      return;
    }
    var clientBuilder = S3Client.builder().region(Region.of(region))
        .overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(5)));
    var presignerBuilder = S3Presigner.builder().region(Region.of(region));
    profileCredentials = profile.isBlank() ? null : ProfileCredentialsProvider.create(profile);
    if (profileCredentials != null) {
      clientBuilder.credentialsProvider(profileCredentials);
      presignerBuilder.credentialsProvider(profileCredentials);
    }
    client = clientBuilder.build();
    presigner = presignerBuilder.build();
  }

  @Override
  public Upload presign(String key, String type, Duration ttl) {
    requireBucket();
    try {
      var signed = presigner.presignPutObject(request -> request.signatureDuration(ttl)
          .putObjectRequest(put -> put.bucket(bucket).key(key).contentType(type).ifNoneMatch("*")));
      Map<String, String> headers = new HashMap<>();
      signed.signedHeaders().forEach((name, values) -> {
        if (!"host".equalsIgnoreCase(name)) {
          headers.put(name, String.join(",", values));
        }
      });
      return new Upload(signed.url().toExternalForm(), Map.copyOf(headers));
    } catch (SdkException ex) {
      throw new ProductFailure(Kind.MEDIA_STORAGE_UNAVAILABLE, ex);
    }
  }

  @Override
  public Optional<Metadata> head(String key) {
    requireBucket();
    try {
      var object = client.headObject(request -> request.bucket(bucket).key(key));
      return Optional.of(new Metadata(object.contentType(), object.contentLength()));
    } catch (S3Exception ex) {
      if (ex.statusCode() == 404) {
        return Optional.empty();
      }
      throw new ProductFailure(Kind.MEDIA_STORAGE_UNAVAILABLE, ex);
    } catch (SdkException ex) {
      throw new ProductFailure(Kind.MEDIA_STORAGE_UNAVAILABLE, ex);
    }
  }

  @Override
  public URI presignRead(String key, Duration ttl) {
    requireBucket();
    try {
      var signed = presigner.presignGetObject(request -> request.signatureDuration(ttl)
          .getObjectRequest(get -> get.bucket(bucket).key(key)));
      return URI.create(signed.url().toExternalForm());
    } catch (SdkException ex) {
      throw new ProductFailure(Kind.MEDIA_STORAGE_UNAVAILABLE, ex);
    }
  }

  private void requireBucket() {
    if (bucket.isBlank()) {
      throw new ProductFailure(Kind.MEDIA_STORAGE_UNAVAILABLE);
    }
  }

  @PreDestroy
  void close() {
    if (client != null) {
      client.close();
      presigner.close();
    }
    if (profileCredentials != null) {
      profileCredentials.close();
    }
  }
}
