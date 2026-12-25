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

@Slf4j
@Component
public class ShopStatusFilter extends OncePerRequestFilter {
    @Autowired
    private VendorService vendorService;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String uri = request.getRequestURI();
        String tenantId = TenantContext.getTenantId();
        String category = vendorService.getBussinessCategory(tenantId).toLowerCase();
        String allowedPage = vendorService.getAllowedPageForCategory(category);

        if (uri.equals(GlobalConstants.CloseShopUrI)) {
            if (vendorService.isShopOpen(tenantId)) {
                response.sendRedirect(allowedPage);
                return;
            }

            filterChain.doFilter(request, response);
            return;
        }

        boolean shouldCheckShopStatus =
                uri.startsWith("/u1/v1/checkout")
                        || uri.startsWith("/u1/v1/orders")
                        || uri.startsWith("/home1.html")
                        || uri.startsWith("/home.html")
                        || uri.startsWith("/kirana-shop.html");

        if (!shouldCheckShopStatus) {
            filterChain.doFilter(request, response);
            return;
        }
        if (category == null) {
            category = "Unknown";
        }
        boolean isRestrictedPage = uri.startsWith("/home1.html")
                || uri.startsWith("/home.html")
                || uri.startsWith("/kirana-shop.html");

        if (isRestrictedPage && allowedPage != null && !uri.startsWith(allowedPage)) {
            log.info("Access denied for tenantId '{}': category '{}' cannot access uri '{}', redirecting to '{}'", tenantId, category, uri, allowedPage);
            vendorService.redirectToError(response, category, uri, allowedPage);
            return;
        }
        if (!vendorService.isShopOpen(tenantId)) {
            response.sendRedirect("/api/shop-closed");
            return;
        }
        filterChain.doFilter(request, response);
    }
}