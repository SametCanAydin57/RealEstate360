package com.deu.realestate360.service;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Supplies the data for the shared dashboard and its tabs. */
@Service
public class DashboardViewService {

    private final SqlExecutor sql;

    public DashboardViewService(SqlExecutor sql) {
        this.sql = sql;
    }

    public void populateDashboard(Model model, String tab) {
        model.addAttribute("activeTab", tab);
        model.addAttribute("availableProperties", List.of());
        model.addAttribute("allProperties", List.of());
        model.addAttribute("tenantsList", List.of());
        model.addAttribute("agentsList", List.of());

        // Portfolio totals are shared by all screens.
        List<Map<String, Object>> statsList = sql.query(
                "SELECT COUNT(*) AS total_count, " +
                        "COUNT(*) FILTER (WHERE status = 'Available') AS available_count, " +
                        "COUNT(*) FILTER (WHERE status = 'Rented') AS rented_count, " +
                        "COUNT(*) FILTER (WHERE status = 'Maintenance') AS maintenance_count, " +
                        "COALESCE(ROUND(AVG(monthly_rent), 0), 0) AS avg_rent " +
                        "FROM property"
        );
        model.addAttribute("stats", statsList.get(0));
    }

    public void populateQueryLog(Model model) {
        // Do not log the query that reads the log itself.
        try {
            model.addAttribute("logs", sql.queryWithoutLog("SELECT * FROM query_log ORDER BY log_id DESC LIMIT 12"));
        } catch (Exception e) {
            model.addAttribute("logs", List.of());
        }
    }

    public void populateProperties(Model model, String district, String roomCount, String status,
                                   BigDecimal minRent, BigDecimal maxRent, BigDecimal maxDeposit) {
        StringBuilder query = new StringBuilder(
                "SELECT p.property_id, b.building_name, b.district, p.door_number, p.floor_number, " +
                        "p.room_count, p.square_meters, p.monthly_rent, p.deposit_amount, p.status, " +
                        "o.first_name || ' ' || o.last_name AS owner_name " +
                        "FROM property p " +
                        "JOIN building b ON p.building_id = b.building_id " +
                        "JOIN property_owner o ON p.owner_id = o.owner_id " +
                        "WHERE 1=1 "
        );

        List<Object> params = new ArrayList<>();
        if (district != null && !district.isBlank()) {
            query.append("AND b.district = ? ");
            params.add(district.trim());
        }
        if (roomCount != null && !roomCount.isBlank()) {
            query.append("AND p.room_count = ? ");
            params.add(roomCount.trim());
        }
        if (status != null && !status.isBlank()) {
            query.append("AND p.status = ? ");
            params.add(status.trim());
        }
        if (minRent != null) {
            query.append("AND p.monthly_rent >= ? ");
            params.add(minRent);
        }
        if (maxRent != null) {
            query.append("AND p.monthly_rent <= ? ");
            params.add(maxRent);
        }
        if (maxDeposit != null) {
            query.append("AND p.deposit_amount <= ? ");
            params.add(maxDeposit);
        }
        query.append("ORDER BY p.property_id");

        model.addAttribute("properties", sql.query(query.toString(), params.toArray()));
        model.addAttribute("districts", sql.query("SELECT DISTINCT district FROM building ORDER BY district"));
        model.addAttribute("buildings", sql.query("SELECT building_id, building_name, district FROM building ORDER BY building_name"));
        model.addAttribute("owners", sql.query("SELECT owner_id, first_name, last_name FROM property_owner ORDER BY first_name, last_name"));

        model.addAttribute("selectedDistrict", district);
        model.addAttribute("selectedRoomCount", roomCount);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("minRent", minRent);
        model.addAttribute("maxRent", maxRent);
        model.addAttribute("maxDeposit", maxDeposit);
    }

