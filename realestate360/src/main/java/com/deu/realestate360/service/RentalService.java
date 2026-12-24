package com.deu.realestate360.service;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.deu.realestate360.util.InputUtils.requiredText;

/**
 * Shared property and rental-contract state transitions.
 * The calling controller owns the transaction, so row locks, related updates
 * and rollback behavior stay within the same transaction.
 */
@Service
public class RentalService {

    private final SqlExecutor sql;

    public RentalService(SqlExecutor sql) {
        this.sql = sql;
    }

    public void updateProperty(int propertyId, BigDecimal monthlyRent, BigDecimal depositAmount, String status) {
        lockProperty(propertyId);
        String nextStatus = requiredText(status);
        boolean active = hasActiveContract(propertyId);
        if (active != "Rented".equals(nextStatus)) {
            throw new IllegalArgumentException("The rented status can only be changed through an active rental contract.");
        }
        sql.updateOne(
                "UPDATE property SET monthly_rent = ?, deposit_amount = ?, status = ? WHERE property_id = ?",
                monthlyRent, depositAmount, nextStatus, propertyId
        );
    }

    public void createContract(int propertyId, int tenantId, int agentId, String startDate, String endDate,
                               BigDecimal monthlyRent, BigDecimal depositAmount) {
        LocalDate start = LocalDate.parse(startDate);
        LocalDate end = LocalDate.parse(endDate);
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("The end date must be after the start date.");
        }
        if (end.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("A contract with a past end date cannot be created as active.");
        }
        Map<String, Object> property = lockProperty(propertyId);
        if (!"Available".equals(property.get("status")) || hasActiveContract(propertyId)) {
            throw new IllegalArgumentException("Only available properties without an active contract can be rented.");
        }
        int ownerId = ((Number) property.get("owner_id")).intValue();
        sql.updateOne(
                "INSERT INTO rental_contract (property_id, tenant_id, owner_id, agent_id, start_date, end_date, monthly_rent_amount, deposit_paid, contract_status) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'Active')",
                propertyId, tenantId, ownerId, agentId, Date.valueOf(start), Date.valueOf(end), monthlyRent, depositAmount
        );
        sql.updateOne("UPDATE property SET status = 'Rented' WHERE property_id = ?", propertyId);
    }

    public void updateContract(int contractId, String status) {
        String nextStatus = requiredText(status);
        if (!Set.of("Active", "Expired", "Terminated").contains(nextStatus)) {
            throw new IllegalArgumentException("Invalid contract status.");
        }
        Map<String, Object> property = lockContractProperty(contractId);
        Map<String, Object> contract = findContract(contractId);
        int propertyId = ((Number) contract.get("property_id")).intValue();
        boolean wasActive = "Active".equals(contract.get("contract_status"));
        boolean willBeActive = "Active".equals(nextStatus);

        if (willBeActive) {
            LocalDate end = LocalDate.parse(contract.get("end_date").toString());
            if (end.isBefore(LocalDate.now())) {
                throw new IllegalArgumentException("A contract with a past end date cannot be activated.");
            }
            if (!wasActive && (!"Available".equals(property.get("status")) || hasActiveContract(propertyId))) {
                throw new IllegalArgumentException("The property is unavailable or already has an active contract.");
            }
        }
        if (wasActive && !willBeActive) {
            // The property is already locked by this transaction. Let PostgreSQL
            // close the contract and release the property together.
            sql.update("CALL public.sp_close_rental_contract(?, CAST(? AS varchar))", contractId, nextStatus);
            return;
        }
        sql.updateOne("UPDATE rental_contract SET contract_status = ? WHERE contract_id = ?", nextStatus, contractId);
        if (willBeActive) {
            sql.updateOne("UPDATE property SET status = 'Rented' WHERE property_id = ?", propertyId);
        }
    }

    public void deleteContract(int contractId) {
        lockContractProperty(contractId);
        Map<String, Object> contract = findContract(contractId);
        sql.updateOne("DELETE FROM rental_contract WHERE contract_id = ?", contractId);
        if ("Active".equals(contract.get("contract_status"))) {
            releaseProperty(((Number) contract.get("property_id")).intValue());
        }
    }

    public Map<String, Object> lockProperty(int propertyId) {
        List<Map<String, Object>> rows = sql.query(
                "SELECT property_id, owner_id, status FROM property WHERE property_id = ? FOR NO KEY UPDATE", propertyId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Property not found.");
        }
        return rows.get(0);
    }

    private Map<String, Object> lockContractProperty(int contractId) {
        List<Map<String, Object>> rows = sql.query(
                "SELECT property_id FROM rental_contract WHERE contract_id = ?", contractId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Contract not found.");
        }
        return lockProperty(((Number) rows.get(0).get("property_id")).intValue());
    }

    private Map<String, Object> findContract(int contractId) {
        List<Map<String, Object>> rows = sql.query(
                "SELECT property_id, contract_status, end_date FROM rental_contract WHERE contract_id = ?", contractId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Contract not found.");
        }
        return rows.get(0);
    }

    private boolean hasActiveContract(int propertyId) {
        return ((Number) sql.query(
                "SELECT COUNT(*) AS cnt FROM rental_contract WHERE property_id = ? AND contract_status = 'Active'",
                propertyId).get(0).get("cnt")).longValue() > 0;
    }

    private void releaseProperty(int propertyId) {
        if (!hasActiveContract(propertyId)) {
            // Do not alter a property that is already available or under maintenance.
            sql.update("UPDATE property SET status = 'Available' WHERE property_id = ? AND status = 'Rented'", propertyId);
        }
    }
}
