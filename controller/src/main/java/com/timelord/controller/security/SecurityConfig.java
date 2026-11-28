package com.timelord.controller.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.core.userdetails.User;

/**
 * Sign-in is required for the dashboard, the admin REST API and the live-update socket. What
 * stays open is what agents and probes use: {@code /api/v1/agents/**}, {@code /api/v1/system/info},
 * health and static assets. Browsers use a form login and session; scripts may use HTTP Basic.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(AppUserRepository users) {
        return username -> users.findByUsername(username)
                .map(u -> User.withUsername(u.getUsername())
                        // A pending registration has no password and can never match one.
                        .password(u.getPasswordHash() == null ? "{noop}" : u.getPasswordHash())
                        .disabled(!u.isEnabled() || u.isPending() || u.getPasswordHash() == null)
                        .roles(u.isAdmin() ? "ADMIN" : "USER")
                        .build())
                .orElseThrow(() -> new org.springframework.security.core.userdetails.UsernameNotFoundException(username));
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, PasswordChangeFilter passwordChangeFilter) throws Exception {
        RequestMatcher api = new AntPathRequestMatcher("/api/**");
        RequestMatcher agentApi = new AntPathRequestMatcher("/api/v1/agents/**");
        RequestMatcher basicAuth = request -> {
            String header = request.getHeader("Authorization");
            return header != null && header.regionMatches(true, 0, "Basic ", 0, 6);
        };

        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/agents/**", "/api/v1/system/info").permitAll()
                        .requestMatchers("/actuator/health/**", "/actuator/health").permitAll()
                        .requestMatchers("/users/**").hasRole("ADMIN")
                        .requestMatchers("/login", "/register", "/error", "/css/**", "/webjars/**",
                                "/favicon.ico", "/favicon.svg").permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .defaultSuccessUrl("/", false))
                .logout(logout -> logout.logoutSuccessUrl("/login?logout"))
                .httpBasic(Customizer.withDefaults())
                .exceptionHandling(ex -> ex
                        // Scripts get a 401; browsers get sent to the login page.
                        .defaultAuthenticationEntryPointFor(
                                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), api)
                        .defaultAuthenticationEntryPointFor(
                                new LoginUrlAuthenticationEntryPoint("/login"), request -> true))
                // CSRF protects cookie-session form posts. Agents and Basic-auth scripts carry no
                // ambient credentials a third-party page could ride on, so they are exempt.
                .csrf(csrf -> csrf.ignoringRequestMatchers(agentApi, basicAuth))
                .addFilterAfter(passwordChangeFilter, AuthorizationFilter.class);
        return http.build();
    }
}
