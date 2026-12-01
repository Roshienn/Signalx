
package com.signalx.gateway.config;

import java.util.Base64;

import jakarta.servlet.DispatcherType;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
            .csrf(AbstractHttpConfigurer::disable)

            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            .authorizeHttpRequests(authorize -> authorize
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()

                // Health endpoint is publicly accessible
                .requestMatchers("/actuator/health").permitAll()

                // Incident and Alert APIs require JWT authentication
                .requestMatchers("/api/incidents/**", "/api/alerts/**").authenticated()

                // Deny all other endpoints
                .anyRequest().denyAll()
            )

            // Enable JWT authentication
            .oauth2ResourceServer(resourceServer ->
                resourceServer.jwt(Customizer.withDefaults()))

            .build();
    }

    @Bean
    JwtDecoder jwtDecoder(
            @Value("${signalx.security.jwt.secret}") String encodedSecret) {

        // Decode the Base64 secret
        byte[] secret = Base64.getDecoder().decode(encodedSecret);

        // Ensure the secret is at least 256 bits (32 bytes)
        if (secret.length < 32) {
            throw new IllegalArgumentException(
                "JWT secret must decode to at least 32 bytes for HS256");
        }

        // Configure JWT signature validation using HMAC-SHA256
        return NimbusJwtDecoder.withSecretKey(
                new SecretKeySpec(secret, "HmacSHA256"))
            .macAlgorithm(MacAlgorithm.HS256)
            .build();
    }
}