    public void populateStructure(Model model, String sub) {
        String activeSub = (sub == null || !Set.of("buildings", "branches", "managers").contains(sub)) ? "buildings" : sub;
        model.addAttribute("activeSub", activeSub);
        model.addAttribute("branches", sql.query("SELECT * FROM branch ORDER BY branch_id"));
        model.addAttribute("managers", sql.query("SELECT * FROM building_manager ORDER BY manager_id"));
        model.addAttribute("buildingsFull", sql.query(
                "SELECT b.building_id, b.branch_id, b.manager_id, b.building_name, b.address, b.city, " +
                        "b.district, b.total_floors, b.monthly_dues_amount, br.branch_name, " +
                        "COALESCE(bm.first_name || ' ' || bm.last_name, 'Not Assigned') AS manager_name " +
                        "FROM building b " +
                        "JOIN branch br ON b.branch_id = br.branch_id " +
                        "LEFT JOIN building_manager bm ON b.manager_id = bm.manager_id " +
                        "ORDER BY b.building_id"
        ));
    }

    public void populatePeople(Model model, String sub) {
        String activeSub = (sub == null || !Set.of("owners", "tenants", "agents").contains(sub)) ? "owners" : sub;
        model.addAttribute("activeSub", activeSub);
        model.addAttribute("ownersFull", sql.query("SELECT * FROM property_owner ORDER BY owner_id"));
        model.addAttribute("tenants", sql.query("SELECT * FROM tenant ORDER BY tenant_id"));
        model.addAttribute("agents", sql.query(
                "SELECT a.agent_id, a.branch_id, a.first_name, a.last_name, a.email, " +
                        "a.phone_number, a.role, a.hire_date, br.branch_name " +
                        "FROM agent a " +
                        "JOIN branch br ON a.branch_id = br.branch_id " +
                        "ORDER BY a.agent_id"
        ));
        model.addAttribute("branches", sql.query("SELECT branch_id, branch_name FROM branch ORDER BY branch_name"));
    }

    public void populateContracts(Model model) {
        model.addAttribute("contracts", sql.query(
                "SELECT rc.contract_id, rc.property_id, b.building_name, p.door_number, b.district, " +
                        "t.first_name || ' ' || t.last_name AS tenant_name, " +
                        "a.first_name || ' ' || a.last_name AS agent_name, " +
                        "rc.start_date, rc.end_date, " +
                        "rc.monthly_rent_amount AS monthly_rent, " +
                        "rc.deposit_paid AS deposit_amount, " +
                        "rc.contract_status AS status, " +
                        "(rc.contract_status = 'Active' AND rc.end_date < CURRENT_DATE) AS past_end " +
                        "FROM rental_contract rc " +
                        "JOIN property p ON rc.property_id = p.property_id " +
                        "JOIN building b ON p.building_id = b.building_id " +
                        "JOIN tenant t ON rc.tenant_id = t.tenant_id " +
                        "JOIN agent a ON rc.agent_id = a.agent_id " +
                        "ORDER BY rc.contract_id DESC"
        ));
        model.addAttribute("availableProperties", sql.query(
                "SELECT property_id, building_name, door_number, district, room_count, monthly_rent, deposit_amount " +
                        "FROM public.v_available_properties_overview ORDER BY building_name, door_number"
        ));
        model.addAttribute("tenantsList", sql.query(
                "SELECT tenant_id, first_name, last_name, national_id FROM tenant ORDER BY first_name, last_name"
        ));
        model.addAttribute("agentsList", sql.query(
                "SELECT agent_id, first_name, last_name FROM agent ORDER BY first_name, last_name"
        ));
    }

    public void populateAppointments(Model model) {
        model.addAttribute("appointments", sql.query(
                "SELECT va.appointment_id, " +
                        "TO_CHAR(va.appointment_date_time, 'YYYY-MM-DD HH24:MI') AS formatted_dt, " +
                        "b.building_name, p.door_number, b.district, " +
                        "t.first_name || ' ' || t.last_name AS tenant_name, " +
                        "COALESCE(t.phone_number, '') AS tenant_phone, " +
                        "a.first_name || ' ' || a.last_name AS agent_name, " +
                        "COALESCE(va.status, 'Scheduled') AS status, " +
                        "COALESCE(va.feedback_notes, '') AS notes " +
                        "FROM viewing_appointment va " +
                        "JOIN property p ON va.property_id = p.property_id " +
                        "JOIN building b ON p.building_id = b.building_id " +
                        "JOIN tenant t ON va.tenant_id = t.tenant_id " +
                        "JOIN agent a ON va.agent_id = a.agent_id " +
                        "ORDER BY va.appointment_id DESC"
        ));
        model.addAttribute("allProperties", sql.query(
                "SELECT property_id, building_name, door_number, district, room_count, monthly_rent, 'Available' AS status " +
                        "FROM public.v_available_properties_overview ORDER BY building_name, door_number"
        ));
        model.addAttribute("tenantsList", sql.query(
                "SELECT tenant_id, first_name, last_name FROM tenant ORDER BY first_name, last_name"
        ));
        model.addAttribute("agentsList", sql.query(
                "SELECT agent_id, first_name, last_name FROM agent ORDER BY first_name, last_name"
        ));
    }

