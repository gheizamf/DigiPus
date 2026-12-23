package id.digipus;

import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
@Profile("demo")
class DemoAccountSetup {

    @Bean
    ApplicationRunner createDemoAccounts(
        JdbcClient jdbc,
        TransactionTemplate transaction,
        PasswordEncoder encoder,
        @Value("${digipus.demo.member-password}") String memberPassword,
        @Value("${digipus.demo.staff-password}") String staffPassword
    ) {
        return args -> {
            validate(memberPassword);
            validate(staffPassword);

            if (memberPassword.equals(staffPassword)) {
                throw new IllegalStateException("Kata sandi uji anggota dan petugas harus berbeda.");
            }

            transaction.executeWithoutResult(status -> {
                insert(jdbc, encoder, "anggota@kampus.example", "Anggota DigiPus", "MEMBER", memberPassword);
                insert(jdbc, encoder, "petugas@kampus.example", "Petugas DigiPus", "STAFF", staffPassword);
            });
        };
    }

    private void validate(String password) {
        if (password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Isi kata sandi demo dengan minimal 8 karakter dan maksimal 72 byte.");
        }
    }

    private void insert(JdbcClient jdbc, PasswordEncoder encoder, String email, String name, String role, String password) {
        if (jdbc.sql("SELECT 1 FROM app_users WHERE email = :email")
            .param("email", email).query(Integer.class).optional().isPresent()) {
            return;
        }

        jdbc.sql("""
            INSERT INTO app_users (email, display_name, password_hash, role, email_verified)
            VALUES (:email, :name, :password, :role, true)
            ON CONFLICT (email) DO NOTHING
            """)
            .param("email", email)
            .param("name", name)
            .param("password", encoder.encode(password))
            .param("role", role)
            .update();
    }
}
