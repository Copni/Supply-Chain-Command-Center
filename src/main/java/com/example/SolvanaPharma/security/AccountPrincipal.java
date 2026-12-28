package com.example.SolvanaPharma.security;

import com.example.SolvanaPharma.user.Role;
import com.example.SolvanaPharma.user.User;
import org.springframework.security.core.authority.AuthorityUtils;

final class AccountPrincipal extends org.springframework.security.core.userdetails.User {
    private final Integer id;
    private final Role role;

    AccountPrincipal(User account, boolean enabled) {
        super(account.getEmail(), account.getPassword(), enabled, true, true, true,
                AuthorityUtils.createAuthorityList("ROLE_" + account.getRole().name()));
        this.id = account.getIdUser();
        this.role = account.getRole();
    }

    Integer id() {
        return id;
    }

    Role role() {
        return role;
    }
}
