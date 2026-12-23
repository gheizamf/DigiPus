package id.digipus;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import static id.digipus.Inputs.*;

@RestController
class DemoRegistrationController {
    private static final Pattern EMAIL_LOCAL = Pattern.compile(
        "[a-z0-9!#$%&'*+/=?^_`{|}~-]+(?:\\.[a-z0-9!#$%&'*+/=?^_`{|}~-]+)*");
    private static final String DNS_LABEL = "[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?";
    private static final Pattern EMAIL_DOMAIN = Pattern.compile(DNS_LABEL + "(?:\\." + DNS_LABEL + ")+");

    private final JdbcClient jdbc;
    private final PasswordEncoder encoder;
    private final ObjectProvider<JavaMailSender> mail;
    private final String from;
    private final URI publicOrigin;

    DemoRegistrationController(JdbcClient jdbc, PasswordEncoder encoder, ObjectProvider<JavaMailSender> mail,
                               @Value("${digipus.mail.from:}") String from,
                               @Value("${digipus.public-origin:http://localhost:5173}") URI publicOrigin) {
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.mail = mail;
        this.from = from.strip();
        this.publicOrigin = publicOrigin;
    }

    @Transactional
    @PostMapping("/api/accounts/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void register(@RequestBody Registration input) {
        String email = text(input.email(), 254, "Email").toLowerCase(Locale.ROOT);
        int at = email.indexOf('@');
        if (at <= 0 || at > 64 || !EMAIL_LOCAL.matcher(email.substring(0, at)).matches()
                || !EMAIL_DOMAIN.matcher(email.substring(at + 1)).matches()) {
            throw bad("Masukkan alamat email yang valid, misalnya nama@gmail.com.");
        }

        JavaMailSender sender = mail.getIfAvailable();
        if (sender == null || from.isEmpty()) throw smtpUnavailable();
        UUID token = UUID.randomUUID();
        int queued = jdbc.sql("""
            INSERT INTO member_registration(email, token, expires_at)
            SELECT :email, :token, now() + interval '30 minutes'
            WHERE NOT EXISTS (
                SELECT 1 FROM app_users WHERE email=:email AND (email_verified OR role <> 'MEMBER')
            )
            ON CONFLICT (email) DO UPDATE SET token=excluded.token, sent_at=now(), expires_at=excluded.expires_at
            WHERE member_registration.sent_at <= now() - interval '1 minute'
            """).param("email", email).param("token", token).update();
        if (queued == 0) return;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("Verifikasi email DigiPus");
        URI link = publicOrigin.resolve("/verifikasi-email#token=" + token);
        message.setText("Buka tautan berikut untuk memverifikasi email dan membuat kata sandi DigiPus. "
            + "Tautan berlaku 30 menit.\n\n" + link
            + "\n\nAbaikan email ini jika kamu tidak meminta pendaftaran.");
        try {
            sender.send(message);
        } catch (MailException ex) {
            throw smtpUnavailable();
        }
    }

    @Transactional
    @PostMapping("/api/accounts/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verify(@RequestBody Verification input) {
        String name = text(input.name(), 120, "Nama");
        String password = input.password();
        if (password == null || password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw bad("Gunakan kata sandi minimal 8 karakter dan maksimal 72 byte.");
        }
        if (input.token() == null) throw bad("Buka tautan verifikasi dari email DigiPus.");
        String email = jdbc.sql("""
            DELETE FROM member_registration WHERE token=:token AND expires_at > now() RETURNING email
            """).param("token", input.token()).query(String.class).optional()
            .orElseThrow(() -> bad("Tautan sudah dipakai atau kedaluwarsa. Minta tautan baru dari halaman Daftar."));
        int changed = jdbc.sql("""
            INSERT INTO app_users(email,display_name,password_hash,role,email_verified)
            VALUES (:email,:name,:hash,'MEMBER',true)
            ON CONFLICT (email) DO UPDATE
            SET display_name=excluded.display_name, password_hash=excluded.password_hash, email_verified=true
            WHERE app_users.role='MEMBER' AND NOT app_users.email_verified
            """).param("email", email).param("name", name).param("hash", encoder.encode(password)).update();
        if (changed == 0) throw conflict("Akun sudah terdaftar. Silakan masuk.");
    }

    private static ResponseStatusException smtpUnavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Email belum dapat dikirim.");
    }

    record Registration(String email) {}
    record Verification(UUID token, String name, String password) {}
}
