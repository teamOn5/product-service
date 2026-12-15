package com.teamon5.livepick.product.presentation;

import com.msa.common.auth.AuthContextHolder;
import com.msa.common.web.response.ApiResponse;
import com.msa.common.web.response.ApiResponses;
import com.teamon5.livepick.product.application.ProductMediaService;
import com.teamon5.livepick.product.application.ProductMediaService.Completed;
import com.teamon5.livepick.product.application.ProductMediaService.Issued;
import com.teamon5.livepick.product.presentation.request.ProductMediaUploadRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/seller/shops/{shopUuid}/products/media")
@SecurityRequirement(name = "accessToken")
@Tag(name = "판매자 상품 이미지")
public class SellerProductMediaController {

  private final ProductMediaService media;

  @PostMapping("/upload-url")
  @Operation(summary = "상품 이미지 임시 업로드 URL 발급")
  public ResponseEntity<ApiResponse<Issued>> issue(@PathVariable UUID shopUuid,
      @Valid @RequestBody ProductMediaUploadRequest request) {
    return ApiResponses.created(media.issue(AuthContextHolder.require().accountId(), shopUuid,
        request.originalFileName(), request.contentType(), request.fileSize()));
  }

  @PostMapping("/{uploadId}/complete")
  @Operation(summary = "파일 확인 및 상품 미디어 등록", description = "요청 본문은 필요하지 않습니다.")
  public ResponseEntity<ApiResponse<Completed>> complete(@PathVariable UUID shopUuid,
      @PathVariable UUID uploadId) {
    return ApiResponses.ok(media.complete(AuthContextHolder.require().accountId(), shopUuid,
        uploadId));
  }
}
