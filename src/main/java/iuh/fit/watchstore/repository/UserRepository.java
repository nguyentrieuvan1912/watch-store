package iuh.fit.watchstore.repository;

import iuh.fit.watchstore.entity.User;
import iuh.fit.watchstore.entity.enums.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByRole(Role role);

    @Query("SELECT u FROM User u WHERE u.role = :role " +
           "AND (:status IS NULL OR u.status = :status) " +
           "AND (:keyword IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "     OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "     OR (u.phone IS NOT NULL AND LOWER(u.phone) LIKE LOWER(CONCAT('%', :keyword, '%'))))")
    Page<User> searchUsersByRole(@Param("role") Role role,
                                 @Param("status") Boolean status,
                                 @Param("keyword") String keyword,
                                 Pageable pageable);
}
