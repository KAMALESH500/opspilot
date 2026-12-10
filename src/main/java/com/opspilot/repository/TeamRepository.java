package com.opspilot.repository;

import com.opspilot.entity.Team;
import com.opspilot.enums.AlertCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TeamRepository extends JpaRepository<Team, Long> {
    List<Team> findAllByOrderByNameAsc();
    List<Team> findBySpecializationAndAvailableTrue(AlertCategory specialization);
    List<Team> findByAvailableTrue();
    boolean existsByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
