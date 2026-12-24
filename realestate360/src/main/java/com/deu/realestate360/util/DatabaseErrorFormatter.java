package com.deu.realestate360.util;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;

import java.util.Locale;

public final class DatabaseErrorFormatter {

    private DatabaseErrorFormatter() {}

    private static String rootMessage(DataAccessException e) {
        Throwable cause = e.getMostSpecificCause();
        String msg = (cause != null) ? cause.getMessage() : e.getMessage();
        return (msg != null) ? msg : "Unknown database error.";
    }

    public static String formatDbError(String prefix, DataAccessException e) {
        if (e instanceof EmptyResultDataAccessException) {
            return prefix + ": The record was not found or has already been deleted.";
        }
        String msg = rootMessage(e);
        String lower = msg.toLowerCase(Locale.ROOT);

        if (lower.contains("duplicate key")) {
            if (lower.contains("email")) {
                return prefix + ": This email address is already registered.";
            }
            if (lower.contains("phone")) {
                return prefix + ": This phone number is already registered.";
            }
            if (lower.contains("national_id")) {
                return prefix + ": This Turkish national ID number is already registered.";
            }
            if (lower.contains("uq_property_building_door")) {
                return prefix + ": A property with this unit number already exists in this building.";
            }
            if (lower.contains("uq_building_name_district")) {
                return prefix + ": A building with this name already exists in this district.";
            }
            if (lower.contains("uq_branch_name_lower")) {
                return prefix + ": A branch with this name already exists.";
            }
            if (lower.contains("uq_rental_contract_one_active")) {
                return prefix + ": This property already has an active contract.";
            }
            if (lower.contains("uq_va_")) {
                return prefix + ": The selected time slot is already booked.";
            }
            return prefix + ": This information is already registered.";
        }

        if (lower.contains("violates check constraint")) {
            if (lower.contains("national_id_digits")) return prefix + ": Turkish national ID must consist of 11 digits.";
            if (lower.contains("chk_contract_dates")) return prefix + ": The end date must be after the start date.";
            if (lower.contains("chk_appointment_slot")) return prefix + ": Appointments must be on the hour between 09:00 and 18:00.";
            if (lower.contains("chk_rental_property_state")) return prefix + ": The property status must be consistent with its active contract.";
            if (lower.contains("monthly_rent") || lower.contains("max_budget") || lower.contains("utility_bill_amount"))
                return prefix + ": Rent, budget and bill amounts must be greater than zero.";
            return prefix + ": The entered value violates a database constraint.";
        }

        if (lower.contains("violates not-null constraint")) {
            return prefix + ": A required field cannot be left blank.";
        }

        if (lower.contains("violates foreign key constraint")) {
            return prefix + ": The related record was not found or is referenced by another record.";
        }

        if (lower.contains("value too long")) return prefix + ": The entered text exceeds the permitted length.";
        return prefix + ": The operation could not be completed. Check the data and try again.";
    }

    public static String formatDeleteRestrict(String entityLabel, DataAccessException e) {
        String msg = rootMessage(e);
        String lower = msg.toLowerCase(Locale.ROOT);
        if (lower.contains("foreign key") && lower.contains("rental_contract")) {
            return "Deletion blocked (ON DELETE RESTRICT): This " + entityLabel + " is referenced by a rental contract.";
        }
        if (lower.contains("foreign key") && lower.contains("property")) {
            return "Deletion blocked (ON DELETE RESTRICT): This " + entityLabel + " is referenced by a property.";
        }
        if (lower.contains("foreign key") && (lower.contains("agent") || lower.contains("building"))) {
            return "Deletion blocked (ON DELETE RESTRICT): This " + entityLabel + " is referenced by an agent or building.";
        }
        return formatDbError("Deletion Error", e);
    }
}
