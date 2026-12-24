package com.deu.realestate360;

import com.deu.realestate360.controller.PropertyController;
import com.deu.realestate360.controller.RentalContractController;
import com.deu.realestate360.service.DashboardViewService;
import com.deu.realestate360.service.RentalService;
import com.deu.realestate360.service.SqlExecutor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import static org.junit.jupiter.api.Assertions.*;

class RentalWorkflowTests {
    private static class FakeSql extends SqlExecutor {
        String propertyStatus = "Available";
        String contractStatus = "Terminated";
        LocalDate endDate = LocalDate.now().plusYears(1);
        final List<String> writes = new ArrayList<>();

        FakeSql() { super(null); }

        @Override public List<Map<String, Object>> query(String statement, Object... args) {
            if (statement.contains("FOR NO KEY UPDATE"))
                return List.of(Map.of("property_id", 1, "owner_id", 2, "status", propertyStatus));
            if (statement.contains("COUNT(*) AS cnt"))
                return List.of(Map.of("cnt", "Active".equals(contractStatus) ? 1L : 0L));
            if (statement.contains("SELECT property_id, contract_status"))
                return List.of(Map.of("property_id", 1, "contract_status", contractStatus,
                        "end_date", java.sql.Date.valueOf(endDate)));
            if (statement.contains("SELECT property_id FROM rental_contract"))
                return List.of(Map.of("property_id", 1));
            throw new AssertionError("Unexpected query: " + statement);
        }

        @Override public void updateOne(String statement, Object... args) {
            writes.add(statement);
            if (statement.startsWith("INSERT INTO rental_contract")) contractStatus = "Active";
            if (statement.startsWith("DELETE FROM rental_contract")) contractStatus = "Deleted";
            if (statement.startsWith("UPDATE rental_contract")) contractStatus = args[0].toString();
            if (statement.contains("SET status = 'Rented'")) propertyStatus = "Rented";
        }

        @Override public int update(String statement, Object... args) {
            writes.add(statement);
            if (statement.startsWith("CALL public.sp_close_rental_contract")) {
                assertEquals(1, args[0]);
                contractStatus = args[1].toString();
                propertyStatus = "Available";
                return 0; // CALL does not return a row-update count.
            }
            if (statement.contains("SET status = 'Available'") && propertyStatus.equals("Rented"))
                propertyStatus = "Available";
            return 1;
        }
    }

    private PropertyController propertyController(FakeSql sql) {
        return new PropertyController(sql, new RentalService(sql), new DashboardViewService(sql));
    }

    private RentalContractController contractController(FakeSql sql) {
        return new RentalContractController(new RentalService(sql));
    }

    @Test void manualRentStateWithoutContractIsRejected() {
        FakeSql sql = new FakeSql();
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        propertyController(sql).updateProperty(1, BigDecimal.TEN, BigDecimal.ZERO, "Rented", ra);
        assertTrue(ra.getFlashAttributes().containsKey("error"));
        assertTrue(sql.writes.isEmpty());
    }

    @Test void activeContractPropertyCannotBeSetToMaintenance() {
        FakeSql sql = new FakeSql();
        sql.propertyStatus = "Rented";
        sql.contractStatus = "Active";
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        propertyController(sql).updateProperty(1, BigDecimal.TEN, BigDecimal.ZERO, "Maintenance", ra);
        assertTrue(ra.getFlashAttributes().containsKey("error"));
        assertTrue(sql.writes.isEmpty());
    }

    @Test void contractCreationRentsProperty() {
        FakeSql sql = new FakeSql();
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        LocalDate now = LocalDate.now();
        contractController(sql).addContract(1, 3, 4, now.toString(), now.plusYears(1).toString(),
                BigDecimal.TEN, BigDecimal.ZERO, ra);
        assertTrue(ra.getFlashAttributes().containsKey("success"));
        assertEquals("Active", sql.contractStatus);
        assertEquals("Rented", sql.propertyStatus);
        assertEquals(2, sql.writes.size());
    }

    @Test void terminatingActiveContractMakesPropertyAvailable() {
        FakeSql sql = new FakeSql();
        sql.propertyStatus = "Rented";
        sql.contractStatus = "Active";
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        contractController(sql).updateContract(1, "Terminated", ra);
        assertTrue(ra.getFlashAttributes().containsKey("success"));
        assertEquals("Available", sql.propertyStatus);
        assertEquals("Terminated", sql.contractStatus);
        assertEquals(1, sql.writes.size());
        assertTrue(sql.writes.get(0).startsWith("CALL public.sp_close_rental_contract"));
    }

    @Test void updatingOldContractDoesNotReleaseMaintenanceProperty() {
        FakeSql sql = new FakeSql();
        sql.propertyStatus = "Maintenance";
        RedirectAttributesModelMap ra = new RedirectAttributesModelMap();
        contractController(sql).updateContract(1, "Expired", ra);
        assertTrue(ra.getFlashAttributes().containsKey("success"));
        assertEquals("Maintenance", sql.propertyStatus);
        assertEquals(1, sql.writes.size());
    }

    @Test void reactivatingContractRentsAvailableProperty() {
        FakeSql sql = new FakeSql();
        new RentalService(sql).updateContract(1, "Active");
        assertEquals("Active", sql.contractStatus);
        assertEquals("Rented", sql.propertyStatus);
        assertEquals(2, sql.writes.size());
    }

    @Test void deletingActiveContractReleasesProperty() {
        FakeSql sql = new FakeSql();
        sql.propertyStatus = "Rented";
        sql.contractStatus = "Active";
        new RentalService(sql).deleteContract(1);
        assertEquals("Deleted", sql.contractStatus);
        assertEquals("Available", sql.propertyStatus);
        assertEquals(2, sql.writes.size());
    }

    @Test void pastEndDatePreventsContractReactivation() {
        FakeSql sql = new FakeSql();
        sql.endDate = LocalDate.now().minusDays(1);
        assertThrows(IllegalArgumentException.class,
                () -> new RentalService(sql).updateContract(1, "Active"));
        assertEquals("Available", sql.propertyStatus);
        assertEquals("Terminated", sql.contractStatus);
        assertTrue(sql.writes.isEmpty());
    }

    @Test void maintenancePropertyCannotBeRented() {
        FakeSql sql = new FakeSql();
        sql.propertyStatus = "Maintenance";
        LocalDate today = LocalDate.now();
        assertThrows(IllegalArgumentException.class,
                () -> new RentalService(sql).createContract(1, 3, 4,
                        today.toString(), today.plusYears(1).toString(), BigDecimal.TEN, BigDecimal.ZERO));
        assertEquals("Maintenance", sql.propertyStatus);
        assertTrue(sql.writes.isEmpty());
    }
}
