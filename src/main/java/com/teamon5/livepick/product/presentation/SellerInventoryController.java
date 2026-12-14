package com.teamon5.livepick.product.presentation;

import static com.teamon5.livepick.product.presentation.SellerProductController.requireAccountId;

import com.teamon5.livepick.product.application.InventoryQueryService;
import com.teamon5.livepick.product.application.ProductContents.Option;
import com.teamon5.livepick.product.application.SellerInventoryCommands;
import com.teamon5.livepick.product.application.SellerInventoryCommands.Stock;
import com.teamon5.livepick.product.application.port.out.InventoryReadPort.OptionPage;
import com.teamon5.livepick.product.presentation.request.SellerProductListRequest;
import com.teamon5.livepick.product.presentation.request.StockQuantity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/seller/shops/{shopUuid}/products/{productUuid}/inventories")
@Tag(name = "판매자 상품 재고")
@SecurityRequirement(name = "accessToken")
public class SellerInventoryController {

  private final SellerInventoryCommands commands;
  private final InventoryQueryService queries;

  public record RegisterStock(@NotNull @StockQuantity @Min(0) Integer stockQuantity) {}

  public record UpdateStock(@NotNull @StockQuantity @Min(0) Integer expectedQuantity,
                            @NotNull @StockQuantity @Min(0) Integer stockQuantity) {}

  @PostMapping("/{optionUuid}")
  @Operation(summary = "옵션의 최초 재고 등록")
  @ResponseStatus(HttpStatus.CREATED)
  public Stock register(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @PathVariable UUID optionUuid,
      @Parameter(hidden = true) @RequestHeader(value = "X-Account-Id", required = false) UUID accountId,
      @Valid @RequestBody RegisterStock request) {
    return commands.save(requireAccountId(accountId), shopUuid, productUuid, optionUuid, null, request.stockQuantity());
  }

  @GetMapping("/{optionUuid}")
  @Operation(summary = "옵션 재고 조회")
  public Option getInventory(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @PathVariable UUID optionUuid,
      @Parameter(hidden = true) @RequestHeader(value = "X-Account-Id", required = false) UUID accountId) {
    return queries.getOption(requireAccountId(accountId), shopUuid, productUuid, optionUuid);
  }

  @GetMapping
  @Operation(summary = "옵션 재고 목록 조회")
  public OptionPage listInventories(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @Parameter(hidden = true) @RequestHeader(value = "X-Account-Id", required = false) UUID accountId,
      @Valid @ModelAttribute @ParameterObject SellerProductListRequest request) {
    return queries.listOptions(requireAccountId(accountId), shopUuid, productUuid, request.page(), request.size());
  }

  @PatchMapping("/{optionUuid}")
  @Operation(summary = "기존 수량 확인 후 재고 수정")
  public Stock update(
      @PathVariable UUID shopUuid,
      @PathVariable UUID productUuid,
      @PathVariable UUID optionUuid,
      @Parameter(hidden = true) @RequestHeader(value = "X-Account-Id", required = false) UUID accountId,
      @Valid @RequestBody UpdateStock request) {
    return commands.save(requireAccountId(accountId), shopUuid, productUuid, optionUuid, request.expectedQuantity(), request.stockQuantity());
  }
}
