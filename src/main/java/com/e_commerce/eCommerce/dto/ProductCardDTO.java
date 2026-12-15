package com.e_commerce.eCommerce.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Lightweight product shape for storefront product cards / listing grids.
 * Field names match exactly what the storefront's productCardHtml() reads,
 * so the JSON can be rendered as-is.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductCardDTO {

    private Long productId;          // card id (cart / wishlist / quick view use this)
    private String name;
    private String brand;
    private String businessName;     // vendor / store name shown above the brand

    private String image;            // full URL or relative path (frontend resolves both)

    private String unit;             // e.g. "1 kg", "500 ml"
    private String unitPrice;        // e.g. "₹60 / kg"  (optional)

    private BigDecimal price;        // selling price
    private BigDecimal oldPrice;     // MRP / strike-through price (null if no discount)
    private Integer discountPercent; // null or 0 -> no "% OFF" ribbon

    private Double rating;           // 0.0 - 5.0
    private Integer reviewCount;

    private String stockLevel;       // "in_stock" | "low_stock" | "out_of_stock"
    private String deliveryEta;      // e.g. "Delivery in 2 days"
    private Boolean veg;             // false -> non-veg/non-food dot; null/true -> veg dot

    /* ---- small helpers for the mapper (optional) ---- */

    /** quantity -> the 3 values the card understands. lowStockThreshold e.g. 10 */
    public static String stockLevelOf(int quantity, int lowStockThreshold) {
        if (quantity <= 0) return "out_of_stock";
        if (quantity <= lowStockThreshold) return "low_stock";
        return "in_stock";
    }

    /** (oldPrice, price) -> whole-number discount %, 0 if there is no discount */
    public static int discountPercentOf(BigDecimal oldPrice, BigDecimal price) {
        if (oldPrice == null || price == null || oldPrice.signum() <= 0 || price.compareTo(oldPrice) >= 0) return 0;
        return oldPrice.subtract(price)
                .multiply(BigDecimal.valueOf(100))
                .divide(oldPrice, 0, java.math.RoundingMode.HALF_UP)
                .intValue();
    }
}