package fr.ece.autoloc.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public UserDetailsService userDetailsService(
            SecurityProperties securityProperties,
            PasswordEncoder passwordEncoder,
            Environment environment
    ) {
        boolean isDev = Arrays.asList(environment.getActiveProfiles()).contains("dev");

        String managerPassword = resolvePassword(
                securityProperties.getManagerUsername(),
                securityProperties.getManagerPassword(),
                isDev
        );
        String agentPassword = resolvePassword(
                securityProperties.getAgentUsername(),
                securityProperties.getAgentPassword(),
                isDev
        );
        String studentPassword = resolvePassword(
                securityProperties.getUserUsername(),
                securityProperties.getUserPassword(),
                isDev
        );
        String adminPassword = resolvePassword(
                securityProperties.getAdminUsername(),
                securityProperties.getAdminPassword(),
                isDev
        );

        UserDetails manager = User.builder()
                .username(securityProperties.getManagerUsername())
                .password(passwordEncoder.encode(managerPassword))
                .roles("MANAGER", "AGENT")
                .build();

        UserDetails agent = User.builder()
                .username(securityProperties.getAgentUsername())
                .password(passwordEncoder.encode(agentPassword))
                .roles("AGENT")
                .build();

        UserDetails student = User.builder()
                .username(securityProperties.getUserUsername())
                .password(passwordEncoder.encode(studentPassword))
                .roles("USER")
                .build();

        UserDetails admin = User.builder()
                .username(securityProperties.getAdminUsername())
                .password(passwordEncoder.encode(adminPassword))
                .roles("ADMIN")
                .build();

        return new InMemoryUserDetailsManager(manager, agent, student, admin);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            CorsConfigurationSource corsConfigurationSource
    ) throws Exception {
        // Stateless API authenticated per-request via HTTP Basic; no session cookies are used.
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
                        .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                        .referrerPolicy(ref -> ref.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .contentTypeOptions(Customizer.withDefaults())
                )
                .httpBasic(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/prometheus").permitAll()
                        .requestMatchers("/api/public/**").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/vehicules/**").hasAnyRole("AGENT", "MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/vehicules/**").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.PUT, "/api/vehicules/**").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.DELETE, "/api/vehicules/**").hasRole("MANAGER")
                        .requestMatchers("/api/**").hasAnyRole("USER", "ADMIN", "AGENT", "MANAGER")
                        .anyRequest().authenticated()
                )
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(SecurityProperties securityProperties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(securityProperties.getCors().getAllowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setAllowCredentials(false);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    private String resolvePassword(String username, String configuredPassword, boolean isDev) {
        if (configuredPassword != null && !configuredPassword.isBlank()) {
            return configuredPassword;
        }
        byte[] bytes = new byte[18];
        SECURE_RANDOM.nextBytes(bytes);
        String generated = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        if (isDev) {
            log.info("Generated ephemeral dev password for '{}': {}", username, generated);
        } else {
            log.warn("No password configured for '{}'; generated ephemeral random password for this run", username);
        }
        return generated;
    }
}
