package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByPhone(String phone);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    boolean existsByRole(User.Role role);

    List<User> findAllByRole(User.Role role);

    Optional<User> findByUserIdAndRole(Long userId, User.Role role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT u FROM User u
            WHERE u.role = :role
            AND u.accountStatus = :accountStatus
            """)
    List<User> findAllByRoleAndAccountStatusForUpdate(
            @Param("role") User.Role role,
            @Param("accountStatus") User.AccountStatus accountStatus
    );
}