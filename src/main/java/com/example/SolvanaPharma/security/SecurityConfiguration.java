package com.example.SolvanaPharma.security;

import com.example.SolvanaPharma.user.UserRepository;
import com.example.SolvanaPharma.user.UserStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableWebSecurity
@EnableMethodSecurity
class SecurityConfiguration {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService accountDetails(UserRepository users) {
        return email -> users.findByEmail(email.strip())
                .or(() -> users.findByEmail(email.strip().toLowerCase(java.util.Locale.ROOT)))
                .map(account -> new AccountPrincipal(account, AccountAccess.canSignIn(account)))
                .orElseThrow(() -> new UsernameNotFoundException("Account not found"));
    }

    @Bean
    SecurityFilterChain applicationSecurity(HttpSecurity http, UserRepository users, AccountAccess access) throws Exception {
        var afterLogin = new SavedRequestAwareAuthenticationSuccessHandler();
        afterLogin.setDefaultTargetUrl("/api/me");
        return http
                .authorizeHttpRequests(requests -> requests
                        .anyRequest().access((authentication, request) ->
                                new AuthorizationDecision(access.hasCurrentSession(authentication.get()))))
                .formLogin(login -> login
                        .usernameParameter("email")
                        .successHandler((request, response, authentication) -> {
                            var principal = (AccountPrincipal) authentication.getPrincipal();
                            users.updateLastLogin(principal.id(), LocalDateTime.now(ZoneOffset.UTC), UserStatus.ACTIVE);
                            afterLogin.onAuthenticationSuccess(request, response, authentication);
                        })
                        .permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/login?logout").permitAll())
                .build();
    }
}
