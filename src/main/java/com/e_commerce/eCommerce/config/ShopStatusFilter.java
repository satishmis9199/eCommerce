package com.e_commerce.eCommerce.config;

import com.e_commerce.eCommerce.constants.GlobalConstants;
import com.e_commerce.eCommerce.service.VendorService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Slf4j
@Component
public class ShopStatusFilter extends OncePerRequestFilter {

    private static final List<String> RESTRICTED_PAGES = List.of(
            "/home.html",
            "/home1.html",
            "/kirana-shop.html"
    );

    @Autowired
    private VendorService vendorService;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String uri = request.getRequestURI();

        boolean isRestrictedPage = RESTRICTED_PAGES.stream().anyMatch(uri::startsWith);
        boolean isCloseShopUri = uri.equals(GlobalConstants.CloseShopUrI);
        boolean shouldCheckShopStatus = isRestrictedPage
                || uri.startsWith("/u1/v1/checkout")
                || uri.startsWith("/u1/v1/orders");

        if (!isCloseShopUri && !shouldCheckShopStatus) {
            filterChain.doFilter(request, response);
            return;
        }

        String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        String rawCategory = vendorService.getBussinessCategory(tenantId);
        String category = (rawCategory != null && !rawCategory.isBlank()) ? rawCategory.trim() : "Unknown";
        String allowedPage = vendorService.getAllowedPageForCategory(category);

        if (isCloseShopUri) {
            if (vendorService.isShopOpen(tenantId)) {
                response.sendRedirect(allowedPage != null ? allowedPage : "/home.html");
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }

        if (isRestrictedPage && allowedPage != null && !uri.startsWith(allowedPage)) {
            log.info("Access denied for tenantId '{}': category '{}' cannot access uri '{}', redirecting to '{}'",
                    tenantId, category, uri, allowedPage);
            vendorService.redirectToError(response, category, uri, allowedPage);
            return;
        }

        if (!vendorService.isShopOpen(tenantId)) {
            response.sendRedirect(GlobalConstants.CloseShopUrI);
            return;
        }

        filterChain.doFilter(request, response);
    }
}