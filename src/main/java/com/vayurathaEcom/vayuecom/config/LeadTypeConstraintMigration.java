package com.vayurathaEcom.vayuecom.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class LeadTypeConstraintMigration implements ApplicationRunner {

    private static final String SCHEMA = "ecom";
    private static final List<String> TABLES = List.of("archived_records", "lead_assignments", "lead_remarks");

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
                          and pg_get_constraintdef(c.oid) ilike '%lead_type%'
                        """, String.class, SCHEMA, table);

                for (String name : constraints) {
                    jdbcTemplate.execute("alter table " + SCHEMA + "." + table
                            + " drop constraint if exists \"" + name.replace("\"", "") + "\"");
                    log.info("Dropped stale lead_type check constraint {} on {}.{}", name, SCHEMA, table);
                }
            } catch (Exception e) {
                log.warn("Could not check lead_type constraints on {}.{}: {}", SCHEMA, table, e.getMessage());
            }
        }
    }
}
