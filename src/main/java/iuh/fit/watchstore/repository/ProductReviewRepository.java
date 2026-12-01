package iuh.fit.watchstore.repository;

import iuh.fit.watchstore.entity.ProductReview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductReviewRepository extends JpaRepository<ProductReview, Long> {

    @Query("SELECT r FROM ProductReview r LEFT JOIN FETCH r.user WHERE r.product.id = :productId AND r.approved = true ORDER BY r.createdAt DESC, r.id DESC")
    List<ProductReview> findApprovedByProductIdWithUser(@Param("productId") Long productId);

    @Query("SELECT r FROM ProductReview r LEFT JOIN FETCH r.product LEFT JOIN FETCH r.user WHERE r.approved = true ORDER BY r.rating DESC, r.createdAt DESC, r.id DESC")
    List<ProductReview> findFeaturedApprovedReviews(Pageable pageable);

    @Query("SELECT AVG(r.rating) FROM ProductReview r WHERE r.product.id = :productId AND r.approved = true")
    Double findAverageRatingByProductId(@Param("productId") Long productId);

    long countByProduct_IdAndApprovedTrue(Long productId);

    @Query("SELECT r.rating, COUNT(r) FROM ProductReview r WHERE r.product.id = :productId AND r.approved = true GROUP BY r.rating")
    List<Object[]> countApprovedGroupByRating(@Param("productId") Long productId);

    boolean existsByUser_IdAndProduct_Id(Long userId, Long productId);

    Optional<ProductReview> findByUser_IdAndProduct_Id(Long userId, Long productId);

    @Query("SELECT r.product.id FROM ProductReview r WHERE r.user.id = :userId AND r.product.id IN :productIds")
    List<Long> findReviewedProductIds(@Param("userId") Long userId, @Param("productIds") List<Long> productIds);

    @Query(value = "SELECT r FROM ProductReview r LEFT JOIN FETCH r.product p LEFT JOIN FETCH r.user u " +
            "WHERE (:keyword IS NULL " +
            "       OR (p IS NOT NULL AND LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "       OR (u IS NOT NULL AND (LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')))) " +
            "       OR LOWER(r.comment) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "AND (:rating IS NULL OR r.rating = :rating) " +
            "AND (:approved IS NULL OR r.approved = :approved)",
            countQuery = "SELECT COUNT(r) FROM ProductReview r LEFT JOIN r.product p LEFT JOIN r.user u " +
            "WHERE (:keyword IS NULL " +
            "       OR (p IS NOT NULL AND LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "       OR (u IS NOT NULL AND (LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')))) " +
            "       OR LOWER(r.comment) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "AND (:rating IS NULL OR r.rating = :rating) " +
            "AND (:approved IS NULL OR r.approved = :approved)")
    Page<ProductReview> searchAdminReviews(@Param("keyword") String keyword,
                                           @Param("rating") Integer rating,
                                           @Param("approved") Boolean approved,
                                           Pageable pageable);
}
