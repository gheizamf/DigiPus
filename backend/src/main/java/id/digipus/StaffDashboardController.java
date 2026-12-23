package id.digipus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
class StaffDashboardController {
    private static final ZoneId REPORT_ZONE = ZoneId.of("Asia/Jakarta");
    private final JdbcClient jdbc;

    StaffDashboardController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/staff/dashboard")
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    Dashboard dashboard(@RequestParam(name="days", defaultValue="7") int days) {
        if (days != 7 && days != 30) throw Inputs.bad("Pilih periode 7 atau 30 hari.");
        Instant now = Instant.now();
        LocalDate today = LocalDate.ofInstant(now, REPORT_ZONE);
        LocalDate firstDay = today.minusDays(days - 1);
        var summary = jdbc.sql("""
            SELECT count(*) AS titles, coalesce(sum(copies),0) AS copies,
                count(*) FILTER (WHERE cover_jpeg IS NULL) AS missing_covers,
                (SELECT count(*) FROM loans WHERE returned_at IS NULL AND due_at > :now) AS active_loans,
                (SELECT count(*) FROM book_queue WHERE claim_until IS NULL OR claim_until > :now) AS queue_entries
            FROM books WHERE archived_at IS NULL
            """).param("now", Inputs.sqlTime(now))
            .query((row, index) -> new Summary(row.getLong("titles"), row.getLong("copies"),
                row.getLong("missing_covers"), row.getLong("active_loans"), row.getLong("queue_entries"))).single();

        var activity = jdbc.sql("""
            WITH days AS (
                SELECT CAST(:firstDay AS date) + offset_day AS day
                FROM generate_series(0, :lastDay) AS calendar(offset_day)
            ), starts AS (
                SELECT CAST(started_at AT TIME ZONE 'Asia/Jakarta' AS date) AS day, count(*) AS count
                FROM loans WHERE started_at >= :start AND started_at < :end GROUP BY 1
            ), returns AS (
                SELECT CAST(returned_at AT TIME ZONE 'Asia/Jakarta' AS date) AS day, count(*) AS count
                FROM loans WHERE returned_at >= :start AND returned_at < :end GROUP BY 1
            ), joined AS (
                SELECT CAST(joined_at AT TIME ZONE 'Asia/Jakarta' AS date) AS day, count(*) AS count
                FROM queue_joins WHERE joined_at >= :start AND joined_at < :end GROUP BY 1
            ), ready AS (
                SELECT CAST(created_at AT TIME ZONE 'Asia/Jakarta' AS date) AS day, count(*) AS count
                FROM notifications WHERE kind = 'QUEUE_READY' AND created_at >= :start AND created_at < :end GROUP BY 1
            )
            SELECT d.day, coalesce(s.count,0) AS borrowed, coalesce(r.count,0) AS returned,
                   coalesce(j.count,0) AS joined, coalesce(a.count,0) AS ready
            FROM days d LEFT JOIN starts s USING(day) LEFT JOIN returns r USING(day)
                LEFT JOIN joined j USING(day) LEFT JOIN ready a USING(day)
            ORDER BY d.day
            """).param("firstDay", firstDay).param("lastDay", days - 1)
            .param("start", firstDay.atStartOfDay(REPORT_ZONE).toOffsetDateTime())
            .param("end", today.plusDays(1).atStartOfDay(REPORT_ZONE).toOffsetDateTime())
            .query((row, index) -> new ActivityDay(row.getObject("day", LocalDate.class),
                row.getLong("borrowed"), row.getLong("returned"), row.getLong("joined"), row.getLong("ready"))).list();

        var topTitles = jdbc.sql("""
            WITH ranked AS (
                SELECT l.book_id, b.title, count(*) AS total
                FROM loans l JOIN books b ON b.id = l.book_id
                WHERE l.started_at >= :start AND l.started_at < :end
                GROUP BY l.book_id, b.title
                ORDER BY total DESC, l.book_id LIMIT 3
            ), daily AS (
                SELECT l.book_id, CAST(l.started_at AT TIME ZONE 'Asia/Jakarta' AS date) AS day, count(*) AS total
                FROM loans l JOIN ranked r ON r.book_id = l.book_id
                WHERE l.started_at >= :start AND l.started_at < :end
                GROUP BY 1, 2
            ), days AS (
                SELECT CAST(:firstDay AS date) + offset_day AS day
                FROM generate_series(0, :lastDay) AS calendar(offset_day)
            )
            SELECT r.book_id, r.title, d.day, coalesce(a.total,0) AS total
            FROM ranked r CROSS JOIN days d
            LEFT JOIN daily a ON a.book_id = r.book_id AND a.day = d.day
            ORDER BY r.total DESC, r.book_id, d.day
            """).param("firstDay", firstDay).param("lastDay", days - 1)
            .param("start", firstDay.atStartOfDay(REPORT_ZONE).toOffsetDateTime())
            .param("end", today.plusDays(1).atStartOfDay(REPORT_ZONE).toOffsetDateTime())
            .query((row, index) -> new BookTrend(row.getString("book_id"), row.getString("title"),
                row.getObject("day", LocalDate.class), row.getLong("total"))).list();

        var categories = jdbc.sql("""
            WITH totals AS (
                SELECT b.category, count(*) AS total
                FROM loans l JOIN books b ON b.id = l.book_id
                WHERE l.started_at >= :start AND l.started_at < :end GROUP BY b.category
            ), ranked AS (
                SELECT category, total, row_number() OVER (ORDER BY total DESC, category) AS rank
                FROM totals
            )
            SELECT category, total, rank FROM ranked WHERE rank <= 5
            UNION ALL
            SELECT 'Kategori lainnya (gabungan)', CAST(sum(total) AS bigint), 6
            FROM ranked WHERE rank > 5 HAVING count(*) > 0
            ORDER BY rank
            """).param("start", firstDay.atStartOfDay(REPORT_ZONE).toOffsetDateTime())
            .param("end", today.plusDays(1).atStartOfDay(REPORT_ZONE).toOffsetDateTime())
            .query((row, index) -> new CategoryShare(row.getString("category"), row.getLong("total"))).list();

        var recentLoans = jdbc.sql("""
            SELECT l.id, b.title, u.display_name, l.started_at, l.due_at,
                   CASE WHEN l.returned_at IS NOT NULL THEN 'RETURNED'
                        WHEN l.due_at <= :now THEN 'EXPIRED' ELSE 'ACTIVE' END AS status
            FROM loans l JOIN books b ON b.id = l.book_id JOIN app_users u ON u.email = l.member_id
            ORDER BY l.started_at DESC, l.id DESC LIMIT 20
            """).param("now", Inputs.sqlTime(now))
            .query((row, index) -> new RecentLoan(Long.toString(row.getLong("id")), row.getString("title"),
                row.getString("display_name"), Inputs.instant(row, "started_at"), Inputs.instant(row, "due_at"),
                row.getString("status"))).list();

        return new Dashboard(summary.titles(), summary.copies(), summary.missingCovers(), summary.activeLoans(),
            summary.queueEntries(), activity, recentLoans, topTitles, categories);
    }

    record Summary(long titles, long copies, long missingCovers, long activeLoans, long queueEntries) {}
    record ActivityDay(LocalDate date, long borrowed, long returned, long joined, long ready) {}
    record RecentLoan(String id, String title, String memberName, Instant startedAt, Instant dueAt, String status) {}
    record BookTrend(String bookId, String title, LocalDate date, long total) {}
    record CategoryShare(String category, long total) {}
    record Dashboard(long titles, long copies, long missingCovers, long activeLoans, long queueEntries,
                     List<ActivityDay> activity, List<RecentLoan> recentLoans,
                     List<BookTrend> topTitles, List<CategoryShare> categories) {}
}
