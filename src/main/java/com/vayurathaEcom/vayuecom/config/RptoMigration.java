package com.vayurathaEcom.vayuecom.config;

import com.vayurathaEcom.vayuecom.enitity.Rpto;
import com.vayurathaEcom.vayuecom.repository.RptoRepository;
import com.vayurathaEcom.vayuecom.service.rpto.RptoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Moves the batches and students from before RPTOs existed to a "Main RPTO". Runs on every start and only
 * touches rows that have no RPTO or paid amount yet, so nothing changes once it is done.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RptoMigration implements ApplicationRunner {

    private final JdbcTemplate jdbc;
    private final RptoRepository rptoRepo;

    @Override
    public void run(ApplicationArguments args) {
        dropOldConstraints();
        try {
            Rpto main = rptoRepo.findFirstByMainRptoTrueOrderByIdAsc().orElseGet(() -> rptoRepo.save(
                    Rpto.builder().name("Main RPTO").fee(RptoService.DEFAULT_FEE).active(true).mainRpto(true).build()));
            int slots = jdbc.update("update ecom.rpc_batch_slots set rpto_id = ? where rpto_id is null", main.getId());
            jdbc.update("""
                    update ecom.rpc_enrollment set rpto_id = (select s.rpto_id from ecom.rpc_batch_slots s where s.id = batch_slot_id)
                    where rpto_id is null and batch_slot_id is not null""");
            // Until now the full fee was the only option
            int paid = jdbc.update("""
                    update ecom.rpc_enrollment set total_fee = ?, amount_paid = ?, rpto_id = coalesce(rpto_id, ?)
                    where payment_status = 'SUCCESS' and amount_paid is null""",
                    RptoService.DEFAULT_FEE, RptoService.DEFAULT_FEE, main.getId());
            if (slots + paid > 0) {
                log.info("RPTO migration: {} batches and {} paid students moved to the main RPTO", slots, paid);
            }
        } catch (Exception e) {
            log.error("RPTO migration failed", e);
        }
    }

    /** Before: one batch per date for the whole company, on Monday or Thursday only. */
    private void dropOldConstraints() {
        try {
            List<String> names = jdbc.queryForList("""
                    select c.conname from pg_constraint c
                    join pg_class t on t.oid = c.conrelid
                    join pg_namespace n on n.oid = t.relnamespace
                    where n.nspname = 'ecom' and t.relname = 'rpc_batch_slots'
                      and ((c.contype = 'c' and pg_get_constraintdef(c.oid) ilike '%batch_day%')
                        or (c.contype = 'u' and pg_get_constraintdef(c.oid) ilike '%batch_date%'
                                            and pg_get_constraintdef(c.oid) not ilike '%rpto_id%'))""", String.class);
            for (String name : names) {
                jdbc.execute("alter table ecom.rpc_batch_slots drop constraint if exists \"" + name.replace("\"", "") + "\"");
                log.info("Dropped old constraint {} on ecom.rpc_batch_slots", name);
            }
        } catch (Exception e) {
            log.warn("Could not check the constraints on ecom.rpc_batch_slots: {}", e.getMessage());
        }
    }
}
