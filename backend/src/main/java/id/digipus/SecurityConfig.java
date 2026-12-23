package id.digipus;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(registry -> registry
            .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
            .requestMatchers(HttpMethod.GET, "/api/session/csrf", "/api/books", "/api/books/*", "/api/books/*/cover").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/books/*/reviews").permitAll()
            .requestMatchers(HttpMethod.POST, "/api/session/login", "/api/accounts/register", "/api/accounts/verify").permitAll()
            .requestMatchers("/api/member/**", "/api/books/*/reader/**", "/api/books/*/reader").hasRole("MEMBER")
            .requestMatchers(HttpMethod.GET, "/api/session/me").authenticated()
            .requestMatchers(HttpMethod.POST, "/api/session/logout").authenticated()
            .requestMatchers("/api/staff/**").hasRole("STAFF")
            .anyRequest().denyAll()
        ).formLogin(login -> login
            .loginPage("/api/session/login")
            .loginProcessingUrl("/api/session/login")
            .successHandler((request, response, authentication) ->
                response.setStatus(HttpServletResponse.SC_NO_CONTENT))
            .failureHandler((request, response, exception) ->
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED))
        ).logout(logout -> logout
            .logoutUrl("/api/session/logout")
            .invalidateHttpSession(true)
            .deleteCookies("DIGIPUS_SESSION")
            .logoutSuccessHandler((request, response, authentication) ->
                response.setStatus(HttpServletResponse.SC_NO_CONTENT))
        ).exceptionHandling(errors -> errors
            .authenticationEntryPoint((request, response, exception) ->
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED))
            .accessDeniedHandler((request, response, exception) ->
                response.setStatus(HttpServletResponse.SC_FORBIDDEN))
        );

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService users(JdbcClient jdbc) {
        return username -> jdbc.sql("""
            SELECT email, password_hash, role, email_verified
            FROM app_users
            WHERE email = :email
            """)
            .param("email", username.trim().toLowerCase(Locale.ROOT))
            .query((row, index) -> User.withUsername(row.getString("email"))
                .password(row.getString("password_hash"))
                .roles(row.getString("role"))
                .disabled(!row.getBoolean("email_verified"))
                .build())
            .optional()
            .orElseThrow(() -> new UsernameNotFoundException("Account not found"));
    }
}
