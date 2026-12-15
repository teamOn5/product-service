package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.ProductMediaService;
import io.swagger.v3.oas.annotations.Operation;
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
@Tag(name = "상품 이미지 조회")
public class ProductMediaController {

  private final ProductMediaService media;

  @GetMapping("/{mediaId}")
  @Operation(summary = "상품 이미지 조회", description = "완료된 이미지의 임시 조회 URL로 이동합니다.")
  @ApiResponse(responseCode = "302", description = "임시 조회 URL 반환")
  @ApiResponse(responseCode = "404", description = "완료된 이미지 없음")
  public ResponseEntity<Void> getMedia(@PathVariable UUID mediaId) {
    return ResponseEntity.status(HttpStatus.FOUND)
        .location(media.getDownloadLocation(mediaId))
        .cacheControl(CacheControl.noStore())
        .build();
  }
}
