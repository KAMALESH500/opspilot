package com.opspilot.service;

import com.opspilot.entity.ClassificationRule;
import com.opspilot.enums.Criticality;
import com.opspilot.enums.Priority;
import com.opspilot.enums.Severity;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Rule-based priority engine (Module 5). Pure Java, no database access.
 *
 * Step 1 - admin-configured rules are checked in order; the first rule whose conditions all hold wins.
 * Step 2 - if no rule matches, a score decides:
 *   score = severity(1-4) + service criticality(1-4) + customer impact(+2) + extra affected services (+1 each, max +2)
 *   score >= 10 -> P1, >= 7 -> P2, >= 5 -> P3, otherwise P4.
 */
@Component
public class PriorityClassificationEngine {

    public record Input(Severity severity, Criticality criticality, boolean customerImpact, int affectedServices) { }

    public record Result(Priority priority, int score, String reason) { }

    public Result classify(Input in, List<ClassificationRule> rules) {
        for (ClassificationRule rule : rules) {
            if (rule.isActive() && matches(rule, in)) {
                return new Result(rule.getResultingPriority(), score(in), "Rule: " + rule.getName());
            }
        }
        int score = score(in);
        Priority p = score >= 10 ? Priority.P1 : score >= 7 ? Priority.P2 : score >= 5 ? Priority.P3 : Priority.P4;
        return new Result(p, score, "Score " + score + " (severity " + in.severity() + ", criticality " + in.criticality()
                + (in.customerImpact() ? ", customer impact" : "") + ", affected services " + in.affectedServices() + ")");
    }

    public int score(Input in) {
        int s = in.severity().getWeight() + in.criticality().getWeight();
        if (in.customerImpact()) s += 2;
        s += Math.min(2, Math.max(0, in.affectedServices() - 1));
        return s;
    }

    boolean matches(ClassificationRule r, Input in) {
        if (r.getMinSeverity() != null && in.severity().getWeight() < r.getMinSeverity().getWeight()) return false;
        if (r.getMinCriticality() != null && in.criticality().getWeight() < r.getMinCriticality().getWeight()) return false;
        if (r.isCustomerImpactRequired() && !in.customerImpact()) return false;
        return in.affectedServices() >= r.getMinAffectedServices();
    }
}
