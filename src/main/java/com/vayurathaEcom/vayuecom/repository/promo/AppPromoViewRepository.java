package com.vayurathaEcom.vayuecom.repository.promo;

import com.vayurathaEcom.vayuecom.enitity.promo.AppPromoView;
import org.springframework.data.jpa.repository.*;

import java.time.LocalDate;
import java.util.List;

public interface AppPromoViewRepository extends JpaRepository<AppPromoView, Long> {

    interface Count {
        Long getPromoId();
        long getPeople();
        long getViews();
        long getTaps();
    }

    /** One statement, so two requests at the same moment cannot lose a count. */
    @Modifying
    @Query(value = """
            insert into ecom.app_promo_views (promo_id, user_id, seen_on, views, taps) values (:promoId, :userId, :day, :views, :taps)
            on conflict (promo_id, user_id, seen_on) do update
            set views = app_promo_views.views + excluded.views, taps = app_promo_views.taps + excluded.taps""", nativeQuery = true)
    void add(Long promoId, Long userId, LocalDate day, int views, int taps);

    @Query("select v.promoId as promoId, count(distinct v.userId) as people, sum(v.views) as views, sum(v.taps) as taps"
            + " from AppPromoView v where v.seenOn between :from and :to group by v.promoId")
    List<Count> count(LocalDate from, LocalDate to);

    @Modifying
    @Query("delete from AppPromoView v where v.promoId = :promoId")
    void deleteFor(Long promoId);
}
