package com.teamon5.livepick.product.presentation;

import com.teamon5.livepick.product.application.InternalProductOptionSummary;
import com.teamon5.livepick.product.application.InternalProductQuery;
import com.teamon5.livepick.product.application.InternalProductSummary;
import com.teamon5.livepick.product.presentation.request.InternalProductLookupRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/v1/products")
@Tag(name = "내부 상품 조회", description = "숏폼·라이브 서비스가 내부망에서 상품 표시 정보를 조회합니다.")
public class InternalProductController {

  private final InternalProductQuery products;

  @GetMapping("/{productUuid}/options/{productOptionUuid}")
  @Operation(summary = "연결 상품 옵션 한 건 조회", responses = {
      @ApiResponse(responseCode = "200", description = "상품 옵션 카드", useReturnTypeSchema = true),
      @ApiResponse(responseCode = "400", description = "UUID 형식 오류", content = @Content),
      @ApiResponse(responseCode = "404", description = "조회 가능한 상품 또는 옵션이 없음",
          content = @Content)})
  public InternalProductOptionSummary getOption(
      @Parameter(description = "상품 공개 UUID") @PathVariable UUID productUuid,
      @Parameter(description = "상품 옵션 조합 UUID") @PathVariable UUID productOptionUuid) {
    return products.getOption(productUuid, productOptionUuid);
  }

  @GetMapping("/{productUuid}")
  @Operation(summary = "연결 상품 한 건 조회", description = "활성 옵션이 하나면 함께 반환합니다. 여러 개면 옵션 UUID를 지정합니다.",
      responses = {
          @ApiResponse(responseCode = "200", description = "상품 정보", useReturnTypeSchema = true),
          @ApiResponse(responseCode = "400", description = "UUID 형식 오류", content = @Content),
          @ApiResponse(responseCode = "404", description = "조회 가능한 상품 또는 옵션이 없음", content = @Content),
          @ApiResponse(responseCode = "409", description = "여러 옵션 중 하나를 선택해야 함",
              content = @Content)})
  public InternalProductOptionSummary getProduct(
      @Parameter(description = "상품 UUID", example = "ca0bcaf9-c946-4394-880a-f8faf98f94be")
      @PathVariable UUID productUuid,
      @Parameter(description = "활성 옵션이 여러 개인 상품에서 선택할 옵션 조합 UUID")
      @RequestParam(required = false) UUID productOptionUuid) {
    return products.getProduct(productUuid, productOptionUuid);
  }

  @GetMapping
  @Operation(summary = "연결 상품 여러 건 조회",
      description = "productUuids에 1~100개를 전달합니다. 첫 요청 순서를 유지하고 중복·조회 불가 상품은 "
          + "제외합니다. 조회 가능한 상품이 없으면 빈 배열을 반환합니다.",
      responses = {
          @ApiResponse(responseCode = "200", description = "상품 정보 배열", useReturnTypeSchema = true),
          @ApiResponse(responseCode = "400", description = "UUID 누락·형식 오류·100개 초과",
              content = @Content)})
  public List<InternalProductSummary> getProducts(
      @Valid @ParameterObject @ModelAttribute InternalProductLookupRequest request) {
    return products.getProducts(request.productUuids());
  }
}
