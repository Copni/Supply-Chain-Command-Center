package com.example.SolvanaPharma.admin;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasRole('ADMIN')")
class ManageUsersPage {
    @GetMapping(value = "/admin/users", produces = MediaType.TEXT_HTML_VALUE)
    ClassPathResource page() {
        return new ClassPathResource("admin/users.html");
    }
}
