package com.deu.realestate360.controller;

import com.deu.realestate360.service.SqlExecutor;
import com.deu.realestate360.service.RentalService;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

import static com.deu.realestate360.util.InputUtils.emptyToNull;
import static com.deu.realestate360.util.DatabaseErrorFormatter.formatDbError;

@Controller
public class AppointmentController {

    private final SqlExecutor sql;
    private final RentalService rentals;

    public AppointmentController(SqlExecutor sql, RentalService rentals) {
        this.sql = sql;
        this.rentals = rentals;
    }

    @PostMapping("/appointments/add")
    @Transactional
    public String addAppointment(@RequestParam int propertyId,
                                 @RequestParam int tenantId,
                                 @RequestParam int agentId,
                                 @RequestParam String appointmentDate,
                                 @RequestParam String appointmentTime,
                                 @RequestParam(required = false, defaultValue = "") String notes,
                                 RedirectAttributes ra) {
        try {
            LocalDate parsedDate = LocalDate.parse(appointmentDate);
            LocalTime parsedTime = LocalTime.parse(appointmentTime);

            if (parsedTime.getMinute() != 0 || parsedTime.getSecond() != 0) {
                ra.addFlashAttribute("error", "Appointments can only be scheduled on the hour (e.g. 13:00, 14:00, 15:00).");
                return "redirect:/?tab=appointments";
            }
            if (parsedTime.getHour() < 9 || parsedTime.getHour() > 18) {
                ra.addFlashAttribute("error", "Appointments can only be scheduled during business hours (09:00–18:00).");
                return "redirect:/?tab=appointments";
            }

            Map<String, Object> property = rentals.lockProperty(propertyId);
            if (!"Available".equals(property.get("status"))) {
                ra.addFlashAttribute("error", "Viewing appointments can only be scheduled for available properties.");
                return "redirect:/?tab=appointments";
            }

            LocalDateTime targetDt = LocalDateTime.of(parsedDate, parsedTime.withMinute(0).withSecond(0).withNano(0));
            Timestamp slotTs = Timestamp.valueOf(targetDt);
            String slotLabel = String.format("%02d:00", parsedTime.getHour());

            List<Map<String, Object>> agentConflicts = sql.query(
                    "SELECT COUNT(*) AS cnt FROM viewing_appointment " +
                            "WHERE agent_id = ? AND COALESCE(status, 'Scheduled') <> 'Cancelled' " +
                            "AND DATE_TRUNC('hour', appointment_date_time) = DATE_TRUNC('hour', CAST(? AS timestamp))",
                    agentId, slotTs
            );
            if (((Number) agentConflicts.get(0).get("cnt")).intValue() > 0) {
                ra.addFlashAttribute("error", "Scheduling conflict: The selected agent already has an appointment on " + appointmentDate + " at " + slotLabel + ".");
                return "redirect:/?tab=appointments";
            }

            List<Map<String, Object>> propConflicts = sql.query(
                    "SELECT COUNT(*) AS cnt FROM viewing_appointment " +
                            "WHERE property_id = ? AND COALESCE(status, 'Scheduled') <> 'Cancelled' " +
                            "AND DATE_TRUNC('hour', appointment_date_time) = DATE_TRUNC('hour', CAST(? AS timestamp))",
                    propertyId, slotTs
            );
            if (((Number) propConflicts.get(0).get("cnt")).intValue() > 0) {
                ra.addFlashAttribute("error", "Scheduling conflict: This property already has a viewing scheduled on " + appointmentDate + " at " + slotLabel + ".");
                return "redirect:/?tab=appointments";
            }

            List<Map<String, Object>> tenantConflicts = sql.query(
                    "SELECT COUNT(*) AS cnt FROM viewing_appointment " +
                            "WHERE tenant_id = ? AND COALESCE(status, 'Scheduled') <> 'Cancelled' " +
                            "AND DATE_TRUNC('hour', appointment_date_time) = DATE_TRUNC('hour', CAST(? AS timestamp))",
                    tenantId, slotTs
            );
            if (((Number) tenantConflicts.get(0).get("cnt")).intValue() > 0) {
                ra.addFlashAttribute("error", "Scheduling conflict: The selected prospective tenant already has an appointment at this time.");
                return "redirect:/?tab=appointments";
            }

            sql.updateOne(
                    "INSERT INTO viewing_appointment (property_id, tenant_id, agent_id, appointment_date_time, status, feedback_notes) " +
                            "VALUES (?, ?, ?, ?, 'Scheduled', ?)",
                    propertyId, tenantId, agentId, slotTs, emptyToNull(notes)
            );

            ra.addFlashAttribute("success", "New viewing appointment (" + appointmentDate + " " + slotLabel + ") created.");
        } catch (DateTimeParseException e) {
            ra.addFlashAttribute("error", "Invalid date or time format.");
        } catch (IllegalArgumentException e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            ra.addFlashAttribute("error", e.getMessage());
        } catch (DataAccessException e) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            ra.addFlashAttribute("error", formatDbError("Appointment Creation Error", e));
        }
        return "redirect:/?tab=appointments";
    }

    @PostMapping("/appointments/update")
    public String updateAppointment(@RequestParam int appointmentId,
                                    @RequestParam String status,
                                    @RequestParam(required = false) String notes,
                                    RedirectAttributes ra) {
        try {
            sql.updateOne(
                    "UPDATE viewing_appointment SET status = ?, feedback_notes = ? WHERE appointment_id = ?",
                    status.trim(), emptyToNull(notes), appointmentId
            );
            ra.addFlashAttribute("success", "Appointment #" + appointmentId + " updated.");
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Appointment Update Error", e));
        }
        return "redirect:/?tab=appointments";
    }

    @PostMapping("/appointments/delete")
    public String deleteAppointment(@RequestParam int appointmentId, RedirectAttributes ra) {
        try {
            sql.updateOne("DELETE FROM viewing_appointment WHERE appointment_id = ?", appointmentId);
            ra.addFlashAttribute("success", "Appointment #" + appointmentId + " deleted.");
        } catch (DataAccessException e) {
            ra.addFlashAttribute("error", formatDbError("Appointment Deletion Error", e));
        }
        return "redirect:/?tab=appointments";
    }
}
