package com.deu.realestate360.controller;

import com.deu.realestate360.service.SqlExecutor;
import com.deu.realestate360.service.RentalService;
import com.deu.realestate360.service.DashboardViewService;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static com.deu.realestate360.util.InputUtils.requiredText;
import static com.deu.realestate360.util.DatabaseErrorFormatter.formatDbError;
import static com.deu.realestate360.util.DatabaseErrorFormatter.formatDeleteRestrict;

@Controller
public class PropertyController {

    private final SqlExecutor sql;
    private final RentalService rentals;
    private final DashboardViewService dashboard;

    public PropertyController(SqlExecutor sql, RentalService rentals, DashboardViewService dashboard) {
        this.sql = sql;
        this.rentals = rentals;
        this.dashboard = dashboard;
    }

    /** Loads the history of the selected property. */
    @GetMapping("/properties/history")
    public String propertyHistory(@RequestParam int propertyId, Model model) {
        dashboard.populateDashboard(model, "propertyHistory");
        model.addAttribute("historyProperty", null);
        model.addAttribute("historyContracts", List.of());
        model.addAttribute("historyAppointments", List.of());
        model.addAttribute("historyBills", List.of());
        model.addAttribute("historyCurrentContract", null);
        model.addAttribute("historyBillStats", Map.of(
                "total_bills", 0, "paid_sum", BigDecimal.ZERO,
                "unpaid_sum", BigDecimal.ZERO, "overdue_sum", BigDecimal.ZERO));

        boolean found = false;
        try {
            if (propertyId > 0) {
                List<Map<String, Object>> properties = sql.query(
                        "SELECT p.property_id, b.building_name, b.district, b.city, b.address, " +
                                "p.door_number, p.floor_number, p.room_count, p.square_meters, " +
                                "p.monthly_rent, p.deposit_amount, p.status, " +
                                "o.first_name || ' ' || o.last_name AS owner_name " +
                                "FROM property p JOIN building b ON p.building_id = b.building_id " +
                                "JOIN property_owner o ON p.owner_id = o.owner_id " +
                                "WHERE p.property_id = ?", propertyId);

                if (!properties.isEmpty()) {
                    List<Map<String, Object>> contracts = sql.query(
                            "SELECT rc.contract_id, t.first_name || ' ' || t.last_name AS tenant_name, " +
                                    "a.first_name || ' ' || a.last_name AS agent_name, " +
                                    "rc.start_date, rc.end_date, rc.monthly_rent_amount, rc.deposit_paid, " +
                                    "rc.contract_status AS status, " +
                                    "(rc.contract_status = 'Active' AND rc.end_date < CURRENT_DATE) AS past_end " +
                                    "FROM rental_contract rc JOIN tenant t ON t.tenant_id = rc.tenant_id " +
                                    "JOIN agent a ON a.agent_id = rc.agent_id " +
                                    "WHERE rc.property_id = ? " +
                                    "ORDER BY (rc.contract_status = 'Active') DESC, rc.start_date DESC, rc.contract_id DESC",
                            propertyId);

                    List<Map<String, Object>> appointments = sql.query(
                            "SELECT va.appointment_id, TO_CHAR(va.appointment_date_time, 'YYYY-MM-DD HH24:MI') AS formatted_dt, " +
                                    "t.first_name || ' ' || t.last_name AS tenant_name, " +
                                    "a.first_name || ' ' || a.last_name AS agent_name, " +
                                    "va.status, va.feedback_notes AS notes " +
                                    "FROM viewing_appointment va JOIN tenant t ON t.tenant_id = va.tenant_id " +
                                    "JOIN agent a ON a.agent_id = va.agent_id " +
                                    "WHERE va.property_id = ? ORDER BY va.appointment_date_time DESC, va.appointment_id DESC",
                            propertyId);

                    List<Map<String, Object>> bills = sql.query(
                            "SELECT bill_id, bill_type, amount, due_date, payment_status, " +
                                    "(payment_status = 'Unpaid' AND due_date < CURRENT_DATE) AS overdue " +
                                    "FROM utility_bill WHERE property_id = ? ORDER BY due_date DESC, bill_id DESC",
                            propertyId);

                    Map<String, Object> billStats = sql.query(
                            "SELECT COUNT(*) AS total_bills, " +
                                    "COALESCE(SUM(amount) FILTER (WHERE payment_status = 'Paid'), 0) AS paid_sum, " +
                                    "COALESCE(SUM(amount) FILTER (WHERE payment_status = 'Unpaid'), 0) AS unpaid_sum, " +
                                    "COALESCE(SUM(amount) FILTER (WHERE payment_status = 'Unpaid' AND due_date < CURRENT_DATE), 0) AS overdue_sum " +
                                    "FROM utility_bill WHERE property_id = ?", propertyId).get(0);

                    found = true;
                    model.addAttribute("historyProperty", properties.get(0));
                    model.addAttribute("historyContracts", contracts);
                    model.addAttribute("historyAppointments", appointments);
                    model.addAttribute("historyBills", bills);
                    model.addAttribute("historyBillStats", billStats);
                    model.addAttribute("historyCurrentContract", contracts.stream()
                            .filter(contract -> "Active".equals(contract.get("status")))
                            .findFirst().orElse(null));
                }
            }
            if (!found) {
                model.addAttribute("historyError", "Property not found. It may have been deleted.");
            }
        } catch (DataAccessException e) {
            model.addAttribute("historyError", "The property history could not be loaded. Please try again.");
        }

        dashboard.populateQueryLog(model);
        return "index";
    }

    @PostMapping("/properties/add")
    public String addProperty(@RequestParam int buildingId,
                              @RequestParam int ownerId,
                              @RequestParam String doorNumber,
                              @RequestParam int floorNumber,
                              @RequestParam String roomCount,
                              @RequestParam int squareMeters,
                              @RequestParam BigDecimal monthlyRent,
                              @RequestParam BigDecimal depositAmount,
                              RedirectAttributes ra) {
        try {
            sql.updateOne(
                    "INSERT INTO property (building_id, owner_id, door_number, floor_number, room_count, square_meters, monthly_rent, deposit_amount, status) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'Available')",
                    buildingId, ownerId, requiredText(doorNumber), floorNumber, requiredText(roomCount), squareMeters, monthlyRent, depositAmount
            );
            ra.addFlashAttribute("success", "The new property was successfully added to the portfolio.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Property Creation Error", e));
        }
        return "redirect:/?tab=properties";
    }

    @PostMapping("/properties/update")
    @Transactional
    public String updateProperty(@RequestParam int propertyId,
                                 @RequestParam BigDecimal monthlyRent,
                                 @RequestParam BigDecimal depositAmount,
                                 @RequestParam String status,
                                 RedirectAttributes ra) {
        try {
            rentals.updateProperty(propertyId, monthlyRent, depositAmount, status);
            ra.addFlashAttribute("success", "Property #" + propertyId + " details updated.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            ra.addFlashAttribute("error", formatDbError("Update Error", e));
        }
        return "redirect:/?tab=properties";
    }

    @PostMapping("/properties/delete")
    public String deleteProperty(@RequestParam int propertyId, RedirectAttributes ra) {
        try {
            sql.updateOne("DELETE FROM property WHERE property_id = ?", propertyId);
            ra.addFlashAttribute("success", "Property #" + propertyId + " deleted.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDeleteRestrict("property", e));
        }
        return "redirect:/?tab=properties";
    }
}
