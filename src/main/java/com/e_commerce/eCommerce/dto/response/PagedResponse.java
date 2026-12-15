package com.e_commerce.eCommerce.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

/**
 * Generic page wrapper. Field names (content / last / totalElements ...)
 * are exactly what the storefront's "All Products" scroll reads.
 */
@Getter
@AllArgsConstructor
public class PagedResponse<T> {
    private List<T> content;
    private int page;            // current page, 0-indexed
    private int size;            // page size used
    private long totalElements;  // total products in the catalog
    private int totalPages;
    private boolean last;        // true when there is nothing after this page
}