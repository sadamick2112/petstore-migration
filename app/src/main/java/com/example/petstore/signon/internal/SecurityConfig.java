package com.example.petstore.signon.internal;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * The application's single {@link SecurityFilterChain} (design-spec §9). The scaffold permits all
 * requests and keeps CSRF on with the default session token repository ({@code X-CSRF-TOKEN}
 * header). T-SIGNON adds form login, the protected paths and sign-off.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    return http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
        .csrf(Customizer.withDefaults())
        .build();
  }
}
