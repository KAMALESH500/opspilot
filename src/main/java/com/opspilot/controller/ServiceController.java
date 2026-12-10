package com.opspilot.controller;

import com.opspilot.dto.ServiceDtos.ServiceDto;
import com.opspilot.dto.ServiceDtos.ServiceRequest;
import com.opspilot.service.ServiceCatalogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/services")
public class ServiceController {
    private final ServiceCatalogService catalog;

    public ServiceController(ServiceCatalogService catalog) { this.catalog = catalog; }

    @GetMapping
    public List<ServiceDto> list() { return catalog.list(); }

    @GetMapping("/{id}")
    public ServiceDto get(@PathVariable Long id) { return catalog.get(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public ServiceDto create(@Valid @RequestBody ServiceRequest request) { return catalog.create(request); }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ServiceDto update(@PathVariable Long id, @Valid @RequestBody ServiceRequest request) { return catalog.update(id, request); }
}
