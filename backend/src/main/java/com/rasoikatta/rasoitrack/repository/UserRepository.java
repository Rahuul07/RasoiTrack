
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
