package iuh.fit.watchstore.repository;

import iuh.fit.watchstore.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findFirstByModelIgnoreCase(String model);

    Optional<Product> findFirstByNameIgnoreCase(String name);

    boolean existsByModelIgnoreCase(String model);

    boolean existsByModelIgnoreCaseAndIdNot(String model, Long id);

    List<Product> findByCategory_Id(Long categoryId);
    
    List<Product> findByBrand_Id(Long brandId);
    
    List<Product> findByStatusTrue();

    long countByStatusTrue();

    long countByStatusTrueAndStockLessThanEqual(int stock);
    
    List<Product> findByNameContainingIgnoreCaseOrModelContainingIgnoreCase(String name, String model);
    
    boolean existsByCategory_Id(Long categoryId);
    
    boolean existsByBrand_Id(Long brandId);

    @Query("SELECT p FROM Product p LEFT JOIN FETCH p.brand LEFT JOIN FETCH p.category WHERE p.id = :id")
    Optional<Product> findByIdWithBrandAndCategory(@Param("id") Long id);

    @Query("SELECT p FROM Product p LEFT JOIN FETCH p.brand LEFT JOIN FETCH p.category WHERE p.status = true AND p.brand.id IN :brandIds")
    List<Product> findActiveByBrandIds(@Param("brandIds") List<Long> brandIds);

    @Query("SELECT p FROM Product p LEFT JOIN FETCH p.brand LEFT JOIN FETCH p.category WHERE p.status = true")
    List<Product> findAllActiveWithBrandAndCategory();

    @Query("SELECT p FROM Product p LEFT JOIN FETCH p.brand LEFT JOIN FETCH p.category WHERE p.id IN :ids AND p.status = true")
    List<Product> findActiveByIdsWithBrandAndCategory(@Param("ids") List<Long> ids);

    @Query("SELECT p FROM Product p LEFT JOIN FETCH p.brand LEFT JOIN FETCH p.category WHERE p.id IN :ids")
    List<Product> findByIdsWithBrandAndCategory(@Param("ids") List<Long> ids);

    @Query("SELECT p FROM Product p LEFT JOIN FETCH p.brand LEFT JOIN FETCH p.category WHERE p.status = true AND p.stock <= :threshold ORDER BY p.stock ASC, p.id ASC")
    List<Product> findLowStockActiveProducts(@Param("threshold") int threshold, Pageable pageable);

    @Query(value = "SELECT p FROM Product p LEFT JOIN FETCH p.brand LEFT JOIN FETCH p.category " +
            "WHERE (:keyword IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "       OR LOWER(p.model) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "AND (:categoryId IS NULL OR p.category.id = :categoryId) " +
            "AND (:brandId IS NULL OR p.brand.id = :brandId) " +
            "AND (:status IS NULL OR p.status = :status) " +
            "AND (:lowStock = false OR p.stock <= 5)",
            countQuery = "SELECT COUNT(p) FROM Product p " +
            "WHERE (:keyword IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "       OR LOWER(p.model) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
            "AND (:categoryId IS NULL OR p.category.id = :categoryId) " +
            "AND (:brandId IS NULL OR p.brand.id = :brandId) " +
            "AND (:status IS NULL OR p.status = :status) " +
            "AND (:lowStock = false OR p.stock <= 5)")
    Page<Product> searchAdminProducts(@Param("keyword") String keyword,
                                      @Param("categoryId") Long categoryId,
                                      @Param("brandId") Long brandId,
                                      @Param("status") Boolean status,
                                      @Param("lowStock") boolean lowStock,
                                      Pageable pageable);

    @Query("SELECT p.category.id, COUNT(p) FROM Product p WHERE p.category IS NOT NULL GROUP BY p.category.id")
    List<Object[]> countProductsGroupByCategory();

    @Query("SELECT p.brand.id, COUNT(p) FROM Product p WHERE p.brand IS NOT NULL GROUP BY p.brand.id")
    List<Object[]> countProductsGroupByBrand();

    @Query("SELECT p FROM Product p WHERE p.status = true " +
           "AND (:keyword IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "     OR LOWER(p.model) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "     OR (p.brand IS NOT NULL AND LOWER(p.brand.name) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "     OR (p.category IS NOT NULL AND LOWER(p.category.name) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "     OR (p.movement IS NOT NULL AND LOWER(p.movement) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "     OR (p.description IS NOT NULL AND LOWER(p.description) LIKE LOWER(CONCAT('%', :keyword, '%')))) " +
           "AND (:minPrice IS NULL OR p.price >= :minPrice) " +
           "AND (:maxPrice IS NULL OR p.price <= :maxPrice) " +
           "AND (:gender IS NULL OR LOWER(p.gender) = LOWER(:gender) OR LOWER(p.gender) LIKE LOWER(CONCAT('%', :gender, '%')) OR LOWER(p.gender) = 'unisex')")
    List<Product> searchForAi(@Param("keyword") String keyword,
                              @Param("minPrice") Double minPrice,
                              @Param("maxPrice") Double maxPrice,
                              @Param("gender") String gender);
}
