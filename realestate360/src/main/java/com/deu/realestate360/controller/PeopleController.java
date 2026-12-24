package com.deu.realestate360.controller;

import com.deu.realestate360.service.SqlExecutor;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import static com.deu.realestate360.util.InputUtils.emptyToNull;
import static com.deu.realestate360.util.InputUtils.requiredText;
import static com.deu.realestate360.util.DatabaseErrorFormatter.formatDbError;
import static com.deu.realestate360.util.DatabaseErrorFormatter.formatDeleteRestrict;

@Controller
public class PeopleController {

    private final SqlExecutor sql;

    public PeopleController(SqlExecutor sql) {
        this.sql = sql;
    }

    @PostMapping("/owners/add")
    public String addOwner(@RequestParam String firstName,
                           @RequestParam String lastName,
                           @RequestParam String nationalId,
                           @RequestParam String phoneNumber,
                           @RequestParam(required = false) String email,
                           @RequestParam(required = false) String address,
                           RedirectAttributes ra) {
        try {
            sql.updateOne(
                    "INSERT INTO property_owner (first_name, last_name, national_id, phone_number, email, address) VALUES (?, ?, ?, ?, ?, ?)",
                    requiredText(firstName), requiredText(lastName), requiredText(nationalId), requiredText(phoneNumber), emptyToNull(email), emptyToNull(address)
            );
            ra.addFlashAttribute("success", "Property owner added: " + requiredText(firstName) + " " + requiredText(lastName));
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Property Owner Creation Error", e));
        }
        return "redirect:/?tab=people&sub=owners";
    }

    @PostMapping("/owners/update")
    public String updateOwner(@RequestParam int ownerId,
                              @RequestParam String phoneNumber,
                              @RequestParam(required = false) String email,
                              @RequestParam(required = false) String address,
                              RedirectAttributes ra) {
        try {
            sql.updateOne(
                    "UPDATE property_owner SET phone_number = ?, email = ?, address = ? WHERE owner_id = ?",
                    requiredText(phoneNumber), emptyToNull(email), emptyToNull(address), ownerId
            );
            ra.addFlashAttribute("success", "Property owner #" + ownerId + " updated.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Property Owner Update Error", e));
        }
        return "redirect:/?tab=people&sub=owners";
    }

    @PostMapping("/owners/delete")
    public String deleteOwner(@RequestParam int ownerId, RedirectAttributes ra) {
        try {
            sql.updateOne("DELETE FROM property_owner WHERE owner_id = ?", ownerId);
            ra.addFlashAttribute("success", "Property owner #" + ownerId + " deleted.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDeleteRestrict("property owner", e));
        }
        return "redirect:/?tab=people&sub=owners";
    }

    @PostMapping("/tenants/add")
    public String addTenant(@RequestParam String firstName,
                            @RequestParam String lastName,
                            @RequestParam String nationalId,
                            @RequestParam String phoneNumber,
                            @RequestParam(required = false) String email,
                            @RequestParam(required = false) String preferredDistrict,
                            @RequestParam(required = false) BigDecimal maxBudget,
                            RedirectAttributes ra) {
        try {
            sql.updateOne(
                    "INSERT INTO tenant (first_name, last_name, national_id, phone_number, email, preferred_district, max_budget) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    requiredText(firstName), requiredText(lastName), requiredText(nationalId), requiredText(phoneNumber),
                    emptyToNull(email), emptyToNull(preferredDistrict), maxBudget
            );
            ra.addFlashAttribute("success", "Tenant added: " + requiredText(firstName) + " " + requiredText(lastName));
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Tenant Creation Error", e));
        }
        return "redirect:/?tab=people&sub=tenants";
    }

    @PostMapping("/tenants/update")
    public String updateTenant(@RequestParam int tenantId,
                               @RequestParam String phoneNumber,
                               @RequestParam(required = false) String preferredDistrict,
                               @RequestParam(required = false) BigDecimal maxBudget,
                               RedirectAttributes ra) {
        try {
            sql.updateOne(
                    "UPDATE tenant SET phone_number = ?, preferred_district = ?, max_budget = ? WHERE tenant_id = ?",
                    requiredText(phoneNumber), emptyToNull(preferredDistrict), maxBudget, tenantId
            );
            ra.addFlashAttribute("success", "Tenant #" + tenantId + " updated.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Tenant Update Error", e));
        }
        return "redirect:/?tab=people&sub=tenants";
    }

    @PostMapping("/tenants/delete")
    public String deleteTenant(@RequestParam int tenantId, RedirectAttributes ra) {
        try {
            sql.updateOne("DELETE FROM tenant WHERE tenant_id = ?", tenantId);
            ra.addFlashAttribute("success", "Tenant #" + tenantId + " deleted.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDeleteRestrict("tenant", e));
        }
        return "redirect:/?tab=people&sub=tenants";
    }

    @PostMapping("/agents/add")
    public String addAgent(@RequestParam int branchId,
                           @RequestParam String firstName,
                           @RequestParam String lastName,
                           @RequestParam String email,
                           @RequestParam String phoneNumber,
                           @RequestParam String role,
                           @RequestParam(required = false) String hireDate,
                           RedirectAttributes ra) {
        try {
            LocalDate date = (hireDate == null || hireDate.isBlank()) ? LocalDate.now() : LocalDate.parse(hireDate);
            sql.updateOne(
                    "INSERT INTO agent (branch_id, first_name, last_name, email, phone_number, role, hire_date) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    branchId, requiredText(firstName), requiredText(lastName), requiredText(email), requiredText(phoneNumber), requiredText(role), Date.valueOf(date)
            );
            ra.addFlashAttribute("success", "Agent added: " + requiredText(firstName) + " " + requiredText(lastName));
        } catch (DateTimeParseException e) {
            ra.addFlashAttribute("error", "Invalid hire date format.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Agent Creation Error", e));
        }
        return "redirect:/?tab=people&sub=agents";
    }

    @PostMapping("/agents/update")
    public String updateAgent(@RequestParam int agentId,
                              @RequestParam int branchId,
                              @RequestParam String role,
                              @RequestParam String phoneNumber,
                              RedirectAttributes ra) {
        try {
            sql.updateOne(
                    "UPDATE agent SET branch_id = ?, role = ?, phone_number = ? WHERE agent_id = ?",
                    branchId, requiredText(role), requiredText(phoneNumber), agentId
            );
            ra.addFlashAttribute("success", "Agent #" + agentId + " updated.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Agent Update Error", e));
        }
        return "redirect:/?tab=people&sub=agents";
    }

    @PostMapping("/agents/delete")
    public String deleteAgent(@RequestParam int agentId, RedirectAttributes ra) {
        try {
            sql.updateOne("DELETE FROM agent WHERE agent_id = ?", agentId);
            ra.addFlashAttribute("success", "Agent #" + agentId + " deleted.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDeleteRestrict("agent", e));
        }
        return "redirect:/?tab=people&sub=agents";
    }
}
