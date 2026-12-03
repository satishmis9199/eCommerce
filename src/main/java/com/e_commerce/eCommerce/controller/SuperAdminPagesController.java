package com.e_commerce.eCommerce.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public class SuperAdminPagesController {
    @GetMapping("/s1/super/admin/v1/dashboard")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public String getDahBoard() {
        return "SuperAdminDashBoard";
    }
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @GetMapping("/s1/admin/u1/v1/auditLog")
    public String getAuditPage(){
        return  "auditLogs";
    }
    @GetMapping("/s1/admin/u1/v1/email-config")
    public String getEmailConfig(){
        return  "EmailSuperAdminConfig";
    }
}
