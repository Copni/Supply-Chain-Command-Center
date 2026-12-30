package com.example.SolvanaPharma.admin;

import com.example.SolvanaPharma.audit.AuditLog;
import com.example.SolvanaPharma.common.*;
import com.example.SolvanaPharma.common.ApiError.FieldError;
import com.example.SolvanaPharma.security.AccountAccess;
import com.example.SolvanaPharma.site.Region;
import com.example.SolvanaPharma.site.RegionRepository;
import com.example.SolvanaPharma.site.Site;
import com.example.SolvanaPharma.site.SiteRepository;
import com.example.SolvanaPharma.supplier.Supplier;
import com.example.SolvanaPharma.supplier.SupplierRepository;
import com.example.SolvanaPharma.user.*;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
@Transactional(readOnly = true)
class ManageUsersService {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+$");

    private final UserRepository users;
    private final SiteRepository sites;
    private final RegionRepository regions;
    private final SupplierRepository suppliers;
    private final AccountAccess access;
    private final PasswordEncoder passwords;
    private final EntityManager entityManager;

    ManageUsersService(UserRepository users, SiteRepository sites, RegionRepository regions,
                       SupplierRepository suppliers, AccountAccess access, PasswordEncoder passwords,
                       EntityManager entityManager) {
        this.users = users;
        this.sites = sites;
        this.regions = regions;
        this.suppliers = suppliers;
        this.access = access;
        this.passwords = passwords;
        this.entityManager = entityManager;
    }

    record Profile(String firstName, String lastName, String email, String phone, Role role,
                   Integer siteId, Integer regionId, Integer supplierId) {
        Profile(User user) {
            this(user.getFirstName(), user.getLastName(), user.getEmail(), user.getPhone(), user.getRole(),
                    user.getSite() == null ? null : user.getSite().getIdSite(),
                    user.getRegion() == null ? null : user.getRegion().getId(),
                    user.getSupplier() == null ? null : user.getSupplier().getIdSupplier());
        }

        String assignment() {
            return role + " site=" + siteId + " region=" + regionId + " supplier=" + supplierId;
        }
    }

    record UserView(Integer id, Profile profile, UserStatus status, long version,
                    LocalDateTime creationDate, LocalDateTime lastLogin,
                    String siteName, String regionName, String supplierName) {
        UserView(User user) {
            this(user.getIdUser(), new Profile(user), user.getStatus(), user.getVersion(),
                    user.getCreationDate(), user.getLastLogin(),
                    user.getSite() == null ? null : user.getSite().getName(),
                    user.getRegion() == null ? null : user.getRegion().getName(),
                    user.getSupplier() == null ? null : user.getSupplier().getName());
        }
    }

    record Results(List<UserView> items, boolean hasNext) {
    }

    List<UserView> list(String q, Role role, UserStatus status) {
        return users.search(q.strip(), role, status, null, null, null, Pageable.unpaged())
                .map(UserView::new).getContent();
    }

    Results search(String q, Role role, UserStatus status, Integer siteId, Integer regionId,
                   Integer supplierId, int page) {
        require(page >= 0 && page <= Integer.MAX_VALUE / 20, "page", "Invalid page.");
        var result = users.search(q.strip(), role, status, siteId, regionId, supplierId, PageRequest.of(page, 20));
        return new Results(result.map(UserView::new).getContent(), result.hasNext());
    }

    UserView detail(int id) {
        return new UserView(find(id));
    }

    private User find(int id) {
        return users.findById(id).orElseThrow(() ->
                new NotFoundException("User not found."));
    }

    private User forUpdate(int id, Long version) {
        User user = find(id);
        require(version != null, "version", "Reload this account before saving.");
        if (user.getVersion() != version) {
            throw new ConflictException("STALE_USER", "This account changed. Reload it before saving.");
        }
        return user;
    }

    @Transactional
    UserView create(Profile profile, String password) {
        User user = new User();
        applyProfile(user, profile);
        user.setPassword(encode(password, "initialPassword"));
        user.setStatus(UserStatus.ACTIVE);
        persist(user);
        audit(access.currentAccount(), user, "USER_CREATED", user.getEmail() + " " + new Profile(user).assignment());
        return new UserView(user);
    }

    @Transactional
    UserView update(int id, Long version, Profile profile) {
        User author = access.currentAccount();
        User user = forUpdate(id, version);
        Profile before = new Profile(user);
        require(profile != null, "profile", "Enter the account details.");
        if (profile.role() != Role.ADMIN) {
            protectLastAdmin(user);
        }
        applyProfile(user, profile);
        Profile after = new Profile(user);
        if (!before.equals(after)) {
            persist(user);
            List<String> changes = new ArrayList<>();
            compare(changes, "firstName", before.firstName(), after.firstName());
            compare(changes, "lastName", before.lastName(), after.lastName());
            compare(changes, "email", before.email(), after.email());
            compare(changes, "phone", before.phone(), after.phone());
            compare(changes, "assignment", before.assignment(), after.assignment());
            String details = String.join(", ", changes);
            if (details.length() <= 500) {
                audit(author, user, "USER_MODIFIED", details);
            } else {
                changes.forEach(change -> audit(author, user, "USER_MODIFIED", change));
            }
        }
        return new UserView(user);
    }

    private static void compare(List<String> changes, String field, String before, String after) {
        if (!Objects.equals(before, after)) {
            changes.add(field + "=" + before + " -> " + after);
        }
    }