    public void populateBills(Model model) {
        model.addAttribute("bills", sql.query(
                "SELECT ub.bill_id, ub.bill_type, ub.amount, " +
                        "TO_CHAR(ub.due_date, 'YYYY-MM-DD') AS period_info, " +
                        "ub.payment_status AS pay_state, " +
                        "b.building_name, b.district, p.door_number " +
                        "FROM utility_bill ub " +
                        "JOIN property p ON ub.property_id = p.property_id " +
                        "JOIN building b ON p.building_id = b.building_id " +
                        "ORDER BY ub.bill_id DESC"
        ));

        List<Map<String, Object>> billStatsList = sql.query(
                "SELECT COUNT(*) AS total_bills, " +
                        "COUNT(*) FILTER (WHERE COALESCE(payment_status, '') != 'Paid') AS unpaid_count, " +
                        "COALESCE(SUM(amount) FILTER (WHERE COALESCE(payment_status, '') != 'Paid'), 0) AS unpaid_sum, " +
                        "COALESCE(SUM(amount) FILTER (WHERE payment_status = 'Paid'), 0) AS paid_sum " +
                        "FROM utility_bill"
        );
        model.addAttribute("billStats", billStatsList.get(0));
        model.addAttribute("allProperties", sql.query(
                "SELECT p.property_id, b.building_name, b.district, p.door_number " +
                        "FROM property p JOIN building b ON p.building_id = b.building_id ORDER BY b.building_name, p.door_number"
        ));
    }

