package com.opspilot.service;

import com.opspilot.entity.ClassificationRule;
import com.opspilot.enums.Criticality;
import com.opspilot.enums.Priority;
import com.opspilot.enums.Severity;
import com.opspilot.service.PriorityClassificationEngine.Input;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PriorityClassificationEngineTest {

    private final PriorityClassificationEngine engine = new PriorityClassificationEngine();

    private static ClassificationRule rule(String name, Severity sev, Criticality crit, boolean impact, int services, Priority result) {
        ClassificationRule r = new ClassificationRule();
        r.setName(name);
        r.setMinSeverity(sev);
        r.setMinCriticality(crit);
        r.setCustomerImpactRequired(impact);
        r.setMinAffectedServices(services);
        r.setResultingPriority(result);
        return r;
    }

    @Test
    void scoreAddsSeverityCriticalityImpactAndExtraServices() {
        assertEquals(4 + 4 + 2 + 2, engine.score(new Input(Severity.CRITICAL, Criticality.CRITICAL, true, 3)));
        assertEquals(1 + 1, engine.score(new Input(Severity.LOW, Criticality.LOW, false, 1)));
    }

    @Test
    void extraServicesBonusIsCappedAtTwo() {
        assertEquals(2 + 2 + 2, engine.score(new Input(Severity.MEDIUM, Criticality.MEDIUM, false, 10)));
    }

    @Test
    void scoreThresholdsMapToPriorities() {
        assertEquals(Priority.P1, engine.classify(new Input(Severity.CRITICAL, Criticality.CRITICAL, true, 1), List.of()).priority());
        assertEquals(Priority.P2, engine.classify(new Input(Severity.HIGH, Criticality.CRITICAL, false, 1), List.of()).priority());
        assertEquals(Priority.P3, engine.classify(new Input(Severity.MEDIUM, Criticality.MEDIUM, true, 1), List.of()).priority());
        assertEquals(Priority.P4, engine.classify(new Input(Severity.LOW, Criticality.LOW, false, 1), List.of()).priority());
    }

    @Test
    void firstMatchingRuleWins() {
        var rules = List.of(
                rule("Critical outage", Severity.CRITICAL, Criticality.HIGH, true, 1, Priority.P1),
                rule("Anything high", Severity.HIGH, null, false, 1, Priority.P3));
        var result = engine.classify(new Input(Severity.CRITICAL, Criticality.CRITICAL, true, 1), rules);
        assertEquals(Priority.P1, result.priority());
        assertTrue(result.reason().contains("Critical outage"));
    }

    @Test
    void ruleIsSkippedWhenAConditionFails() {
        var rules = List.of(rule("Needs impact", Severity.LOW, null, true, 1, Priority.P1));
        var result = engine.classify(new Input(Severity.LOW, Criticality.LOW, false, 1), rules);
        assertEquals(Priority.P4, result.priority());
        assertTrue(result.reason().startsWith("Score"));
    }

    @Test
    void inactiveRulesAreIgnored() {
        ClassificationRule r = rule("Off", null, null, false, 1, Priority.P1);
        r.setActive(false);
        assertEquals(Priority.P4, engine.classify(new Input(Severity.LOW, Criticality.LOW, false, 1), List.of(r)).priority());
    }

    @Test
    void minAffectedServicesIsRespected() {
        var rules = List.of(rule("Wide blast radius", null, null, false, 3, Priority.P2));
        assertEquals(Priority.P4, engine.classify(new Input(Severity.LOW, Criticality.LOW, false, 2), rules).priority());
        assertEquals(Priority.P2, engine.classify(new Input(Severity.LOW, Criticality.LOW, false, 3), rules).priority());
    }
}
