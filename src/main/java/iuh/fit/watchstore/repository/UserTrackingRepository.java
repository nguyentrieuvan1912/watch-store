package iuh.fit.watchstore.repository;

import iuh.fit.watchstore.entity.UserTracking;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface UserTrackingRepository extends JpaRepository<UserTracking, Long> {

    List<UserTracking> findTop20BySessionIdOrderByCreatedAtDesc(String sessionId);

    List<UserTracking> findTop20ByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("SELECT COUNT(t) FROM UserTracking t " +
           "WHERE (:start IS NULL OR t.createdAt >= :start) " +
           "AND (:end IS NULL OR t.createdAt <= :end)")
    long countEventsInDateRange(@Param("start") LocalDateTime start,
                                @Param("end") LocalDateTime end);

    @Query("SELECT LOWER(TRIM(t.searchKeyword)), COUNT(t) FROM UserTracking t " +
           "WHERE t.actionType = iuh.fit.watchstore.entity.enums.ActionType.SEARCH " +
           "AND t.searchKeyword IS NOT NULL AND TRIM(t.searchKeyword) <> '' " +
           "AND (:start IS NULL OR t.createdAt >= :start) " +
           "AND (:end IS NULL OR t.createdAt <= :end) " +
           "GROUP BY LOWER(TRIM(t.searchKeyword)) " +
           "ORDER BY COUNT(t) DESC")
    List<Object[]> findTopSearchKeywordsInDateRange(@Param("start") LocalDateTime start,
                                                    @Param("end") LocalDateTime end,
                                                    Pageable pageable);

    @Query("SELECT t.productId, COUNT(t) FROM UserTracking t " +
           "WHERE t.actionType = iuh.fit.watchstore.entity.enums.ActionType.VIEW " +
           "AND t.productId IS NOT NULL " +
           "AND (:start IS NULL OR t.createdAt >= :start) " +
           "AND (:end IS NULL OR t.createdAt <= :end) " +
           "GROUP BY t.productId " +
           "ORDER BY COUNT(t) DESC")
    List<Object[]> findTopViewedProductIdsInDateRange(@Param("start") LocalDateTime start,
                                                      @Param("end") LocalDateTime end,
                                                      Pageable pageable);
}
