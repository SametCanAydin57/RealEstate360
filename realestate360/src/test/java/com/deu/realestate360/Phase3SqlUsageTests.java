package com.deu.realestate360;

import com.deu.realestate360.controller.BillController;
import com.deu.realestate360.service.DashboardViewService;
import com.deu.realestate360.service.SqlExecutor;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class Phase3SqlUsageTests {
    private static class TestSql extends SqlExecutor {
        final List<String> reads = new ArrayList<>();
        final List<String> writes = new ArrayList<>();
        String paymentStatus = "Unpaid";

        TestSql() { super(null); }

        @Override public List<Map<String, Object>> query(String statement, Object... args) {
            reads.add(statement);
            if (statement.contains("FROM utility_bill") && statement.contains("FOR UPDATE")) {
                assertEquals(42, args[0]);
                return List.of(Map.of("payment_status", paymentStatus));
            }
            return List.of(Map.of()); // Only SQL routing, not actual data transport.
        }

        @Override public int update(String statement, Object... args) {
            writes.add(statement);
            assertEquals(42, args[0]);
            if (statement.startsWith("CALL public.sp_mark_bill_paid")) {
                paymentStatus = "Paid";
                return 0;
            }
            if (statement.contains("SET payment_status = 'Unpaid'")) {
                paymentStatus = "Unpaid";
                return 1;
            }
            fail("Unexpected write: " + statement);
            return 0;
        }
    }

    @Test void rentalAndViewingSelectorsUseAvailablePropertiesView() {
        TestSql sql = new TestSql();
        DashboardViewService dashboard = new DashboardViewService(sql);
        dashboard.populateContracts(new ExtendedModelMap());
        dashboard.populateAppointments(new ExtendedModelMap());
        assertEquals(2L, sql.reads.stream().filter(q -> q.contains("FROM public.v_available_properties_overview")).count());
    }

    @Test void analyticsUsesActiveContractsAndDistrictViews() {
        TestSql sql = new TestSql();
        new DashboardViewService(sql).populateAnalytics(new ExtendedModelMap());
        assertTrue(sql.reads.stream().anyMatch(q -> q.contains("FROM public.v_active_rental_contracts")));
        assertTrue(sql.reads.stream().anyMatch(q -> q.contains("FROM public.v_district_portfolio_summary")));
    }

    @Test void unpaidBillUsesStoredProcedure() {
        TestSql sql = new TestSql();
        RedirectAttributesModelMap feedback = new RedirectAttributesModelMap();
        new BillController(sql).toggleBill(42, feedback);
        assertEquals("Paid", sql.paymentStatus);
        assertEquals(List.of("CALL public.sp_mark_bill_paid(?)"), sql.writes);
        assertTrue(feedback.getFlashAttributes().containsKey("success"));
    }

    @Test void paidBillCanStillBeRevertedToUnpaid() {
        TestSql sql = new TestSql();
        sql.paymentStatus = "Paid";
        new BillController(sql).toggleBill(42, new RedirectAttributesModelMap());
        assertEquals("Unpaid", sql.paymentStatus);
        assertEquals(1, sql.writes.size());
        assertTrue(sql.writes.get(0).contains("SET payment_status = 'Unpaid'"));
    }
}
