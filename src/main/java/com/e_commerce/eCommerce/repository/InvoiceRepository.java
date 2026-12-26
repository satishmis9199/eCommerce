package com.e_commerce.eCommerce.repository;

import com.e_commerce.eCommerce.entity.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Map;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    Optional<Invoice> findByOrderId(Long orderId);
    @Query("""
            SELECT i.pdfUrl as url,i.status as Status from Invoice i where i.orderId =:orderId and i.tenantId =:tenantid
            """)
    Map<String, Object> findOrderInvoice(@Param("orderId") String orderId, @Param("tenantid") String tenantid);
}
