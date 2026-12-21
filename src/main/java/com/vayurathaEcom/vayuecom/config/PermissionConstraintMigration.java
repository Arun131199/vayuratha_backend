package com.vayurathaEcom.vayuecom.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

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
    }
}
