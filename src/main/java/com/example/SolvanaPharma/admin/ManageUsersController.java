package com.example.SolvanaPharma.admin;

import com.example.SolvanaPharma.user.Role;
import com.example.SolvanaPharma.user.UserStatus;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import static com.example.SolvanaPharma.admin.ManageUsersService.*;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
class ManageUsersController {
    private final ManageUsersService users;

    ManageUsersController(ManageUsersService users) {
        this.users = users;
    }

    record Creation(Profile profile, String password) {
        @Override
        public String toString() {
            return "Creation[profile=" + profile + "]";
        }
    }

    record Modification(Profile profile, Long version) {
    }

    record StatusChange(Long version, String reason) {
    }

    @GetMapping
    Results search(@RequestParam(defaultValue = "") String q,
                   @RequestParam(required = false) Role role,
                   @RequestParam(required = false) UserStatus status,
                   @RequestParam(required = false) Integer siteId,
                   @RequestParam(required = false) Integer regionId,
                   @RequestParam(required = false) Integer supplierId,
                   @RequestParam(defaultValue = "0") int page) {
        return users.search(q, role, status, siteId, regionId, supplierId, page);
    }

    @GetMapping("/{id}")
    UserView detail(@PathVariable int id) {
        return users.detail(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    UserView create(@RequestBody Creation input) {
        return users.create(input.profile(), input.password());
    }

    @PutMapping("/{id}")
    UserView update(@PathVariable int id, @RequestBody Modification input) {
        return users.update(id, input.version(), input.profile());
    }

    @PostMapping("/{id}/deactivate")
    UserView deactivate(@PathVariable int id, @RequestBody StatusChange input) {
        return users.deactivate(id, input.version(), input.reason());
    }

    @PostMapping("/{id}/reactivate")
    UserView reactivate(@PathVariable int id, @RequestBody StatusChange input) {
        return users.reactivate(id, input.version());
    }
}
