package iuh.fit.watchstore.repository;

import iuh.fit.watchstore.entity.Order;
import iuh.fit.watchstore.entity.enums.OrderStatus;
import iuh.fit.watchstore.entity.enums.PaymentMethod;
import iuh.fit.watchstore.entity.enums.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByUser_IdOrderByCreatedAtDesc(Long userId);
    
    List<Order> findByStatus(OrderStatus status);

    long countByStatus(OrderStatus status);
    
    boolean existsByUser_Id(Long userId);

    long countByUser_Id(Long userId);

    @Query("SELECT o FROM Order o LEFT JOIN FETCH o.user LEFT JOIN FETCH o.payment ORDER BY o.createdAt DESC, o.id DESC")
    List<Order> findAllWithUserAndPaymentOrderByCreatedAtDesc();

    @Query("SELECT o FROM Order o LEFT JOIN FETCH o.user LEFT JOIN FETCH o.payment WHERE o.id = :id")
    Optional<Order> findByIdWithUserAndPayment(@Param("id") Long id);

    @Query("SELECT o FROM Order o LEFT JOIN FETCH o.payment WHERE o.user.id = :userId ORDER BY o.createdAt DESC, o.id DESC")
    List<Order> findByUserIdWithPaymentOrderByCreatedAtDesc(@Param("userId") Long userId);

    @Query("SELECT o FROM Order o LEFT JOIN FETCH o.user LEFT JOIN FETCH o.payment " +
           "WHERE (:start IS NULL OR o.createdAt >= :start) " +
           "AND (:end IS NULL OR o.createdAt <= :end) " +
           "ORDER BY o.createdAt DESC, o.id DESC")
    List<Order> findInDateRangeWithUserAndPayment(@Param("start") LocalDateTime start,
                                                  @Param("end") LocalDateTime end);

    @Query(value = "SELECT o FROM Order o LEFT JOIN FETCH o.user u LEFT JOIN FETCH o.payment p " +
            "WHERE (:keyword IS NULL OR CAST(o.id AS string) LIKE CONCAT('%', :keyword, '%') " +
            "       OR LOWER(o.receiverName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "       OR LOWER(o.phone) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "       OR (u IS NOT NULL AND LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')))) " +
            "AND (:status IS NULL OR o.status = :status) " +
            "AND (:paymentMethod IS NULL OR (p IS NOT NULL AND p.method = :paymentMethod)) " +
            "AND (:paymentStatus IS NULL OR (p IS NOT NULL AND p.status = :paymentStatus))",
            countQuery = "SELECT COUNT(o) FROM Order o LEFT JOIN o.user u LEFT JOIN o.payment p " +
            "WHERE (:keyword IS NULL OR CAST(o.id AS string) LIKE CONCAT('%', :keyword, '%') " +
            "       OR LOWER(o.receiverName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "       OR LOWER(o.phone) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "       OR (u IS NOT NULL AND LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')))) " +
            "AND (:status IS NULL OR o.status = :status) " +
            "AND (:paymentMethod IS NULL OR (p IS NOT NULL AND p.method = :paymentMethod)) " +
            "AND (:paymentStatus IS NULL OR (p IS NOT NULL AND p.status = :paymentStatus))")
    Page<Order> searchAdminOrders(@Param("keyword") String keyword,
                                  @Param("status") OrderStatus status,
                                  @Param("paymentMethod") PaymentMethod paymentMethod,
                                  @Param("paymentStatus") PaymentStatus paymentStatus,
                                  Pageable pageable);

    @Query("SELECT o.user.id, COUNT(o), " +
           "COALESCE(SUM(CASE WHEN o.status <> iuh.fit.watchstore.entity.enums.OrderStatus.CANCELLED " +
           "AND (o.status = iuh.fit.watchstore.entity.enums.OrderStatus.COMPLETED " +
           "     OR (o.payment IS NOT NULL AND o.payment.status = iuh.fit.watchstore.entity.enums.PaymentStatus.PAID)) " +
           "THEN o.totalAmount ELSE 0.0 END), 0.0) " +
           "FROM Order o LEFT JOIN o.payment WHERE o.user.id IN :userIds GROUP BY o.user.id")
    List<Object[]> summarizeOrderStatsByUserIds(@Param("userIds") List<Long> userIds);
}
