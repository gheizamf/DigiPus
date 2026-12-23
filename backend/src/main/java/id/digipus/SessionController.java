package id.digipus;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class SessionController {
    private final JdbcClient jdbc;

    SessionController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/session/csrf")
    CsrfResponse csrf(CsrfToken token, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    @GetMapping({"/api/session/me", "/api/staff/session/me"})
    Profile me(Authentication authentication, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return jdbc.sql("""
            SELECT email, display_name, role, email_verified
            FROM app_users WHERE email = :email
            """)
            .param("email", authentication.getName())
            .query((row, index) -> new Profile(
                row.getString("email"), row.getString("display_name"),
                row.getString("role"), row.getBoolean("email_verified")
            ))
            .optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    record CsrfResponse(String headerName, String token) {}
    record Profile(String email, String name, String role, boolean verified) {}
}