    private void persist(User user) {
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException duplicate) {
            throw new ConflictException("EMAIL_TAKEN", "This email is already in use.");
        } catch (OptimisticLockingFailureException stale) {
            throw new ConflictException("STALE_USER", "This account changed. Reload it before saving.");
        }
    }

    private String encode(String password, String field) {
        require(password != null && !password.isBlank() && password.length() >= 12,
                field, "Use at least 12 characters.");
        require(password.getBytes(StandardCharsets.UTF_8).length <= 72,
                field, "The password exceeds the 72-byte BCrypt limit.");
        return passwords.encode(password);
    }

    @Transactional
    void resetPassword(int id, Long version, String password) {
        User user = version == null ? find(id) : forUpdate(id, version);
        if (user.getStatus() == UserStatus.INACTIVE) {
            throw new BusinessRuleException("INACTIVE_USER", "Reactivate the account before resetting its password.");
        }
        User author = access.currentAccount();
        user.setPassword(encode(password, "newPassword"));
        persist(user);
        audit(author, user, "PASSWORD_RESET", "Password reset by administrator.");
    }

    @Transactional
    UserView deactivate(int id, Long version, String reason) {
        User user = forUpdate(id, version);
        require(user.getStatus() == UserStatus.ACTIVE, "status", "Only active accounts can be deactivated.");
        if (access.currentAccount().getIdUser() == id) {
            throw new BusinessRuleException("SELF_DEACTIVATION", "You cannot deactivate your own account.");
        }
        require(reason != null && !reason.isBlank() && reason.length() <= 450, "reason", "Enter a reason of up to 450 characters.");
        protectLastAdmin(user);
        user.setStatus(UserStatus.INACTIVE);
        persist(user);
        audit(access.currentAccount(), user, "USER_DEACTIVATED", "ACTIVE -> INACTIVE : " + reason.strip());
        return new UserView(user);
    }

    @Transactional
    UserView reactivate(int id, Long version) {
        User user = forUpdate(id, version);
        UserStatus previous = user.getStatus();
        require(previous != UserStatus.ACTIVE, "status", "The account is already active.");
        assign(user, new Profile(user));
        user.setStatus(UserStatus.ACTIVE);
        persist(user);
        audit(access.currentAccount(), user, "USER_REACTIVATED", previous + " -> ACTIVE");
        return new UserView(user);
    }

    private void protectLastAdmin(User user) {
        if (user.getRole() == Role.ADMIN && user.getStatus() == UserStatus.ACTIVE) {
            var admins = users.lockActiveAdmins();
            if (admins.size() <= 1 || !admins.contains(access.currentAccount().getIdUser())) {
                throw new BusinessRuleException("LAST_ADMIN", "At least one active administrator must remain.");
            }
        }
    }

    private void applyProfile(User user, Profile input) {
        require(input != null, "profile", "Enter the account details.");
        String first = requiredText(input.firstName(), 50, "firstName", "Enter a first name of up to 50 characters.");
        String last = requiredText(input.lastName(), 50, "lastName", "Enter a last name of up to 50 characters.");
        String email = requiredText(input.email(), 120, "email", "Enter an email address.").toLowerCase(Locale.ROOT);
        require(EMAIL.matcher(email).matches(), "email", "Enter a valid email address.");
        require(input.phone() == null || input.phone().length() <= 20, "phone", "Use at most 20 characters.");
        for (User existing : users.matchingEmail(email)) {
            if (!existing.getIdUser().equals(user.getIdUser())) {
                String message = existing.getStatus() == UserStatus.INACTIVE
                        ? "This email is already in use. You can reactivate the existing account."
                        : "This email is already in use.";
                throw new ConflictException("EMAIL_TAKEN", message);
            }
        }
        assign(user, input);
        user.setFirstName(first);
        user.setLastName(last);
        user.setEmail(email);
        user.setPhone(input.phone() == null || input.phone().isBlank() ? null : input.phone().strip());
    }

    private void assign(User user, Profile input) {
        require(input.role() != null, "role", "Choose a role.");
        Site site = input.siteId() == null ? null : sites.findById(input.siteId())
                .orElseThrow(() -> invalid("siteId", "Unknown site."));
        Region region = input.regionId() == null ? null : regions.findById(input.regionId())
                .orElseThrow(() -> invalid("regionId", "Unknown region."));
        Supplier supplier = input.supplierId() == null ? null : suppliers.findById(input.supplierId())
                .orElseThrow(() -> invalid("supplierId", "Unknown supplier."));
        boolean valid = switch (input.role()) {
            case ADMIN, QUALITY -> site == null && region == null && supplier == null;
            case PHARMACIST -> site != null && Boolean.TRUE.equals(site.getActive()) && region == null && supplier == null;
            case REGIONAL_PLANNER -> region != null && supplier == null && (site == null
                    || site.getRegion() != null && site.getRegion().getId().equals(region.getId()));
            case SUPPLIER, PARTNER -> supplier != null && site == null && region == null;
        };
        require(valid, "role", "Choose a valid site, region or company for this role.");
        user.setRole(input.role());
        user.setSite(site);
        user.setRegion(region);
        user.setSupplier(supplier);
    }

    private void audit(User author, User user, String action, String details) {
        entityManager.persist(AuditLog.record(author, action, user, details));
    }

    private static String requiredText(String value, int length, String field, String message) {
        require(value != null && !value.isBlank() && value.strip().length() <= length, field, message);
        return value.strip();
    }

    private static ValidationException invalid(String field, String message) {
        return new ValidationException(List.of(new FieldError(field, message)));
    }

    private static void require(boolean valid, String field, String message) {
        if (!valid) {
            throw invalid(field, message);
        }
    }
}
