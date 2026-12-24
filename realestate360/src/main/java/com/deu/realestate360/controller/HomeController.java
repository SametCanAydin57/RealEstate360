package com.deu.realestate360.controller;

import com.deu.realestate360.service.DashboardViewService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.util.Set;

@Controller
public class HomeController {

    private final DashboardViewService dashboard;

    public HomeController(DashboardViewService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/")
    public String index(@RequestParam(defaultValue = "properties") String tab,
                        @RequestParam(required = false) String sub,
                        @RequestParam(required = false) String district,
                        @RequestParam(required = false) String roomCount,
                        @RequestParam(required = false) String status,
                        @RequestParam(required = false) BigDecimal minRent,
                        @RequestParam(required = false) BigDecimal maxRent,
                        @RequestParam(required = false) BigDecimal maxDeposit,
                        Model model) {

        if (tab == null || !Set.of("properties", "structure", "people", "contracts", "appointments", "bills", "analytics").contains(tab)) {
            tab = "properties";
        }
        dashboard.populateDashboard(model, tab);

        switch (tab) {
            case "properties" -> dashboard.populateProperties(model, district, roomCount, status, minRent, maxRent, maxDeposit);
            case "structure" -> dashboard.populateStructure(model, sub);
            case "people" -> dashboard.populatePeople(model, sub);
            case "contracts" -> dashboard.populateContracts(model);
            case "appointments" -> dashboard.populateAppointments(model);
            case "bills" -> dashboard.populateBills(model);
            case "analytics" -> dashboard.populateAnalytics(model);
        }

        dashboard.populateQueryLog(model);
        return "index";
    }
}
