package com.linkpulse.repo;

import com.linkpulse.domain.ClickEvent;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {

    long countByCode(String code);

    /** Rows of [date, count] for every day that had at least one click. */
    @Query(value = "SELECT DATE(clicked_at) AS click_day, COUNT(*) AS clicks "
            + "FROM click_events WHERE code = :code AND clicked_at >= :since "
            + "GROUP BY DATE(clicked_at) ORDER BY click_day", nativeQuery = true)
    List<Object[]> countByDay(@Param("code") String code, @Param("since") Instant since);

    /** Rows of [referrer, count], biggest first. Use a PageRequest to limit the number of rows. */
    @Query("select c.referrer, count(c) from ClickEvent c where c.code = :code "
            + "group by c.referrer order by count(c) desc")
    List<Object[]> topReferrers(@Param("code") String code, Pageable pageable);
}
