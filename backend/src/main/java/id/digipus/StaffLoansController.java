package id.digipus;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static id.digipus.Inputs.*;

@RestController
class StaffLoansController {
    private static final int PAGE_SIZE = 10;
    private static final String FILTER = """
        FROM loans l JOIN books b ON b.id=l.book_id JOIN app_users u ON u.email=l.member_id
        WHERE (:q = '' OR strpos(lower(concat_ws(' ', b.title, u.display_name)), :q) > 0)
          AND (:status = '' OR :status = CASE
               WHEN l.returned_at IS NOT NULL THEN 'RETURNED'
               WHEN l.due_at <= :now THEN 'EXPIRED' ELSE 'ACTIVE' END)
        """;

    private final JdbcClient jdbc;

    StaffLoansController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/staff/loans")
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    Page loans(@RequestParam(name="q", defaultValue="") String q,
               @RequestParam(name="status", defaultValue="") String status,
               @RequestParam(name="page", defaultValue="0") int page) {
        if (page < 0 || page > 10_000) throw bad("Halaman tidak valid.");
        if (!Set.of("", "ACTIVE", "RETURNED", "EXPIRED").contains(status)) throw bad("Status pinjaman tidak valid.");
        String search = optionalText(q, 120, "Pencarian").toLowerCase(Locale.ROOT);
        var now = sqlTime(Instant.now());

        long total = jdbc.sql("SELECT count(*) " + FILTER)
            .param("q", search).param("status", status).param("now", now)
            .query(Long.class).single();
        var items = jdbc.sql("""
            SELECT l.id, b.title, u.display_name, l.started_at, l.due_at,
                   CASE WHEN l.returned_at IS NOT NULL THEN 'RETURNED'
                        WHEN l.due_at <= :now THEN 'EXPIRED' ELSE 'ACTIVE' END AS status
            """ + FILTER + " ORDER BY l.started_at DESC, l.id DESC LIMIT :limit OFFSET :offset")
            .param("q", search).param("status", status).param("now", now)
            .param("limit", PAGE_SIZE).param("offset", (long) page * PAGE_SIZE)
            .query((row, index) -> new StaffDashboardController.RecentLoan(Long.toString(row.getLong("id")),
                row.getString("title"), row.getString("display_name"), instant(row, "started_at"),
                instant(row, "due_at"), row.getString("status"))).list();
        return new Page(items, total, PAGE_SIZE);
    }

    record Page(List<StaffDashboardController.RecentLoan> items, long total, int size) {}
}
