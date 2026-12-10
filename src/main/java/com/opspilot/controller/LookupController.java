package com.opspilot.controller;

import com.opspilot.dto.UserDtos.EngineerOption;
import com.opspilot.service.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Small read-only lists for filter dropdowns, available to every signed-in user. */
@RestController
@RequestMapping("/api/lookup")
public class LookupController {
    private final UserService users;

    public LookupController(UserService users) { this.users = users; }

    @GetMapping("/engineers")
    public List<EngineerOption> engineers() { return users.engineers(); }
}
