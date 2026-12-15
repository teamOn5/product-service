package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.ProductMediaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping(ProductMediaService.READ_PATH)
@Tag(name = "상품 이미지 조회", description = "이미지를 S3 주소 노출 없이 보여준다")
public class ProductMediaController {

  private final ProductMediaService media;

  @GetMapping("/{mediaId}")
  @Operation(
      summary = "상품 이미지 조회",
      description = "완료된 상품 미디어의 임시 조회 URL(S3 Presigned GET)로 302 리다이렉트한다. "
          + "백엔드는 파일 바이트를 다루지 않는다. 응답은 캐시하지 않는다.")
  @ApiResponse(responseCode = "302", description = "임시 조회 URL로 이동")
  @ApiResponse(responseCode = "404", description = "미디어가 없거나 업로드가 완료되지 않음")
  public ResponseEntity<Void> download(
      @Parameter(description = "미디어 ID") @PathVariable UUID mediaId) {
    return ResponseEntity.status(HttpStatus.FOUND)
        .location(media.getDownloadLocation(mediaId))
        .cacheControl(CacheControl.noStore())
        .build();
  }
}
