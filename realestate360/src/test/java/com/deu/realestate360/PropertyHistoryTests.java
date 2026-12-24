package com.deu.realestate360;

import com.deu.realestate360.controller.PropertyController;
import com.deu.realestate360.service.DashboardViewService;
import com.deu.realestate360.service.RentalService;
import com.deu.realestate360.service.SqlExecutor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import static org.junit.jupiter.api.Assertions.*;

class PropertyHistoryTests {
    private static class HistorySql extends SqlExecutor {
        final List<String> statements = new ArrayList<>();
        boolean exists = true;
        boolean hasRecords = true;
        boolean failAppointments = false;

        HistorySql() { super(null); }

        @Override public List<Map<String, Object>> query(String statement, Object... args) {
            statements.add(statement);
            if (statement.contains("AS total_count")) {
                assertEquals(0, args.length);
                return List.of(Map.of("total_count", 2));
            }

            // Every domain query must be scoped to the selected property using a bind parameter.
            assertTrue(statement.contains("property_id = ?"));
            assertEquals(1, args.length);
            assertEquals(7, args[0]);

            if (statement.contains("JOIN property_owner")) {
                return exists ? List.of(Map.of("property_id", 7, "status", hasRecords ? "Rented" : "Available")) : List.of();
            }
            if (statement.contains("FROM rental_contract")) {
                return hasRecords ? List.of(
                        Map.of("contract_id", 19, "status", "Active", "tenant_name", "Active Tenant", "past_end", false),
                        Map.of("contract_id", 3, "status", "Expired", "tenant_name", "Previous Tenant", "past_end", false)
                ) : List.of();
            }
            if (statement.contains("FROM viewing_appointment")) {
                if (failAppointments) throw new org.springframework.dao.DataAccessResourceFailureException("test");
                return hasRecords ? List.of(Map.of("appointment_id", 5, "status", "Completed")) : List.of();
            }
            if (statement.contains("AS total_bills")) {
                assertTrue(statement.contains("FILTER (WHERE payment_status = 'Paid')"));
                assertTrue(statement.contains("payment_status = 'Unpaid' AND due_date < CURRENT_DATE"));
                return List.of(Map.of("total_bills", hasRecords ? 2 : 0,
                        "paid_sum", hasRecords ? new BigDecimal("850.00") : BigDecimal.ZERO,
                        "unpaid_sum", hasRecords ? new BigDecimal("1200.00") : BigDecimal.ZERO,
                        "overdue_sum", hasRecords ? new BigDecimal("1200.00") : BigDecimal.ZERO));
            }
            if (statement.contains("FROM utility_bill")) {
                return hasRecords ? List.of(
                        Map.of("bill_id", 1, "payment_status", "Paid", "overdue", false),
                        Map.of("bill_id", 2, "payment_status", "Unpaid", "overdue", true)
                ) : List.of();
            }
            throw new AssertionError("Unexpected query: " + statement);
        }

        @Override public List<Map<String, Object>> queryWithoutLog(String statement, Object... args) {
            assertTrue(statement.contains("FROM query_log"));
            assertTrue(statement.contains("LIMIT 12"));
            return List.of();
        }

        @Override public int update(String statement, Object... args) {
            throw new AssertionError("Property history must not modify business data");
        }

        @Override public void updateOne(String statement, Object... args) {
            throw new AssertionError("Property history must not modify business data");
        }
    }

    private PropertyController controller(HistorySql sql) {
        return new PropertyController(sql, new RentalService(sql), new DashboardViewService(sql));
    }

    @Test void historyReturnsActiveTenantPreviousContractsAppointmentsAndBills() {
        HistorySql sql = new HistorySql();
        ExtendedModelMap model = new ExtendedModelMap();
        assertEquals("index", controller(sql).propertyHistory(7, model));
        assertEquals("propertyHistory", model.get("activeTab"));
        assertEquals(7, ((Map<?, ?>) model.get("historyProperty")).get("property_id"));
        assertEquals("Active Tenant", ((Map<?, ?>) model.get("historyCurrentContract")).get("tenant_name"));
        assertEquals(2, ((List<?>) model.get("historyContracts")).size());
        assertEquals(1, ((List<?>) model.get("historyAppointments")).size());
        assertEquals(2, ((List<?>) model.get("historyBills")).size());
        assertEquals(new BigDecimal("1200.00"), ((Map<?, ?>) model.get("historyBillStats")).get("unpaid_sum"));
        assertEquals(6, sql.statements.size());
        assertNull(model.get("historyError"));
        assertTrue(model.containsKey("logs"));
    }

    @Test void propertyWithNoHistoryShowsEmptyCollectionsAndZeroTotals() {
        HistorySql sql = new HistorySql();
        sql.hasRecords = false;
        ExtendedModelMap model = new ExtendedModelMap();
        controller(sql).propertyHistory(7, model);
        assertNotNull(model.get("historyProperty"));
        assertNull(model.get("historyCurrentContract"));
        assertEquals(List.of(), model.get("historyContracts"));
        assertEquals(List.of(), model.get("historyAppointments"));
        assertEquals(List.of(), model.get("historyBills"));
        assertEquals(BigDecimal.ZERO, ((Map<?, ?>) model.get("historyBillStats")).get("unpaid_sum"));
        assertNull(model.get("historyError"));
    }

    @Test void missingPropertyStopsBeforeRelatedQueries() {
        HistorySql sql = new HistorySql();
        sql.exists = false;
        ExtendedModelMap model = new ExtendedModelMap();
        controller(sql).propertyHistory(7, model);
        assertNull(model.get("historyProperty"));
        assertTrue(model.get("historyError").toString().contains("Property not found"));
        assertEquals(2, sql.statements.size());
    }

    @Test void nonPositivePropertyIdDoesNotQueryAnyHistory() {
        HistorySql sql = new HistorySql();
        ExtendedModelMap model = new ExtendedModelMap();
        controller(sql).propertyHistory(0, model);
        assertNull(model.get("historyProperty"));
        assertNotNull(model.get("historyError"));
        assertEquals(1, sql.statements.size());
    }

    @Test void queryFailureDoesNotExposeAnExceptionOrPartialHistory() {
        HistorySql sql = new HistorySql();
        sql.failAppointments = true;
        ExtendedModelMap model = new ExtendedModelMap();
        assertEquals("index", controller(sql).propertyHistory(7, model));
        assertNull(model.get("historyProperty"));
        assertEquals(List.of(), model.get("historyContracts"));
        assertTrue(model.get("historyError").toString().contains("could not be loaded"));
        assertTrue(model.containsKey("logs"));
    }
}
