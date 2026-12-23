
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.service.DashboardSummaryService;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class DashboardSummaryController {

    private final DashboardSummaryService dashboardSummaryService;

    public DashboardSummaryController(
            DashboardSummaryService dashboardSummaryService) {
        this.dashboardSummaryService = dashboardSummaryService;
    }

    @GetMapping("/admin/dashboard")
    public Map<String, Object> getAdminDashboard(
            Authentication authentication) {

        return dashboardSummaryService.getAdminDashboard(
                authentication.getName());
    }

    @GetMapping("/owner/dashboard")
    public Map<String, Object> getOwnerDashboard(
            Authentication authentication) {

        return dashboardSummaryService.getOwnerDashboard(
                authentication.getName());
    }

    @GetMapping("/customer/dashboard")
    public Map<String, Object> getCustomerDashboard(
            Authentication authentication) {

        return dashboardSummaryService.getCustomerDashboard(
                authentication.getName());
    }
}
