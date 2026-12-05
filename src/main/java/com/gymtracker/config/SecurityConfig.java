package com.gymtracker.config;

import java.security.SecureRandom;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

/**
 * Single-user login. Set GYMTRACKER_PASSWORD (and optionally GYMTRACKER_USERNAME) to switch it on.
 * Without a password the app stays open, which is what you want on your own computer. On Render (RENDER is set)
 * or Fly.io (FLY_APP_NAME is set) the app refuses to start without a password, so it is never public by accident.
 */
@Configuration
public class SecurityConfig {

    private final String username;
    private final String password;
    private final String rememberMeKey;

    public SecurityConfig(
            @Value("${gymtracker.username:}") String username,
            @Value("${gymtracker.password:}") String password,
            @Value("${gymtracker.remember-me-key:}") String rememberMeKey,
            @Value("${FLY_APP_NAME:}") String flyApp,
            @Value("${RENDER:}") String render) {
        this.username = StringUtils.hasText(username) ? username.trim() : "me";
        this.password = password;
        if (!loginEnabled() && (StringUtils.hasText(flyApp) || StringUtils.hasText(render))) {
            throw new IllegalStateException("Refusing to start on a public host without a login. "
                    + "Set the GYMTRACKER_PASSWORD environment variable.");
        }
        // A fixed key keeps "remember me" cookies valid across restarts; derive one from the password if none is set.
        this.rememberMeKey = StringUtils.hasText(rememberMeKey)
                ? rememberMeKey
                : loginEnabled()
                        ? sha256(this.username + ":" + password)
                        : HexFormat.of().formatHex(new SecureRandom().generateSeed(16));
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of()
                    .formatHex(java.security.MessageDigest.getInstance("SHA-256")
                            .digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException missingAlgorithm) {
            throw new IllegalStateException(missingAlgorithm);
        }
    }

    public boolean loginEnabled() {
        return StringUtils.hasText(password);
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService users(PasswordEncoder encoder) {
        String effectivePassword =
                loginEnabled() ? password : HexFormat.of().formatHex(new SecureRandom().generateSeed(24));
        return new InMemoryUserDetailsManager(User.withUsername(username)
                .password(encoder.encode(effectivePassword))
                .roles("USER")
                .build());
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, UserDetailsService users) throws Exception {
        if (!loginEnabled()) {
            http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                    .csrf(csrf -> csrf.disable());
            return http.build();
        }
        http.authorizeHttpRequests(
                        requests -> requests.requestMatchers("/login", "/health", "/css/**", "/js/**", "/error")
                                .permitAll()
                                .anyRequest()
                                .authenticated())
                .formLogin(form ->
                        form.loginPage("/login").defaultSuccessUrl("/", false).permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/login?logout").deleteCookies("JSESSIONID", "remember-me"))
                .rememberMe(rememberMe ->
                        rememberMe.key(rememberMeKey).userDetailsService(users).tokenValiditySeconds(60 * 60 * 24 * 30))
                .headers(Customizer.withDefaults());
        return http.build();
    }
}
