package com.deu.realestate360.controller;

import com.deu.realestate360.service.SqlExecutor;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

import static com.deu.realestate360.util.InputUtils.emptyToNull;
import static com.deu.realestate360.util.InputUtils.requiredText;
import static com.deu.realestate360.util.DatabaseErrorFormatter.formatDbError;
import static com.deu.realestate360.util.DatabaseErrorFormatter.formatDeleteRestrict;

@Controller
public class StructureController {

    private final SqlExecutor sql;

    public StructureController(SqlExecutor sql) {
        this.sql = sql;
    }

    @PostMapping("/buildings/add")
    public String addBuilding(@RequestParam int branchId,
                              @RequestParam(required = false) Integer managerId,
                              @RequestParam String buildingName,
                              @RequestParam String address,
                              @RequestParam String city,
                              @RequestParam String district,
                              @RequestParam int totalFloors,
                              @RequestParam(required = false) BigDecimal monthlyDuesAmount,
                              RedirectAttributes ra) {
        try {
            BigDecimal dues = (monthlyDuesAmount == null) ? BigDecimal.ZERO : monthlyDuesAmount;
            sql.updateOne(
                    "INSERT INTO building (branch_id, manager_id, building_name, address, city, district, total_floors, monthly_dues_amount) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    branchId, managerId, requiredText(buildingName), requiredText(address), requiredText(city), requiredText(district), totalFloors, dues
            );
            ra.addFlashAttribute("success", "New building added: " + requiredText(buildingName));
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Building Creation Error", e));
        }
        return "redirect:/?tab=structure&sub=buildings";
    }

    @PostMapping("/buildings/update")
    public String updateBuilding(@RequestParam int buildingId,
                                 @RequestParam(required = false) Integer managerId,
                                 @RequestParam BigDecimal monthlyDuesAmount,
                                 RedirectAttributes ra) {
        try {
            sql.updateOne(
                    "UPDATE building SET manager_id = ?, monthly_dues_amount = ? WHERE building_id = ?",
                    managerId, monthlyDuesAmount, buildingId
            );
            ra.addFlashAttribute("success", "Building #" + buildingId + " updated.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Building Update Error", e));
        }
        return "redirect:/?tab=structure&sub=buildings";
    }

    @PostMapping("/buildings/delete")
    public String deleteBuilding(@RequestParam int buildingId, RedirectAttributes ra) {
        try {
            sql.updateOne("DELETE FROM building WHERE building_id = ?", buildingId);
            ra.addFlashAttribute("success", "Building #" + buildingId + " and its associated properties without contracts were deleted.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDeleteRestrict("building", e));
        }
        return "redirect:/?tab=structure&sub=buildings";
    }

    @PostMapping("/branches/add")
    public String addBranch(@RequestParam String branchName,
                            @RequestParam String city,
                            @RequestParam String district,
                            @RequestParam String address,
                            @RequestParam String phoneNumber,
                            @RequestParam String email,
                            RedirectAttributes ra) {
        try {
            sql.updateOne(
                    "INSERT INTO branch (branch_name, city, district, address, phone_number, email) VALUES (?, ?, ?, ?, ?, ?)",
                    requiredText(branchName), requiredText(city), requiredText(district), requiredText(address), requiredText(phoneNumber), requiredText(email)
            );
            ra.addFlashAttribute("success", "New branch added: " + requiredText(branchName));
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Branch Creation Error", e));
        }
        return "redirect:/?tab=structure&sub=branches";
    }

    @PostMapping("/branches/update")
    public String updateBranch(@RequestParam int branchId,
                               @RequestParam String branchName,
                               @RequestParam String phoneNumber,
                               @RequestParam String email,
                               RedirectAttributes ra) {
        try {
            sql.updateOne(
                    "UPDATE branch SET branch_name = ?, phone_number = ?, email = ? WHERE branch_id = ?",
                    requiredText(branchName), requiredText(phoneNumber), requiredText(email), branchId
            );
            ra.addFlashAttribute("success", "Branch #" + branchId + " updated.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Branch Update Error", e));
        }
        return "redirect:/?tab=structure&sub=branches";
    }

    @PostMapping("/branches/delete")
    public String deleteBranch(@RequestParam int branchId, RedirectAttributes ra) {
        try {
            sql.updateOne("DELETE FROM branch WHERE branch_id = ?", branchId);
            ra.addFlashAttribute("success", "Branch #" + branchId + " deleted.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDeleteRestrict("branch", e));
        }
        return "redirect:/?tab=structure&sub=branches";
    }

    @PostMapping("/managers/add")
    public String addManager(@RequestParam String firstName,
                             @RequestParam String lastName,
                             @RequestParam String phoneNumber,
                             @RequestParam(required = false) String email,
                             @RequestParam(required = false) String notes,
                             RedirectAttributes ra) {
        try {
            sql.updateOne(
                    "INSERT INTO building_manager (first_name, last_name, phone_number, email, notes) VALUES (?, ?, ?, ?, ?)",
                    requiredText(firstName), requiredText(lastName), requiredText(phoneNumber), emptyToNull(email), emptyToNull(notes)
            );
            ra.addFlashAttribute("success", "Building manager added: " + requiredText(firstName) + " " + requiredText(lastName));
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Manager Creation Error", e));
        }
        return "redirect:/?tab=structure&sub=managers";
    }

    @PostMapping("/managers/update")
    public String updateManager(@RequestParam int managerId,
                                @RequestParam String phoneNumber,
                                @RequestParam(required = false) String email,
                                @RequestParam(required = false) String notes,
                                RedirectAttributes ra) {
        try {
            sql.updateOne(
                    "UPDATE building_manager SET phone_number = ?, email = ?, notes = ? WHERE manager_id = ?",
                    requiredText(phoneNumber), emptyToNull(email), emptyToNull(notes), managerId
            );
            ra.addFlashAttribute("success", "Building manager #" + managerId + " updated.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Manager Update Error", e));
        }
        return "redirect:/?tab=structure&sub=managers";
    }

    @PostMapping("/managers/delete")
    public String deleteManager(@RequestParam int managerId, RedirectAttributes ra) {
        try {
            sql.updateOne("DELETE FROM building_manager WHERE manager_id = ?", managerId);
            ra.addFlashAttribute("success", "Building manager #" + managerId + " deleted (ON DELETE SET NULL).");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Manager Deletion Error", e));
        }
        return "redirect:/?tab=structure&sub=managers";
    }
}
