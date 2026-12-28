package com.example.SolvanaPharma.security;

import com.example.SolvanaPharma.site.Site;
import com.example.SolvanaPharma.user.Role;
import com.example.SolvanaPharma.user.User;
import com.example.SolvanaPharma.user.UserRepository;
import com.example.SolvanaPharma.user.UserStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class AccountAccess {
    private final UserRepository users;

    public AccountAccess(UserRepository users) {
        this.users = users;
    }

    static boolean canSignIn(User user) {
        if (user.getStatus() != UserStatus.ACTIVE) {
            return false;
        }
        return switch (user.getRole()) {
            case ADMIN, QUALITY -> true;
            case PHARMACIST -> user.getSite() != null && Boolean.TRUE.equals(user.getSite().getActive());
            case REGIONAL_PLANNER -> user.getRegion() != null;
            case SUPPLIER, PARTNER -> user.getSupplier() != null;
        };
    }

    boolean hasCurrentSession(Authentication authentication) {
        return sessionAccount(authentication).isPresent();
    }

    public User currentAccount() {
        return sessionAccount(SecurityContextHolder.getContext().getAuthentication())
                .orElseThrow(() -> new AccessDeniedException("The session is no longer authorized"));
    }

    /**
     * Checks the scope of a site loaded by the calling service.
     * The caller still applies the role rules of its own operation.
     */
    public void requireSiteAccess(Site site) {
        User user = currentAccount();
        boolean allowed = site != null && site.getIdSite() != null && switch (user.getRole()) {
            case ADMIN, QUALITY -> true;
            case PHARMACIST -> site.getIdSite().equals(user.getSite().getIdSite());
            case REGIONAL_PLANNER -> site.getRegion() != null
                    && user.getRegion().getId().equals(site.getRegion().getId());
            case SUPPLIER, PARTNER -> false;
        };
        require(allowed);
    }

    public void requireRegionAccess(Integer regionId) {
        User user = currentAccount();
        boolean allowed = regionId != null && switch (user.getRole()) {
            case ADMIN, QUALITY -> true;
            case REGIONAL_PLANNER -> regionId.equals(user.getRegion().getId());
            case PHARMACIST, SUPPLIER, PARTNER -> false;
        };
        require(allowed);
    }

    public void requireSupplierAccess(Integer supplierId) {
        User user = currentAccount();
        boolean allowed = supplierId != null && switch (user.getRole()) {
            case ADMIN -> true;
            case SUPPLIER, PARTNER -> supplierId.equals(user.getSupplier().getIdSupplier());
            case REGIONAL_PLANNER, PHARMACIST, QUALITY -> false;
        };
        require(allowed);
    }

    @PreAuthorize("hasRole('QUALITY')")
    public void requireRecallAuthority() {
        require(currentAccount().getRole() == Role.QUALITY);
    }

    private Optional<User> sessionAccount(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof AccountPrincipal principal)) {
            return Optional.empty();
        }
        return users.findById(principal.id())
                .filter(account -> account.getRole() == principal.role())
                .filter(AccountAccess::canSignIn);
    }

    private void require(boolean allowed) {
        if (!allowed) {
            throw new AccessDeniedException("Access outside the account scope");
        }
    }
}
