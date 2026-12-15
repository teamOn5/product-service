package com.teamon5.livepick.product.application.port.out;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

public interface ProductImageStorage {

  record Upload(String url, Map<String, String> headers) {}

  record Metadata(String contentType, long size) {}

  Upload presign(String key, String contentType, Duration ttl);

  Optional<Metadata> head(String key);

  URI presignRead(String key, Duration ttl);
}
