package iuh.fit.watchstore.repository;

import iuh.fit.watchstore.entity.Voucher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface VoucherRepository extends JpaRepository<Voucher, Long> {

    Optional<Voucher> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    @Query("SELECT v FROM Voucher v " +
           "WHERE (:keyword IS NULL OR LOWER(v.code) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "       OR (v.description IS NOT NULL AND LOWER(v.description) LIKE LOWER(CONCAT('%', :keyword, '%')))) " +
           "AND (:state IS NULL " +
           "     OR (:state = 'ACTIVE' AND v.active = true " +
           "         AND (v.startDate IS NULL OR v.startDate <= :now) " +
           "         AND (v.endDate IS NULL OR v.endDate >= :now) " +
           "         AND (v.usageLimit IS NULL OR v.usedCount < v.usageLimit)) " +
           "     OR (:state = 'EXPIRED' AND v.active = true " +
           "         AND ((v.endDate IS NOT NULL AND v.endDate < :now) " +
           "              OR (v.usageLimit IS NOT NULL AND v.usedCount >= v.usageLimit))) " +
           "     OR (:state = 'INACTIVE' AND v.active = false))")
    Page<Voucher> searchAdminVouchers(@Param("keyword") String keyword,
                                      @Param("state") String state,
                                      @Param("now") LocalDateTime now,
                                      Pageable pageable);
}
