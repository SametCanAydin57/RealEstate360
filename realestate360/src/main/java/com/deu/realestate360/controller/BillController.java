package com.deu.realestate360.controller;

import com.deu.realestate360.service.SqlExecutor;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

import static com.deu.realestate360.util.DatabaseErrorFormatter.formatDbError;

@Controller
public class BillController {

    private final SqlExecutor sql;

    public BillController(SqlExecutor sql) {
        this.sql = sql;
    }

    @PostMapping("/bills/add")
    public String addBill(@RequestParam(required = false) Integer propertyId,
                          @RequestParam String billType,
                          @RequestParam(required = false) String dueDate,
                          @RequestParam BigDecimal amount,
                          @RequestParam(defaultValue = "Unpaid") String paymentState,
                          RedirectAttributes ra) {
        if (propertyId == null) {
            ra.addFlashAttribute("error", "Please select the property associated with this bill.");
            return "redirect:/?tab=bills";
        }
        try {
            LocalDate dVal = (dueDate == null || dueDate.isBlank())
                    ? LocalDate.now().plusDays(15)
                    : LocalDate.parse(dueDate);
            sql.updateOne(
                    "INSERT INTO utility_bill (property_id, bill_type, amount, due_date, payment_status) " +
                            "VALUES (?, ?, ?, ?, ?)",
                    propertyId, billType.trim(), amount, Date.valueOf(dVal), paymentState.trim()
            );
            ra.addFlashAttribute("success", "New utility bill added.");
        } catch (DateTimeParseException e) {
            ra.addFlashAttribute("error", "Invalid due date format.");
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Bill Creation Error", e));
        }
        return "redirect:/?tab=bills";
    }

    @PostMapping("/bills/toggle")
    @Transactional
    public String toggleBill(@RequestParam int billId, RedirectAttributes ra) {
        try {
            List<Map<String, Object>> rows = sql.query(
                    "SELECT payment_status FROM utility_bill WHERE bill_id = ? FOR UPDATE", billId);
            if (rows.isEmpty()) {
                throw new EmptyResultDataAccessException(1);
            }
            if ("Paid".equals(rows.get(0).get("payment_status"))) {
                sql.updateOne("UPDATE utility_bill SET payment_status = 'Unpaid' WHERE bill_id = ?", billId);
            } else {
                sql.update("CALL public.sp_mark_bill_paid(?)", billId);
            }
            ra.addFlashAttribute("success", "Bill #" + billId + " payment status updated.");
        } catch (DataAccessException e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            ra.addFlashAttribute("error", formatDbError("Bill Update Error", e));
        }
        return "redirect:/?tab=bills";
    }

    @PostMapping("/bills/delete")
    public String deleteBill(@RequestParam int billId, RedirectAttributes ra) {
        try {
            sql.updateOne("DELETE FROM utility_bill WHERE bill_id = ?", billId);
            ra.addFlashAttribute("success", "Bill #" + billId + " deleted.");
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Bill Deletion Error", e));
        }
        return "redirect:/?tab=bills";
    }
}
