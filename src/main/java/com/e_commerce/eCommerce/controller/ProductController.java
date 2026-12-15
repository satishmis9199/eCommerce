package com.e_commerce.eCommerce.controller;

import com.e_commerce.eCommerce.CustomAnnotation.RequiresFeature;
import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.dto.*;
import com.e_commerce.eCommerce.dto.response.FestivalBannerResponseDto;
import com.e_commerce.eCommerce.dto.response.PagedResponse;
import com.e_commerce.eCommerce.service.CustomUserDetail;
import com.e_commerce.eCommerce.service.FestivalBannerService;
import com.e_commerce.eCommerce.service.ProductService;
import com.e_commerce.eCommerce.service.UserDashBoardService;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@AllArgsConstructor
@RequestMapping("/api/u1/v1/")
public class ProductController {
    private final ProductService productService;
    private final FestivalBannerService festivalBannerService;
    private final UserDashBoardService userDashBoardService;
    @GetMapping("festival-banner/active")
    @RequiresFeature("FESTIVAL_BANNER")
    public ResponseEntity<ApiResponse<FestivalBannerResponseDto>> getActiveFestivalBanner() {

        try {

            String tenantId = TenantContext.getTenantId();

            if (tenantId == null || tenantId.isBlank()) {

                return ResponseEntity
                        .status(HttpStatus.BAD_REQUEST)
                        .body(new ApiResponse<>(
                                false,
                                "Tenant information not found",
                                null
                        ));
            }

            FestivalBannerResponseDto response =
                    festivalBannerService.getActiveFestivalBanner(tenantId);

            if (response == null) {

                return ResponseEntity
                        .status(HttpStatus.NOT_FOUND)
                        .body(new ApiResponse<>(
                                false,
                                "No active festival banner found",
                                null
                        ));
            }

            return ResponseEntity
                    .status(HttpStatus.OK)
                    .body(new ApiResponse<>(
                            true,
                            "Active festival banner fetched successfully",
                            response
                    ));

        } catch (Exception e) {

            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(new ApiResponse<>(
                            false,
                            e.getMessage(),
                            null
                    ));
        }
    }

    @RequiresFeature("PRODUCT_MANAGEMENT")
    @GetMapping("all-products")
    public ResponseEntity<ApiResponse<PagedResponse<ProductCardResponseDTO>>> getAllProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        try {
            int safePage = Math.max(page, 0);
            int safeSize = Math.min(Math.max(size, 1), 50); // never let a client ask for 10,000 rows
            PagedResponse<ProductCardResponseDTO> result = userDashBoardService.findAllProducts(safePage, safeSize);
            return ResponseEntity.ok(
                    new ApiResponse<>(
                            true,
                            "Products fetched",
                            result
                    )
            );
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(
                            new ApiResponse<>(
                                    false,
                                    e.getMessage(),
                                    null
                            )
                    );
        }
    }
    // =========================================================================

    @RequiresFeature("PRODUCT_MANAGEMENT")
    @GetMapping("products/{productId}")
    public ResponseEntity<ApiResponse<ProductResponseDTOs>> getProductByProductId(@PathVariable Long productId) {
        try {
            ProductResponseDTOs productResponseDTOs = productService.findByProductId(productId);
            return ResponseEntity.ok(
                    new ApiResponse<>(
                            true,
                            "Product Detail fetched",
                            productResponseDTOs
                    )
            );
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(
                            new ApiResponse<>(
                                    false,
                                    e.getMessage()
                            )
                    );
        }
    }
    @RequiresFeature("PRODUCT_MANAGEMENT")
    @GetMapping("products/{productId}/related")
    public ResponseEntity<ApiResponse<List<RelatedProductDTO>>> getRelatedProduct(@PathVariable Long productId) {
        try {
            List<RelatedProductDTO> relatedProductDTOList = productService.getReleatedproducts(productId);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(
                            new ApiResponse<>(
                                    true,
                                    "Related Products Fetched",
                                    relatedProductDTOList
                            )
                    );
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(
                            new ApiResponse<>(
                                    false,
                                    e.getMessage(),
                                    null
                            )
                    );
        }
    }
    @RequiresFeature("FLASH_SALE")
    @GetMapping("/products/flash-sale")
    public ResponseEntity<ApiResponse<FlashSaleDashBoardResponseDTO>> getFlashProduct() {
        try {
            FlashSaleDashBoardResponseDTO flashSaleDashBoardResponseDTO = productService.getFlashSaleProduct();
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(
                            new ApiResponse<>(
                                    true,
                                    "Related Products Fetched",
                                    flashSaleDashBoardResponseDTO
                            )
                    );
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(
                            new ApiResponse<>(
                                    false,
                                    e.getMessage(),
                                    null
                            )
                    );
        }
    }

    @PostMapping("/orders/{orderId}/items/review")
    @RequiresFeature("PRODUCT_REVIEWS")
    public ResponseEntity<ApiResponse<?>> postReview(@AuthenticationPrincipal CustomUserDetail userDetail, @RequestBody ReviewRequetDTO reviewRequetDTO, @PathVariable String orderId) {
        try {
            String message = productService.addreviewToProduct(userDetail, reviewRequetDTO, orderId);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(
                            new ApiResponse<>(
                                    true,
                                    message,
                                    null
                            )
                    );
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(
                            new ApiResponse<>(
                                    false,
                                    e.getMessage(),
                                    null
                            )
                    );
        }
    }

}