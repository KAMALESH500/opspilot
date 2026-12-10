package com.opspilot.repository;

import com.opspilot.entity.ClassificationRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClassificationRuleRepository extends JpaRepository<ClassificationRule, Long> {
    List<ClassificationRule> findAllByOrderByRuleOrderAsc();
    List<ClassificationRule> findByActiveTrueOrderByRuleOrderAsc();
}
