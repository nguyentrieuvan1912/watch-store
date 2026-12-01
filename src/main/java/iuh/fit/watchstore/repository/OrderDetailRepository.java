package iuh.fit.watchstore.repository;

import iuh.fit.watchstore.entity.OrderDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OrderDetailRepository extends JpaRepository<OrderDetail, Long> {
    boolean existsByProduct_Id(Long productId);
    
    List<OrderDetail> findByOrder_Id(Long orderId);

    @Query("SELECT od FROM OrderDetail od LEFT JOIN FETCH od.product p LEFT JOIN FETCH p.brand WHERE od.order.id = :orderId")
    List<OrderDetail> findByOrderIdWithProduct(@Param("orderId") Long orderId);

    @Query("SELECT od FROM OrderDetail od JOIN FETCH od.order o LEFT JOIN FETCH o.payment JOIN FETCH od.product p " +
           "WHERE o.status <> iuh.fit.watchstore.entity.enums.OrderStatus.CANCELLED " +
           "AND (o.status = iuh.fit.watchstore.entity.enums.OrderStatus.COMPLETED " +
           "     OR (o.payment IS NOT NULL AND o.payment.status = iuh.fit.watchstore.entity.enums.PaymentStatus.PAID)) " +
           "AND (:start IS NULL OR o.createdAt >= :start) " +
           "AND (:end IS NULL OR o.createdAt <= :end)")
    List<OrderDetail> findRevenueDetailsInDateRange(@Param("start") LocalDateTime start,
                                                    @Param("end") LocalDateTime end);

    @Query("SELECT CASE WHEN COUNT(od) > 0 THEN true ELSE false END FROM OrderDetail od " +
           "WHERE od.order.user.id = :userId AND od.product.id = :productId " +
           "AND od.order.status = iuh.fit.watchstore.entity.enums.OrderStatus.COMPLETED")
    boolean existsCompletedPurchase(@Param("userId") Long userId, @Param("productId") Long productId);
}
