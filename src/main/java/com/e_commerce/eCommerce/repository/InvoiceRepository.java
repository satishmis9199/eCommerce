package com.e_commerce.eCommerce.repository;

import com.e_commerce.eCommerce.entity.Invoice;
import com.e_commerce.eCommerce.entity.InvoiceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    Optional<Invoice> findByOrderId(Long orderId);
    @Query("""
            SELECT i.pdfUrl as url,i.id as invoiceId,i.status as Status,i.generatedAt as invoiceGeneratedAt from Invoice i where i.orderId =:orderId and i.tenantId =:tenantid
            """)
    Map<String, Object> findOrderInvoice(@Param("orderId") String orderId, @Param("tenantid") String tenantid);

    Invoice findByIdAndTenantId(Long id, String tenantId);
    @Query("""
    SELECT
        i.orderId,
        CASE
            WHEN i.status = :invoiceStatus THEN TRUE
            ELSE FALSE
        END
    FROM Invoice i
    WHERE i.tenantId = :tenantId
    AND i.orderId IN :orderids
""")
    List<Object[]> findInvoiceGenrationstatus(
            @Param("tenantId") String tenantId,
            @Param("orderids") Set<Long> orderids,
            @Param("invoiceStatus") InvoiceStatus invoiceStatus
    );
  }
