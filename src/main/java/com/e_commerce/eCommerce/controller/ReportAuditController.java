package com.e_commerce.eCommerce.controller;

import com.e_commerce.eCommerce.config.TenantContext;
import com.e_commerce.eCommerce.dto.ApiResponse;
import com.e_commerce.eCommerce.dto.response.ReportDownloadAuditDTO;
import com.e_commerce.eCommerce.service.CustomUserDetail;
import com.e_commerce.eCommerce.service.ReportAuditServiceImpl;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@AllArgsConstructor
@RequestMapping("/vendor/v1/reports/audit")
public class ReportAuditController {
    private final ReportAuditServiceImpl reportAuditService;

    @GetMapping
    public ResponseEntity<ApiResponse<?>> getReportAuditData(@AuthenticationPrincipal CustomUserDetail userDetail,
                                                             @RequestParam(defaultValue = "0") int  page,
                                                             @RequestParam(defaultValue = "10") int size,
                                                             @RequestParam(defaultValue = "asc") String sortBy
    ){
        Page<ReportDownloadAuditDTO> reportDownloadAuditDTOList=reportAuditService.getReportAuditDataForTenant(TenantContext.getTenantId(),userDetail,page,size,sortBy);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        new ApiResponse<>
                                (
                                        true,
                                        "Report Audiit Loaded",
                                        reportDownloadAuditDTOList

                                )
                );
    }

    }

