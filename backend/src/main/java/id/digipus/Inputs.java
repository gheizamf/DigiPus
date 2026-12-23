package id.digipus;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class Inputs {
    private Inputs() {}

    static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    static String text(String value, int max, String label) {
        if (value == null || value.isBlank() || value.strip().length() > max) {
            throw bad(label + " wajib diisi dan maksimal " + max + " karakter.");
        }
        return value.strip();
    }

    static String optionalText(String value, int max, String label) {
        return value == null || value.isBlank() ? "" : text(value, max, label);
    }

    static int range(Integer value, int minimum, int maximum, String label) {
        if (value == null || value < minimum || value > maximum) {
            throw bad(label + " harus antara " + minimum + " dan " + maximum + ".");
        }
        return value;
    }

    static OffsetDateTime sqlTime(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    static Instant instant(ResultSet row, String column) throws SQLException {
        var value = row.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    static void updated(int count) {
        if (count == 0) throw missing();
    }
}
