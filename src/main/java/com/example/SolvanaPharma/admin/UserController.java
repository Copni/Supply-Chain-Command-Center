package com.example.SolvanaPharma.admin;

import com.example.SolvanaPharma.user.Role;
import com.example.SolvanaPharma.user.UserStatus;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

import static com.example.SolvanaPharma.admin.ManageUsersService.*;

@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasRole('ADMIN')")
class UserController {
    private final ManageUsersService users;

    UserController(ManageUsersService users) {
        this.users = users;
    }

    record Account(Integer id, String firstName, String lastName, String email, String phone,
                   Role role, UserStatus status, Integer siteId, String siteName, Integer regionId,
                   String regionName, Integer supplierId, String supplierName, LocalDateTime createdAt,
                   LocalDateTime lastLogin, long version) {
        Account(UserView view) {
            this(view.id(), view.profile().firstName(), view.profile().lastName(), view.profile().email(),
                    view.profile().phone(), view.profile().role(), view.status(), view.profile().siteId(),
                    view.siteName(), view.profile().regionId(), view.regionName(), view.profile().supplierId(),
                    view.supplierName(), view.creationDate(), view.lastLogin(), view.version());
        }
    }

    record Input(String firstName, String lastName, String email, String phone, Role role,
                 Integer siteId, Integer regionId, Integer supplierId, String initialPassword, Long version) {
        Profile profile() {
            return new Profile(firstName, lastName, email, phone, role, siteId, regionId, supplierId);
        }

        @Override
        public String toString() {
            return "Input[role=" + role + "]";
        }
    }

    record StatusChange(Long version, String reason) {
    }

    record Reset(String newPassword, Long version) {
        @Override
        public String toString() {
            return "Reset";
        }
    }

    @GetMapping
    List<Account> list(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Role role,
                       @RequestParam(required = false) UserStatus status) {
        return users.list(q, role, status).stream().map(Account::new).toList();
    }

    @GetMapping("/{id}")
    Account detail(@PathVariable int id) {
        return new Account(users.detail(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Account create(@RequestBody Input input) {
        return new Account(users.create(input.profile(), input.initialPassword()));
    }

    @PutMapping("/{id}")
    Account update(@PathVariable int id, @RequestBody Input input) {
        return new Account(users.update(id, input.version(), input.profile()));
    }

    @PostMapping("/{id}/deactivate")
    Account deactivate(@PathVariable int id, @RequestBody StatusChange input) {
        return new Account(users.deactivate(id, input.version(), input.reason()));
    }

    @PostMapping("/{id}/reactivate")
    Account reactivate(@PathVariable int id, @RequestBody StatusChange input) {
        return new Account(users.reactivate(id, input.version()));
    }

    @PostMapping("/{id}/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetPassword(@PathVariable int id, @RequestBody Reset input) {
        users.resetPassword(id, input.version(), input.newPassword());
    }
}
