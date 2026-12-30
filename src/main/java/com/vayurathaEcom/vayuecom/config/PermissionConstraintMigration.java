package com.vayurathaEcom.vayuecom.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hibernate may have created a check constraint that lists the permission names that existed then.
 * ddl-auto=update never widens it, so a new permission such as EVENT_READ could not be saved on a role.
 * Dropping it is safe: the Permission enum already limits the values.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PermissionConstraintMigration implements ApplicationRunner {

    private static final String SCHEMA = "ecom";
    private static final List<String> TABLES = List.of("role_permissions", "company_user_permissions");

    /**
     * Pages that got their own permission later, and the permission that opened them before. Whoever has the old one gets
     * the new one, only while nobody has the new one yet, so a tick that an admin removes later stays removed.
     */
    private static final Map<String, String> SPLIT = new LinkedHashMap<>();
    static {
        SPLIT.put("PILOT_READ", "SERVICE_ENROLLMENT_READ");
        SPLIT.put("PILOT_UPDATE", "SERVICE_ENROLLMENT_UPDATE");
        SPLIT.put("LIVE_MAP_VIEW", "SERVICE_ENROLLMENT_READ");
        SPLIT.put("ACTIVITY_LOG_VIEW", "COMPANY_USER_READ");
        SPLIT.put("CALENDAR_READ", "ORDER_READ");
        // Shows all the money, so at first only for those who can edit roles
        SPLIT.put("SALES_REPORT_VIEW", "ROLE_UPDATE");
        for (String meta : List.of("META_LEAD_READ", "META_LEAD_UPDATE", "META_LEAD_DELETE", "META_LEAD_EXPORT", "META_CONFIG_READ", "META_CONFIG_UPDATE")) {
            SPLIT.put(meta, "ROLE_UPDATE");
        }
        for (String ad : List.of("AD_READ", "AD_WRITE", "AD_UPDATE", "AD_DELETE", "ADS_REPORT_VIEW")) SPLIT.put(ad, "ROLE_UPDATE");
    }

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        for (String table : TABLES) {
            try {
                List<String> constraints = jdbcTemplate.queryForList("""
                        select c.conname
                        from pg_constraint c
                        join pg_class t on t.oid = c.conrelid
                        join pg_namespace n on n.oid = t.relnamespace
                        where n.nspname = ? and t.relname = ? and c.contype = 'c'
                          and pg_get_constraintdef(c.oid) ilike '%permission%'
                        """, String.class, SCHEMA, table);
                for (String name : constraints) {
                    jdbcTemplate.execute("alter table " + SCHEMA + "." + table
                            + " drop constraint if exists \"" + name.replace("\"", "") + "\"");
                    log.info("Dropped stale permission check constraint {} on {}.{}", name, SCHEMA, table);
                }
            } catch (Exception e) {
                log.warn("Could not check permission constraints on {}.{}: {}", SCHEMA, table, e.getMessage());
            }
        }
        SPLIT.forEach(this::copyPermission);
    }

    private void copyPermission(String added, String old) {
        try {
            Integer used = jdbcTemplate.queryForObject("select (select count(*) from ecom.role_permissions where permission = ?)"
                    + " + (select count(*) from ecom.company_user_permissions where permission = ?)", Integer.class, added, added);
            if (used == null || used > 0) return;
            int roles = jdbcTemplate.update("insert into ecom.role_permissions (role_id, permission)"
                    + " select distinct role_id, ? from ecom.role_permissions where permission = ?", added, old);
            int staff = jdbcTemplate.update("insert into ecom.company_user_permissions (company_user_id, permission)"
                    + " select distinct company_user_id, ? from ecom.company_user_permissions where permission = ?", added, old);
            log.info("New permission {} given to {} role(s) and {} staff who had {}", added, roles, staff, old);
        } catch (Exception e) {
            log.warn("Could not give the new permission {}: {}", added, e.getMessage());
        }
    }
}
