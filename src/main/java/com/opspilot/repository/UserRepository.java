package com.opspilot.repository;

import com.opspilot.entity.User;
import com.opspilot.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsernameIgnoreCase(String username);
    boolean existsByUsernameIgnoreCase(String username);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
    List<User> findAllByOrderByFullNameAsc();
    List<User> findByRoleAndActiveTrue(Role role);
    List<User> findByTeamIdAndRoleAndActiveTrue(Long teamId, Role role);
    long countByRoleAndActiveTrue(Role role);
    long countByTeamIdAndActiveTrue(Long teamId);
}
