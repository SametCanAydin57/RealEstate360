package com.deu.realestate360.controller;

import com.deu.realestate360.service.RentalService;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.format.DateTimeParseException;

import static com.deu.realestate360.util.DatabaseErrorFormatter.formatDbError;

@Controller
public class RentalContractController {

    private final RentalService rentals;

    public RentalContractController(RentalService rentals) {
        this.rentals = rentals;
    }

    @PostMapping("/contracts/add")
    @Transactional
    public String addContract(@RequestParam int propertyId,
                              @RequestParam int tenantId,
                              @RequestParam int agentId,
                              @RequestParam String startDate,
                              @RequestParam String endDate,
                              @RequestParam BigDecimal monthlyRent,
                              @RequestParam BigDecimal depositAmount,
                              RedirectAttributes ra) {
        try {
            rentals.createContract(propertyId, tenantId, agentId, startDate, endDate, monthlyRent, depositAmount);
            ra.addFlashAttribute("success", "Rental contract created; the property is now marked as rented.");
        } catch (DateTimeParseException e) {
            ra.addFlashAttribute("error", "Invalid contract date.");
        } catch (IllegalArgumentException e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            ra.addFlashAttribute("error", formatDbError("Contract Creation Error", e));
        }
        return "redirect:/?tab=contracts";
    }

    @PostMapping("/contracts/update")
    @Transactional
    public String updateContract(@RequestParam int contractId,
                                 @RequestParam String status,
                                 RedirectAttributes ra) {
        try {
            rentals.updateContract(contractId, status);
            ra.addFlashAttribute("success", "Contract #" + contractId + " updated.");
        } catch (IllegalArgumentException e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            ra.addFlashAttribute("error", formatDbError("Contract Update Error", e));
        }
        return "redirect:/?tab=contracts";
    }

    @PostMapping("/contracts/delete")
    @Transactional
    public String deleteContract(@RequestParam int contractId, RedirectAttributes ra) {
        try {
            rentals.deleteContract(contractId);
            ra.addFlashAttribute("success", "Contract #" + contractId + " deleted.");
        } catch (IllegalArgumentException e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            ra.addFlashAttribute("error", formatDbError("Contract Deletion Error", e));
        }
        return "redirect:/?tab=contracts";
    }
}
