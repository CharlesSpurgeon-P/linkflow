package com.linkflow.repository;

import com.linkflow.entity.ClickEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {

    long countByShortUrlIdAndClickedAtAfter(Long shortUrlId, Instant after);

    @Query("select count(distinct c.visitorHash) from ClickEvent c where c.shortUrl.id = :shortUrlId")
    long countUniqueVisitors(@Param("shortUrlId") Long shortUrlId);

    @Query(value = """
            select date(clicked_at) as day, count(*) as clicks
            from click_events
            where short_url_id = :shortUrlId and clicked_at >= :from
            group by date(clicked_at)
            order by day
            """, nativeQuery = true)
    List<Object[]> countDailyClicks(@Param("shortUrlId") Long shortUrlId, @Param("from") Instant from);

    @Query("""
            select c.referrer, count(c) from ClickEvent c
            where c.shortUrl.id = :shortUrlId and c.referrer is not null
            group by c.referrer
            order by count(c) desc
            """)
    List<Object[]> findTopReferrers(@Param("shortUrlId") Long shortUrlId, Pageable pageable);
}