    public void populateAnalytics(Model model) {
        List<String> errors = new ArrayList<>();

        // Financial and occupancy overview
        try {
            model.addAttribute("analyticsKpi", sql.query(
                    "SELECT COUNT(*) AS active_contracts, " +
                            "COALESCE(SUM(monthly_rent_amount), 0) AS monthly_revenue, " +
                            "COALESCE(SUM(deposit_paid), 0) AS total_deposits, " +
                            "(SELECT COALESCE(ROUND(COUNT(*) FILTER (WHERE status = 'Rented') * 100.0 / NULLIF(COUNT(*), 0), 1), 0) FROM property) AS occupancy_rate " +
                            "FROM public.v_active_rental_contracts"
            ).get(0));
        } catch (Exception e) {
            errors.add("KPI: " + e.getMessage());
            model.addAttribute("analyticsKpi", Map.of("active_contracts", 0, "monthly_revenue", 0, "total_deposits", 0, "occupancy_rate", 0));
        }

        // District portfolio and rent per square meter
        try {
            model.addAttribute("districtReport", sql.query(
                    "SELECT district, total_properties AS tp, available_properties AS ap, rented_properties AS rp, " +
                            "avg_rent AS ar, min_rent AS mn, max_rent AS mx, avg_rent_per_sqm AS sqm " +
                            "FROM public.v_district_portfolio_summary ORDER BY tp DESC, district"
            ));
        } catch (Exception e) {
            errors.add("District Report: " + e.getMessage());
            model.addAttribute("districtReport", List.of());
        }

        // Branch operations and rental revenue
        try {
            model.addAttribute("branchReport", sql.query(
                    "SELECT br.branch_name, br.district, " +
                            "COUNT(DISTINCT b.building_id) AS bc, " +
                            "COUNT(DISTINCT p.property_id) AS pc, " +
                            "COUNT(DISTINCT rc.contract_id) FILTER (WHERE rc.contract_status = 'Active') AS ac, " +
                            "COALESCE(SUM(rc.monthly_rent_amount) FILTER (WHERE rc.contract_status = 'Active'), 0) AS inc " +
                            "FROM branch br " +
                            "LEFT JOIN building b ON br.branch_id = b.branch_id " +
                            "LEFT JOIN property p ON b.building_id = p.building_id " +
                            "LEFT JOIN rental_contract rc ON p.property_id = rc.property_id " +
                            "GROUP BY br.branch_id, br.branch_name, br.district " +
                            "ORDER BY inc DESC"
            ));
        } catch (Exception e) {
            errors.add("Branch Report: " + e.getMessage());
            model.addAttribute("branchReport", List.of());
        }

        // Agent performance
        try {
            model.addAttribute("agentReport", sql.query(
                    "SELECT a.first_name || ' ' || a.last_name AS name, a.role, br.branch_name, " +
                            "(SELECT COUNT(*) FROM viewing_appointment v WHERE v.agent_id = a.agent_id) AS apc, " +
                            "COUNT(rc.contract_id) AS tc, " +
                            "COUNT(rc.contract_id) FILTER (WHERE rc.contract_status = 'Active') AS ac, " +
                            "COALESCE(SUM(rc.monthly_rent_amount) FILTER (WHERE rc.contract_status = 'Active'), 0) AS vol " +
                            "FROM agent a " +
                            "JOIN branch br ON a.branch_id = br.branch_id " +
                            "LEFT JOIN rental_contract rc ON rc.agent_id = a.agent_id " +
                            "GROUP BY a.agent_id, a.first_name, a.last_name, a.role, br.branch_name " +
                            "ORDER BY vol DESC"
            ));
        } catch (Exception e) {
            errors.add("Agent Report: " + e.getMessage());
            model.addAttribute("agentReport", List.of());
        }

        // Owner portfolio and income; aggregate contracts separately to avoid fan-out.
        try {
            model.addAttribute("ownerReport", sql.query(
                    "SELECT o.first_name || ' ' || o.last_name AS name, o.phone_number, " +
                            "COUNT(p.property_id) AS oc, " +
                            "COUNT(p.property_id) FILTER (WHERE p.status = 'Rented') AS rc, " +
                            "ROUND(AVG(p.monthly_rent)) AS avg_r, " +
                            "COALESCE((" +
                            "  SELECT SUM(rc2.monthly_rent_amount) FROM rental_contract rc2 " +
                            "  WHERE rc2.owner_id = o.owner_id AND rc2.contract_status = 'Active'" +
                            "), 0) AS earn " +
                            "FROM property_owner o " +
                            "JOIN property p ON p.owner_id = o.owner_id " +
                            "GROUP BY o.owner_id, o.first_name, o.last_name, o.phone_number " +
                            "HAVING COUNT(p.property_id) >= 1 " +
                            "ORDER BY earn DESC"
            ));
        } catch (Exception e) {
            errors.add("Property Owner Report: " + e.getMessage());
            model.addAttribute("ownerReport", List.of());
        }

        // Tenant budget and district preference
        try {
            model.addAttribute("tenantBudgetReport", sql.query(
                    "SELECT t.first_name || ' ' || t.last_name AS name, " +
                            "COALESCE(t.preferred_district, '—') AS pref, " +
                            "b.district AS dist, " +
                            "b.building_name || ' No:' || p.door_number AS prop, " +
                            "COALESCE(t.max_budget, 0) AS bud, " +
                            "rc.monthly_rent_amount AS rent, " +
                            "(t.max_budget - rc.monthly_rent_amount) AS diff " +
                            "FROM rental_contract rc " +
                            "JOIN tenant t ON rc.tenant_id = t.tenant_id " +
                            "JOIN property p ON rc.property_id = p.property_id " +
                            "JOIN building b ON p.building_id = b.building_id " +
                            "WHERE rc.contract_status = 'Active' " +
                            "ORDER BY name"
            ));
        } catch (Exception e) {
            errors.add("Tenant Report: " + e.getMessage());
            model.addAttribute("tenantBudgetReport", List.of());
        }

        if (!errors.isEmpty()) {
            model.addAttribute("analyticsError", String.join(" | ", errors));
        }
    }
}
