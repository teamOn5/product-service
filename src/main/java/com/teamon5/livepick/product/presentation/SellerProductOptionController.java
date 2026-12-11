package com.teamon5.livepick.product.presentation;

import com.msa.common.auth.AuthContextHolder;
import com.teamon5.livepick.product.application.ProductOptionService.OptionInfo;
import com.teamon5.livepick.product.application.ProductOptionService;
import com.teamon5.livepick.product.application.ProductOptionService.OptionPage;
import com.teamon5.livepick.product.presentation.request.ProductOptionCreateRequest;
import com.teamon5.livepick.product.presentation.request.ProductOptionUpdateRequest;
import com.teamon5.livepick.product.presentation.request.SellerProductListRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequiredArgsConstructor
@Tag(name = "판매자 상품 옵션")
@SecurityRequirement(name = "accessToken")
@RequestMapping("/api/v1/seller/shops/{shopUuid}/products/{productUuid}/options")
public class SellerProductOptionController {

  private final ProductOptionService options;

  @PostMapping
  @Operation(summary = "옵션 등록")
  public ResponseEntity<OptionInfo> createOption(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @Valid @RequestBody ProductOptionCreateRequest request) {
    var option = options.createOption(
        AuthContextHolder.require().accountId(), shopUuid, productUuid, request.toOption());
    var location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{uuid}")
        .buildAndExpand(option.combinationUuid()).toUri();
    return ResponseEntity.created(location).body(option);
  }

  @GetMapping
  @Operation(summary = "옵션 목록 조회")
  public OptionPage listOptions(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @Valid @ParameterObject @ModelAttribute SellerProductListRequest request) {
    return options.listOptions(
        AuthContextHolder.require().accountId(), shopUuid, productUuid, request.page(), request.size());
  }

  @GetMapping("/{optionUuid}")
  @Operation(summary = "옵션 상세 조회")
  public OptionInfo getOption(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @PathVariable UUID optionUuid) {
    return options.getOption(
        AuthContextHolder.require().accountId(), shopUuid, productUuid, optionUuid);
  }

  @PatchMapping("/{optionUuid}")
  @Operation(summary = "옵션 추가금 수정")
  public OptionInfo updateOption(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @PathVariable UUID optionUuid,
      @Valid @RequestBody ProductOptionUpdateRequest request) {
    return options.updateOption(
        AuthContextHolder.require().accountId(), shopUuid, productUuid, optionUuid, request.additionalPrice());
  }

  @DeleteMapping("/{optionUuid}")
  @Operation(summary = "옵션 삭제")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteOption(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @PathVariable UUID optionUuid) {
    options.deleteOption(
        AuthContextHolder.require().accountId(), shopUuid, productUuid, optionUuid);
  }
}
