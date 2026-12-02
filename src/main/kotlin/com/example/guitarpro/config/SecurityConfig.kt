package com.example.guitarpro.config

import com.example.guitarpro.service.MAX_PASSWORD_BYTES
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain

@Configuration
class SecurityConfig {
    @Bean
    fun passwordEncoder(): PasswordEncoder = object : BCryptPasswordEncoder() {
        override fun matches(rawPassword: CharSequence, encodedPassword: String): Boolean =
            rawPassword.toString().toByteArray(Charsets.UTF_8).size <= MAX_PASSWORD_BYTES &&
                super.matches(rawPassword, encodedPassword)
    }

    @Bean
    fun security(http: HttpSecurity): SecurityFilterChain {
        http
            .exceptionHandling { errors ->
                errors.authenticationEntryPoint { _, response, _ ->
                    response.status = HttpServletResponse.SC_UNAUTHORIZED
                }
            }
            .authorizeHttpRequests { requests ->
                requests
                    .requestMatchers(HttpMethod.GET, "/api/auth/csrf", "/api/tabs", "/api/tabs/{id}", "/api/tabs/{id}/download").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                    .requestMatchers("/error", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                    .anyRequest().authenticated()
            }
            .requestCache { it.disable() }
            .formLogin { login ->
                login.loginProcessingUrl("/api/auth/login").usernameParameter("login")
                    .successHandler { _, response, _ -> response.status = HttpServletResponse.SC_NO_CONTENT }
                    .failureHandler { _, response, _ -> response.status = HttpServletResponse.SC_UNAUTHORIZED }
                    .permitAll()
            }
            .logout { logout ->
                logout.logoutUrl("/api/auth/logout").deleteCookies("TABONLINE_SESSION")
                    .logoutSuccessHandler { _, response, _ -> response.status = HttpServletResponse.SC_NO_CONTENT }
            }
        return http.build()
    }
}
