package com.funwindo.config;

import com.funwindo.domain.entity.AdminUser;
import com.funwindo.repository.AdminUserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(AdminUserRepository adminUserRepository) {
        return username -> {
            AdminUser admin = adminUserRepository.findByUsernameAndActiveTrue(username)
                    .orElseThrow(() -> new UsernameNotFoundException("Admin user not found: " + username));
            return new User(
                    admin.getUsername(),
                    admin.getPasswordHash(),
                    List.of(new SimpleGrantedAuthority("ROLE_" + admin.getRole().name()))
            );
        };
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/admin/login", "/css/**", "/js/**", "/images/**").permitAll()
                        .requestMatchers("/admin/checkin/**")
                            .hasAnyRole("SUPER_ADMIN", "EVENT_MANAGER", "GATE_STAFF")
                        .requestMatchers("/admin/payments/**", "/admin/reports/**")
                            .hasAnyRole("SUPER_ADMIN", "FINANCE")
                        .requestMatchers("/admin/categories/**", "/admin/events/**", "/admin/organizers/**", "/admin/policies/**")
                            .hasAnyRole("SUPER_ADMIN", "EVENT_MANAGER")
                        .requestMatchers("/admin/bookings/**")
                            .hasAnyRole("SUPER_ADMIN", "EVENT_MANAGER", "SUPPORT", "FINANCE")
                        .requestMatchers("/admin/**")
                            .hasAnyRole("SUPER_ADMIN", "EVENT_MANAGER", "SUPPORT", "FINANCE", "GATE_STAFF")
                        .anyRequest().permitAll()
                )
                .csrf(csrf -> csrf
                        .ignoringRequestMatchers("/api/webhooks/**", "/api/analytics/**")
                )
                .formLogin(form -> form
                        .loginPage("/admin/login")
                        .loginProcessingUrl("/admin/login")
                        .defaultSuccessUrl("/admin", true)
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/admin/logout")
                        .logoutSuccessUrl("/admin/login?logout")
                        .permitAll()
                );
        return http.build();
    }
}
