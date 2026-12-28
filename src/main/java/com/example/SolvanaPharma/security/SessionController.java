package com.example.SolvanaPharma.security;

import com.example.SolvanaPharma.user.Role;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SessionController {
    private final AccountAccess access;

    SessionController(AccountAccess access) {
        this.access = access;
    }

    @GetMapping("/api/me")
    AccountView currentAccount() {
        var account = access.currentAccount();
        return new AccountView(account.getIdUser(), account.getEmail(), account.getRole(),
                account.getSite() == null ? null : account.getSite().getIdSite(),
                account.getRegion() == null ? null : account.getRegion().getId(),
                account.getSupplier() == null ? null : account.getSupplier().getIdSupplier());
    }

    record AccountView(Integer id, String email, Role role, Integer siteId, Integer regionId, Integer supplierId) {
    }
}
