package iuh.fit.watchstore.repository;

import iuh.fit.watchstore.entity.SupportTicket;
import iuh.fit.watchstore.entity.enums.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

    List<SupportTicket> findAllByOrderByCreatedAtDesc();

    List<SupportTicket> findByUser_IdOrderByCreatedAtDesc(Long userId);

    List<SupportTicket> findByUser_IdOrderByCreatedAtAsc(Long userId);

    long countByStatus(TicketStatus status);

    @Query("SELECT t FROM SupportTicket t LEFT JOIN FETCH t.user ORDER BY t.createdAt DESC, t.id DESC")
    List<SupportTicket> findAllWithUserOrderByCreatedAtDesc();

    @Query("SELECT t FROM SupportTicket t LEFT JOIN FETCH t.user WHERE t.status = :status ORDER BY t.createdAt DESC, t.id DESC")
    List<SupportTicket> findByStatusWithUserOrderByCreatedAtDesc(@Param("status") TicketStatus status);

    @Query(value = "SELECT t FROM SupportTicket t LEFT JOIN FETCH t.user " +
            "WHERE (:status IS NULL OR t.status = :status) " +
            "AND (:handlerType IS NULL " +
            "     OR (:handlerType = 'AI' AND t.handledByAi = true) " +
            "     OR (:handlerType = 'HUMAN' AND (t.handledByAi IS NULL OR t.handledByAi = false) AND t.adminReply IS NOT NULL AND t.adminReply <> '')) " +
            "AND (:keyword IS NULL OR LOWER(t.customerName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "     OR LOWER(t.customerContact) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "     OR LOWER(t.message) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "     OR (t.adminReply IS NOT NULL AND LOWER(t.adminReply) LIKE LOWER(CONCAT('%', :keyword, '%'))))",
            countQuery = "SELECT COUNT(t) FROM SupportTicket t " +
            "WHERE (:status IS NULL OR t.status = :status) " +
            "AND (:handlerType IS NULL " +
            "     OR (:handlerType = 'AI' AND t.handledByAi = true) " +
            "     OR (:handlerType = 'HUMAN' AND (t.handledByAi IS NULL OR t.handledByAi = false) AND t.adminReply IS NOT NULL AND t.adminReply <> '')) " +
            "AND (:keyword IS NULL OR LOWER(t.customerName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "     OR LOWER(t.customerContact) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "     OR LOWER(t.message) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "     OR (t.adminReply IS NOT NULL AND LOWER(t.adminReply) LIKE LOWER(CONCAT('%', :keyword, '%'))))")
    Page<SupportTicket> searchAdminTickets(@Param("status") TicketStatus status,
                                           @Param("handlerType") String handlerType,
                                           @Param("keyword") String keyword,
                                           Pageable pageable);
}
