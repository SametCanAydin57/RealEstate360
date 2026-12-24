package com.deu.realestate360.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class SqlExecutor {

    private final JdbcTemplate jdbcTemplate;

    public SqlExecutor(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> query(String sql, Object... args) {
        List<Map<String, Object>> result = jdbcTemplate.queryForList(sql, args);
        logQuery(sql, args);
        return result;
    }

    /**
     * Reads the query log without generating another log entry.
     */
    public List<Map<String, Object>> queryWithoutLog(String sql, Object... args) {
        return jdbcTemplate.queryForList(sql, args);
    }

    public int update(String sql, Object... args) {
        int affected = jdbcTemplate.update(sql, args);
        logQuery(sql, args);
        return affected;
    }

    public void updateOne(String sql, Object... args) {
        if (update(sql, args) != 1) {
            throw new EmptyResultDataAccessException(1);
        }
    }

    private void logQuery(String sql, Object... args) {
        if (sql == null || sql.isBlank()) {
            return;
        }
        String normalized = sql.toLowerCase(Locale.ROOT);
        if (normalized.contains("query_log")) {
            return;
        }
        // Keep the statement visible without storing phone numbers, IDs or other parameter values.
        String entry = sql;
        try {
            jdbcTemplate.update("INSERT INTO query_log (executed_query) VALUES (?)", entry);
        } catch (Exception ex) {
            // PostgreSQL cannot continue an aborted transaction. Let callers roll it back.
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                throw ex;
            }
            System.err.println("[SqlExecutor] could not write to query_log.");
        }
    }
}
