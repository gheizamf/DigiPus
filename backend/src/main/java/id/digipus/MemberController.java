package id.digipus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import static id.digipus.Inputs.*;

@RestController
class MemberController {
    private final JdbcClient jdbc;
    private final Circulation circulation;

    MemberController(JdbcClient jdbc, Circulation circulation) {
        this.jdbc = jdbc;
        this.circulation = circulation;
    }

    private void requireBook(String id) {
        if (!jdbc.sql("SELECT EXISTS(SELECT 1 FROM books WHERE id=:id AND archived_at IS NULL)")
            .param("id", id).query(Boolean.class).single()) throw missing();
    }

    @GetMapping("/api/member/saved")
    List<String> saved(Authentication auth) {
        return jdbc.sql("""
            SELECT s.book_id FROM saved_books s JOIN books b ON b.id=s.book_id
            WHERE s.member_id=:owner AND b.archived_at IS NULL ORDER BY s.book_id
            """).param("owner", auth.getName()).query(String.class).list();
    }

    @PutMapping("/api/member/saved/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@PathVariable("id") String id, Authentication auth) {
        requireBook(id);
        jdbc.sql("INSERT INTO saved_books VALUES (:owner,:book) ON CONFLICT DO NOTHING")
            .param("owner", auth.getName()).param("book", id).update();
    }

    @DeleteMapping("/api/member/saved/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unsave(@PathVariable("id") String id, Authentication auth) {
        jdbc.sql("DELETE FROM saved_books WHERE member_id=:owner AND book_id=:book")
            .param("owner", auth.getName()).param("book", id).update();
    }

    @GetMapping("/api/member/progress")
    List<Position> progress(Authentication auth) {
        return jdbc.sql("""
            SELECT p.book_id,p.page,p.updated_at,b.pdf_pages FROM reading_progress p JOIN books b ON b.id=p.book_id
            WHERE p.member_id=:owner AND b.archived_at IS NULL AND b.pdf_pages IS NOT NULL ORDER BY p.updated_at DESC
            """).param("owner", auth.getName()).query((row,n) -> new Position(
                row.getString(1),row.getInt(2),row.getInt("pdf_pages"),instant(row,"updated_at")
            )).list();
    }

    @PutMapping("/api/member/progress/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void saveProgress(@PathVariable("id") String id, @RequestBody PositionInput input, Authentication auth) {
        circulation.requireReading(auth.getName(), id);
        int pages = jdbc.sql("SELECT pdf_pages FROM books WHERE id=:id AND pdf_pages IS NOT NULL")
            .param("id", id).query(Integer.class).optional().orElseThrow(Inputs::missing);
        int page = range(input.page(), 1, pages, "Halaman");
        jdbc.sql("""
            INSERT INTO reading_progress VALUES (:owner,:book,:page,:now)
            ON CONFLICT(member_id,book_id) DO UPDATE SET page=excluded.page,updated_at=excluded.updated_at
            """).param("owner", auth.getName()).param("book", id).param("page", page)
            .param("now", sqlTime(Instant.now())).update();
    }

    @GetMapping("/api/member/schedules")
    List<Schedule> schedules(Authentication auth) {
        return jdbc.sql("""
            SELECT s.id,s.book_id,b.title,s.starts_at,s.duration_minutes,s.reminder_minutes,s.target
            FROM reading_schedules s JOIN books b ON b.id=s.book_id
            WHERE s.member_id=:owner ORDER BY s.starts_at,s.id LIMIT 500
            """).param("owner", auth.getName()).query((row,n) -> new Schedule(
                row.getLong("id"),row.getString("book_id"),row.getString("title"),
                instant(row,"starts_at"),row.getInt("duration_minutes"),
                row.getObject("reminder_minutes",Integer.class),row.getString("target")
            )).list();
    }

    @PostMapping("/api/member/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Long> createSchedule(@RequestBody ScheduleInput input, Authentication auth) {
        return Map.of("id", writeSchedule(null, input, auth.getName()));
    }

    @PutMapping("/api/member/schedules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void updateSchedule(@PathVariable("id") long id, @RequestBody ScheduleInput input, Authentication auth) {
        writeSchedule(id, input, auth.getName());
    }

