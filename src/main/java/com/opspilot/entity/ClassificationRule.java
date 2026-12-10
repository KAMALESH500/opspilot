package com.opspilot.entity;

import com.opspilot.enums.*;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "classification_rules")
public class ClassificationRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Severity minSeverity;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Criticality minCriticality;

    @Column(nullable = false)
    private boolean customerImpactRequired;

    @Column(nullable = false)
    private int minAffectedServices = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private Priority resultingPriority;

    @Column(nullable = false)
    private int ruleOrder = 100;

    @Column(nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Severity getMinSeverity() { return minSeverity; }
    public void setMinSeverity(Severity minSeverity) { this.minSeverity = minSeverity; }
    public Criticality getMinCriticality() { return minCriticality; }
    public void setMinCriticality(Criticality minCriticality) { this.minCriticality = minCriticality; }
    public boolean isCustomerImpactRequired() { return customerImpactRequired; }
    public void setCustomerImpactRequired(boolean customerImpactRequired) { this.customerImpactRequired = customerImpactRequired; }
    public int getMinAffectedServices() { return minAffectedServices; }
    public void setMinAffectedServices(int minAffectedServices) { this.minAffectedServices = minAffectedServices; }
    public Priority getResultingPriority() { return resultingPriority; }
    public void setResultingPriority(Priority resultingPriority) { this.resultingPriority = resultingPriority; }
    public int getRuleOrder() { return ruleOrder; }
    public void setRuleOrder(int ruleOrder) { this.ruleOrder = ruleOrder; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
