package com.e_commerce.eCommerce.service;

import com.e_commerce.eCommerce.ServiceImplementataion.ReportAudit;
import com.e_commerce.eCommerce.dto.response.ReportDownloadAuditDTO;
import com.e_commerce.eCommerce.entity.ReportDownloadAudit;
import com.e_commerce.eCommerce.enums.ReportType;
import com.e_commerce.eCommerce.exception.InvalidStateException;
import com.e_commerce.eCommerce.exception.TenantNoFoundException;
import com.e_commerce.eCommerce.repository.ReportDownloadAuditRepository;
import lombok.AllArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@AllArgsConstructor
public class ReportAuditServiceImpl implements ReportAudit {
    private final ReportDownloadAuditRepository repository;
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveReportAudit(String tenantId, Long userId, ReportType reportType, String fileType){
        resolveTenantId(tenantId);
        ReportDownloadAudit audit = new ReportDownloadAudit();

        audit.setTenantId(tenantId);
        audit.setActionBy(userId);
        audit.setReportType(reportType);
        audit.setFileFormat(fileType);


        repository.save(audit);
    }

    private String resolveTenantId(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new TenantNoFoundException("Tenant ID not found for authenticated vendor");
        }
        return tenantId;
    }

    public Page<ReportDownloadAuditDTO> getReportAuditDataForTenant(String tenantId, CustomUserDetail userDetail,int page,int size,String sort) {
        resolveTenantId(tenantId);
        if(userDetail==null){
            throw new UsernameNotFoundException("User Does Not Exist");
        }
        if (page < 0 || size <= 0) {
            throw new InvalidStateException("Invalid page or size");
        }
        Sort sort1=null;
        if(sort.equalsIgnoreCase("asc")){
            sort1=Sort.by(Sort.Direction.ASC,"createdAt");

        }else{
            sort1=Sort.by(Sort.Direction.DESC,"createdAt");


        }
        Pageable pageable= PageRequest.of(page,size,sort1);
        Page<ReportDownloadAuditDTO> reportDownloadAuditDTOList=repository.findAllByTenaant(tenantId,pageable);
        return reportDownloadAuditDTOList;
    }
}
