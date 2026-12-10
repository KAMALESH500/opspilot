package com.opspilot.controller;

import com.opspilot.dto.RuleDtos.RuleDto;
import com.opspilot.dto.RuleDtos.RuleRequest;
import com.opspilot.service.ClassificationRuleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Admin-only configuration of the priority classification rules. */
@RestController
@RequestMapping("/api/classification-rules")
@PreAuthorize("hasRole('ADMIN')")
public class RuleController {
    private final ClassificationRuleService rules;

    public RuleController(ClassificationRuleService rules) { this.rules = rules; }

    @GetMapping
    public List<RuleDto> list() { return rules.list(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RuleDto create(@Valid @RequestBody RuleRequest request) { return rules.create(request); }

    @PutMapping("/{id}")
    public RuleDto update(@PathVariable Long id, @Valid @RequestBody RuleRequest request) { return rules.update(id, request); }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { rules.delete(id); }
}