    private long writeSchedule(Long id, ScheduleInput input, String owner) {
        String book = text(input.bookId(),100,"Buku");
        circulation.requireReading(owner, book);
        if (input.startsAt() == null || !input.startsAt().isAfter(Instant.now())) {
            throw bad("Pilih jadwal di masa mendatang.");
        }
        int duration = range(input.durationMinutes(),1,480,"Durasi sesi");
        Integer reminder = input.reminderMinutes();
        if (reminder != null && reminder != 5 && reminder != 10 && reminder != 30) {
            throw bad("Pilih pengingat 5, 10, atau 30 menit.");
        }
        String sql = id == null ? """
            INSERT INTO reading_schedules (member_id,book_id,starts_at,duration_minutes,reminder_minutes,target)
            VALUES (:owner,:book,:starts,:duration,:reminder,:target) RETURNING id
            """ : """
            UPDATE reading_schedules SET book_id=:book,starts_at=:starts,duration_minutes=:duration,
                reminder_minutes=:reminder,target=:target WHERE id=:id AND member_id=:owner RETURNING id
            """;

        var statement = jdbc.sql(sql).param("owner",owner).param("book",book)
            .param("starts",sqlTime(input.startsAt())).param("duration",duration)
            .param("reminder",reminder,java.sql.Types.INTEGER).param("target",optionalText(input.target(),150,"Target"));
        if (id != null) statement.param("id",id);
        return statement.query(Long.class).optional().orElseThrow(Inputs::missing);
    }

    @DeleteMapping("/api/member/schedules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteSchedule(@PathVariable("id") long id, Authentication auth) {
        updated(jdbc.sql("DELETE FROM reading_schedules WHERE id=:id AND member_id=:owner")
            .param("id",id).param("owner",auth.getName()).update());
    }

    @GetMapping("/api/books/{id}/reviews")
    List<Review> reviews(@PathVariable("id") String id, Authentication auth,
                         @RequestParam(name="before",defaultValue="9223372036854775807") long before) {
        requireBook(id);
        String owner = auth == null ? "" : auth.getName();
        return jdbc.sql("""
            SELECT r.id,r.body,r.created_at,u.display_name,r.member_id=:owner AS mine
            FROM book_reviews r JOIN app_users u ON u.email=r.member_id
            WHERE r.book_id=:book AND r.id < :before ORDER BY r.id DESC LIMIT 50
            """).param("owner",owner).param("book",id).param("before",before)
            .query((row,n) -> new Review(row.getLong("id"),row.getString("display_name"),
                row.getString("body"),instant(row,"created_at"),row.getBoolean("mine"))).list();
    }

    @PostMapping("/api/member/books/{id}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Long> postReview(@PathVariable("id") String id, @RequestBody ReviewInput input, Authentication auth) {
        requireBook(id);
        long reviewId = jdbc.sql("""
            INSERT INTO book_reviews(member_id,book_id,body,created_at)
            VALUES (:owner,:book,:body,:now) RETURNING id
            """).param("owner",auth.getName()).param("book",id).param("body",text(input.body(),1000,"Komentar"))
            .param("now",sqlTime(Instant.now())).query(Long.class).single();
        return Map.of("id", reviewId);
    }

    @DeleteMapping("/api/member/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteReview(@PathVariable("id") long id, Authentication auth) {
        updated(jdbc.sql("DELETE FROM book_reviews WHERE id=:id AND member_id=:owner")
            .param("id",id).param("owner",auth.getName()).update());
    }

    @DeleteMapping("/api/staff/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void moderateReview(@PathVariable("id") long id) {
        updated(jdbc.sql("DELETE FROM book_reviews WHERE id=:id").param("id",id).update());
    }

    @GetMapping("/api/member/notifications")
    List<Notice> notifications(Authentication auth,
                               @RequestParam(name="before",defaultValue="9223372036854775807") long before) {
        return jdbc.sql("""
            SELECT n.id,n.kind,n.book_id,b.title,n.target_at,n.created_at,n.read_at
            FROM notifications n JOIN books b ON b.id=n.book_id
            WHERE n.member_id=:owner AND n.id < :before ORDER BY n.id DESC LIMIT 50
            """).param("owner",auth.getName()).param("before",before).query((row,n) -> new Notice(
                row.getLong("id"),row.getString("kind"),row.getString("book_id"),row.getString("title"),
                instant(row,"target_at"),instant(row,"created_at"),instant(row,"read_at")
            )).list();
    }

    @PatchMapping("/api/member/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markRead(@PathVariable("id") long id, Authentication auth) {
        updated(jdbc.sql("""
            UPDATE notifications SET read_at=coalesce(read_at,now()) WHERE id=:id AND member_id=:owner
            """).param("id",id).param("owner",auth.getName()).update());
    }

    @PatchMapping("/api/member/notifications/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markAllRead(Authentication auth) {
        jdbc.sql("UPDATE notifications SET read_at=now() WHERE member_id=:owner AND read_at IS NULL")
            .param("owner",auth.getName()).update();
    }

    record Position(String bookId,int page,int total,Instant updatedAt) {}
    record PositionInput(Integer page) {}
    record Schedule(long id,String bookId,String title,Instant startsAt,int durationMinutes,Integer reminderMinutes,String target) {}
    record ScheduleInput(String bookId,Instant startsAt,Integer durationMinutes,Integer reminderMinutes,String target) {}
    record Review(long id,String author,String body,Instant createdAt,boolean mine) {}
    record ReviewInput(String body) {}
    record Notice(long id,String kind,String bookId,String title,Instant targetAt,Instant createdAt,Instant readAt) {}
}
