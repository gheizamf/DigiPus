package id.digipus;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static id.digipus.Inputs.*;

@Service
class Circulation {
    private final JdbcClient jdbc;
    private final Environment environment;

    Circulation(JdbcClient jdbc, Environment environment) {
        this.jdbc = jdbc;
        this.environment = environment;
    }

    record Policy(int durationDays, Integer alternateDays, int maxBooks,
                  boolean extensionEnabled, int extensionFee) {}
    record PolicyInput(Integer durationDays, Integer alternateDays, Integer maxBooks,
                       Boolean extensionEnabled, Integer extensionFee) {}
    record BookInput(String title, String author, String category, String isbn,
                     String synopsis, Integer copies, Boolean available) {}
    record StaffBook(String id, String title, String author, String category, String isbn,
                     String synopsis, int copies, boolean available, Integer pdfPages, boolean hasCover, UUID coverRevision) {}
    record Stock(int copies, int active, int reserved, int free, int position,
                 boolean hasTurn, boolean alreadyBorrowed, boolean available, int queueCount) {}
    record Loan(long id, String bookId, String title, Instant startedAt, Instant dueAt,
                Instant returnedAt, boolean extended, String status) {}
    record QueueItem(long id, String bookId, String title, int position, Instant claimUntil) {}
    record Extension(long loanId, int fee, Instant dueAt) {}

    private record Title(String id, int copies, boolean enabled) {}
    private record QueueRow(long id, String owner, Instant claimUntil) {}

    // All circulation and capacity mutations acquire this row first.
    private void lock() {
        jdbc.sql("SELECT id FROM borrowing_policy WHERE id = 1 FOR UPDATE")
            .query(Integer.class).single();
    }

    public Policy policy() {
        return jdbc.sql("""
            SELECT duration_days, alternate_days, max_books, extension_enabled, extension_fee
            FROM borrowing_policy WHERE id = 1
            """).query((row, index) -> new Policy(
                row.getInt(1), row.getObject(2, Integer.class), row.getInt(3),
                row.getBoolean(4), row.getInt(5)
            )).single();
    }

    @Transactional
    public Policy updatePolicy(PolicyInput input) {
        int duration = range(input.durationDays(), 1, 365, "Durasi utama");
        Integer alternate = input.alternateDays() == null ? null :
            range(input.alternateDays(), 1, 365, "Durasi alternatif");
        if (alternate != null && alternate == duration) throw bad("Durasi alternatif harus berbeda.");
        int limit = range(input.maxBooks(), 1, 100, "Kuota pinjaman");
        int fee = range(input.extensionFee(), 0, 10_000_000, "Biaya perpanjangan");
        if (input.extensionEnabled() == null) throw bad("Pilih status perpanjangan.");

        lock();
        jdbc.sql("""
            UPDATE borrowing_policy SET duration_days = :days, alternate_days = :alternate,
              max_books = :limit, extension_enabled = :enabled, extension_fee = :fee
            WHERE id = 1
            """).param("days", duration).param("alternate", alternate, java.sql.Types.INTEGER)
            .param("limit", limit).param("enabled", input.extensionEnabled()).param("fee", fee).update();
        return policy();
    }

    private Title title(String id) {
        return jdbc.sql("""
            SELECT id, copies, lending_enabled FROM books WHERE id = :id AND archived_at IS NULL
            """).param("id", id).query((row, index) -> new Title(row.getString(1), row.getInt(2), row.getBoolean(3)))
            .optional().orElseThrow(Inputs::missing);
    }

    private List<QueueRow> queue(String id) {
        return jdbc.sql("""
            SELECT id, member_id, claim_until FROM book_queue WHERE book_id = :id ORDER BY id
            """).param("id", id).query((row, index) -> new QueueRow(
                row.getLong("id"), row.getString("member_id"), instant(row, "claim_until")
            )).list();
    }

    private int activeCount(String id, Instant now) {
        return jdbc.sql("""
            SELECT count(*) FROM loans WHERE book_id = :id AND returned_at IS NULL AND due_at > :now
            """).param("id", id).param("now", sqlTime(now)).query(Integer.class).single();
    }

    private boolean hasLoan(String owner, String id, Instant now) {
        return jdbc.sql("""
            SELECT EXISTS(SELECT 1 FROM loans WHERE book_id = :id AND member_id = :owner
               AND returned_at IS NULL AND due_at > :now)
            """).param("id", id).param("owner", owner).param("now", sqlTime(now)).query(Boolean.class).single();
    }

    public void requireReading(String owner, String id) {
        if (!hasLoan(owner, id, Instant.now())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Buku memerlukan pinjaman aktif.");
        }
    }

    private void notice(String owner, String key, String kind, String id, Instant target, Instant now) {
        jdbc.sql("""
            INSERT INTO notifications(member_id, event_key, kind, book_id, target_at, created_at)
            VALUES (:owner, :key, :kind, :book, :target, :now)
            ON CONFLICT(member_id, event_key) DO NOTHING
            """).param("owner", owner).param("key", key).param("kind", kind).param("book", id)
            .param("target", sqlTime(target)).param("now", sqlTime(now)).update();
    }

    private void advance(Title book, Instant now) {
        jdbc.sql("DELETE FROM book_queue WHERE book_id = :id AND claim_until <= :now")
            .param("id", book.id()).param("now", sqlTime(now)).update();
        if (!book.enabled()) return;

        var rows = queue(book.id());
        long free = book.copies() - activeCount(book.id(), now)
            - rows.stream().filter(row -> row.claimUntil() != null).count();

        for (QueueRow row : rows) {
            if (free <= 0) break;
            if (row.claimUntil() != null) continue;

            Instant deadline = now.plus(2, ChronoUnit.HOURS);
            jdbc.sql("UPDATE book_queue SET claim_until = :until WHERE id = :id")
                .param("until", sqlTime(deadline)).param("id", row.id()).update();
            notice(row.owner(), "queue:" + row.id(), "QUEUE_READY", book.id(), deadline, now);
            free--;
        }
    }

    private Stock stock(Title book, String owner, Instant now) {
        var rows = queue(book.id());
        int active = activeCount(book.id(), now);
        int reserved = (int) rows.stream().filter(item ->
            item.claimUntil() != null && item.claimUntil().isAfter(now)).count();
        int position = 0;
        boolean turn = false;
        for (int i = 0; i < rows.size(); i++) {
            QueueRow row = rows.get(i);
            if (row.owner().equals(owner)) {
                position = i + 1;
                turn = row.claimUntil() != null && row.claimUntil().isAfter(now);
                break;
            }
        }
        int free = book.enabled() ? Math.max(0, book.copies() - active - reserved) : 0;
        return new Stock(book.copies(), active, reserved, free, position, turn,
            hasLoan(owner, book.id(), now), book.enabled(), rows.size());
    }

    @Transactional
    public Stock stock(String id, String owner) {
        lock();
        Instant now = Instant.now();
        Title book = title(id);
        advance(book, now);
        return stock(book, owner, now);
    }

    @Transactional
    public Loan borrow(String owner, String id, Integer duration) {
        lock();
        Instant now = Instant.now();
        Title book = title(id);
        advance(book, now);
        Policy policy = policy();
        int days = duration == null ? policy.durationDays() : duration;
        if (days != policy.durationDays() && !Integer.valueOf(days).equals(policy.alternateDays())) {
            throw bad("Durasi tidak termasuk kebijakan yang berlaku.");
        }

        Stock stock = stock(book, owner, now);
        if (!stock.available() || stock.alreadyBorrowed() || (!stock.hasTurn() && stock.free() == 0)) {
            throw conflict("Buku tidak tersedia untuk pinjaman baru.");
        }

        int active = jdbc.sql("""
            SELECT count(*) FROM loans WHERE member_id = :owner AND returned_at IS NULL AND due_at > :now
            """).param("owner", owner).param("now", sqlTime(now)).query(Integer.class).single();
        if (active >= policy.maxBooks()) throw conflict("Kuota pinjaman anggota sudah penuh.");

        long loanId = jdbc.sql("""
            INSERT INTO loans (member_id, book_id, started_at, due_at)
            VALUES (:owner, :book, :now, :due) RETURNING id
            """).param("owner", owner).param("book", id).param("now", sqlTime(now))
            .param("due", sqlTime(now.plus(days, ChronoUnit.DAYS))).query(Long.class).single();

        jdbc.sql("DELETE FROM book_queue WHERE member_id = :owner AND book_id = :book")
            .param("owner", owner).param("book", id).update();
        return loan(owner, loanId, now);
    }

    private Loan loan(String owner, long id, Instant now) {
        return jdbc.sql("""
            SELECT l.id, l.book_id, b.title, l.started_at, l.due_at, l.returned_at, l.extended
            FROM loans l JOIN books b ON b.id = l.book_id
            WHERE l.id = :id AND l.member_id = :owner
            """).param("id", id).param("owner", owner)
            .query((row, n) -> mapLoan(row, now)).optional().orElseThrow(Inputs::missing);
    }

    private Loan mapLoan(java.sql.ResultSet row, Instant now) throws java.sql.SQLException {
        Instant due = instant(row, "due_at");
        Instant returned = instant(row, "returned_at");
        String status = returned != null ? "RETURNED" : due.isAfter(now) ? "ACTIVE" : "EXPIRED";
        return new Loan(row.getLong("id"), row.getString("book_id"), row.getString("title"),
            instant(row, "started_at"), due, returned, row.getBoolean("extended"), status);
    }

    public List<Loan> loans(String owner) {
        Instant now = Instant.now();
        return jdbc.sql("""
            SELECT l.id, l.book_id, b.title, l.started_at, l.due_at, l.returned_at, l.extended
            FROM loans l JOIN books b ON b.id = l.book_id
            WHERE l.member_id = :owner ORDER BY l.id DESC LIMIT 200
            """).param("owner", owner).query((row, n) -> mapLoan(row, now)).list();
    }

    @Transactional
    public Loan giveBack(String owner, long id) {
        lock();
        Instant now = Instant.now();
        Loan loan = loan(owner, id, now);
        if (!loan.status().equals("ACTIVE")) throw conflict("Pinjaman sudah berakhir.");
        jdbc.sql("UPDATE loans SET returned_at = :now WHERE id = :id")
            .param("now", sqlTime(now)).param("id", id).update();
        advance(title(loan.bookId()), now);
        return loan(owner, id, now);
    }

    @Transactional
    public Stock join(String owner, String id) {
        lock();
        Instant now = Instant.now();
        Title book = title(id);
        advance(book, now);
        Stock stock = stock(book, owner, now);
        if (stock.position() > 0) return stock;
        if (!stock.available() || stock.alreadyBorrowed() || stock.free() > 0) {
            throw conflict("Antrean belum berlaku untuk buku ini.");
        }

        jdbc.sql("""
            INSERT INTO book_queue (member_id, book_id, joined_at) VALUES (:owner, :book, :now)
            """).param("owner", owner).param("book", id).param("now", sqlTime(now)).update();
        return stock(book, owner, now);
    }

    @Transactional
    public void leave(String owner, String id) {
        lock();
        Title book = title(id);
        jdbc.sql("DELETE FROM book_queue WHERE member_id = :owner AND book_id = :book")
            .param("owner", owner).param("book", id).update();
        advance(book, Instant.now());
    }

    @Transactional
    public List<QueueItem> myQueue(String owner) {
        lock();
        Instant now = Instant.now();
        advanceAll(now);
        return jdbc.sql("""
            SELECT q.id, q.book_id, b.title, q.claim_until,
              (SELECT count(*) FROM book_queue t WHERE t.book_id=q.book_id AND t.id<=q.id) AS position
            FROM book_queue q JOIN books b ON b.id=q.book_id
            WHERE q.member_id = :owner ORDER BY q.id
            """).param("owner", owner).query((row, n) -> new QueueItem(
                row.getLong("id"), row.getString("book_id"), row.getString("title"),
                row.getInt("position"), instant(row, "claim_until")
            )).list();
    }

    @Transactional
    public Extension simulateExtension(String owner, long id, Integer expectedFee) {
        if (!environment.matchesProfiles("demo")) throw missing();

        lock();
        Instant now = Instant.now();
        Loan loan = loan(owner, id, now);
        var prior = jdbc.sql("SELECT fee_rupiah, new_due_at FROM loan_extensions WHERE loan_id = :id")
            .param("id", id).query((row, n) -> new Extension(id, row.getInt(1), instant(row, "new_due_at"))).optional();
        if (prior.isPresent()) return prior.get();

        advance(title(loan.bookId()), now);
        Policy policy = policy();
        if (!policy.extensionEnabled() || expectedFee == null || expectedFee != policy.extensionFee() ||
            !loan.status().equals("ACTIVE") || loan.extended() || !queue(loan.bookId()).isEmpty() ||
            now.isBefore(loan.dueAt().minus(24, ChronoUnit.HOURS)) ||
            now.isAfter(loan.dueAt().minus(1, ChronoUnit.HOURS))) {
            throw conflict("Pinjaman tidak memenuhi syarat perpanjangan atau biaya berubah.");
        }

        Instant due = loan.dueAt().plus(1, ChronoUnit.DAYS);
        jdbc.sql("UPDATE loans SET due_at = :due, extended = true WHERE id = :id")
            .param("due", sqlTime(due)).param("id", id).update();
        jdbc.sql("""
            INSERT INTO loan_extensions(loan_id, fee_rupiah, new_due_at, confirmed_at)
            VALUES (:id, :fee, :due, :now)
            """).param("id", id).param("fee", policy.extensionFee())
            .param("due", sqlTime(due)).param("now", sqlTime(now)).update();
        return new Extension(id, policy.extensionFee(), due);
    }

    public List<StaffBook> collection() {
        return jdbc.sql("""
            SELECT id,title,author,category,isbn,synopsis,copies,lending_enabled,pdf_pages,
                   cover_jpeg IS NOT NULL AS has_cover, cover_revision FROM books
            WHERE archived_at IS NULL ORDER BY lower(title),id
            """).query((row,n) -> new StaffBook(row.getString(1), row.getString(2), row.getString(3),
                row.getString(4), row.getString(5), row.getString(6), row.getInt(7),
                row.getBoolean(8), row.getObject(9, Integer.class), row.getBoolean("has_cover"),
                row.getObject("cover_revision", UUID.class))).list();
    }

    @Transactional
    public String writeBook(String id, BookInput input) {
        String name = text(input.title(), 200, "Judul");
        String author = text(input.author(), 180, "Penulis");
        String category = text(input.category(), 100, "Kategori");
        String isbn = optionalText(input.isbn(), 24, "ISBN");
        String synopsis = text(input.synopsis(), 1500, "Sinopsis");
        int copies = range(input.copies(), 1, 999, "Eksemplar");
        if (input.available() == null) throw bad("Pilih status ketersediaan.");

        lock();
        Instant now = Instant.now();
        boolean creating = id == null;
        if (creating) {
            id = UUID.randomUUID().toString();
        } else {
            Title current = title(id);
            advance(current, now);
            var stock = stock(current, null, now);
            if (copies < stock.active() + stock.reserved() || (!input.available() && !queue(id).isEmpty())) {
                throw conflict("Masih ada pinjaman atau antrean yang memakai eksemplar ini.");
            }
        }

        String sql = creating ? """
            INSERT INTO books(id,title,author,category,isbn,synopsis,copies,lending_enabled)
            VALUES (:id,:title,:author,:category,nullif(:isbn,''),:synopsis,:copies,:enabled)
            """ : """
            UPDATE books SET title=:title, author=:author, category=:category, isbn=nullif(:isbn,''),
            synopsis=:synopsis, copies=:copies, lending_enabled=:enabled WHERE id=:id
            """;

        jdbc.sql(sql).param("id", id).param("title", name).param("author", author)
            .param("category", category).param("isbn", isbn).param("synopsis", synopsis)
            .param("copies", copies).param("enabled", input.available()).update();
        advance(title(id), now);
        return id;
    }

    @Transactional
    public void archive(String id) {
        lock();
        Instant now = Instant.now();
        Title book = title(id);
        advance(book, now);
        if (activeCount(id, now) > 0 || !queue(id).isEmpty()) {
            throw conflict("Selesaikan pinjaman dan antrean sebelum mengarsipkan buku.");
        }
        jdbc.sql("UPDATE books SET archived_at = :now WHERE id = :id")
            .param("now", sqlTime(now)).param("id", id).update();
    }

    private void advanceAll(Instant now) {
        var titles = jdbc.sql("""
            SELECT id, copies, lending_enabled FROM books
            WHERE archived_at IS NULL AND EXISTS (SELECT 1 FROM book_queue q WHERE q.book_id=books.id)
            """).query((row, n) -> new Title(row.getString(1), row.getInt(2), row.getBoolean(3))).list();
        for (Title book : titles) advance(book, now);
    }

    @Scheduled(fixedDelay = 15000)
    @Transactional
    public void tick() {
        lock();
        Instant now = Instant.now();
        var time = sqlTime(now);
        advanceAll(now);

        jdbc.sql("""
            INSERT INTO notifications(member_id,event_key,kind,book_id,target_at,created_at)
            SELECT member_id,'due:' || id || ':' || extract(epoch from due_at)::bigint || ':' ||
               CASE WHEN due_at <= :now + interval '2 hours' THEN '2' ELSE '24' END,
               'LOAN_DUE',book_id,due_at,:now
            FROM loans WHERE returned_at IS NULL AND due_at > :now AND due_at <= :now + interval '24 hours'
            ON CONFLICT(member_id,event_key) DO NOTHING
            """).param("now", time).update();

        jdbc.sql("""
            INSERT INTO notifications(member_id,event_key,kind,book_id,target_at,created_at)
            SELECT member_id,'schedule:' || id || ':' || extract(epoch from starts_at)::bigint || ':' || reminder_minutes,
               'READING_SCHEDULE',book_id,starts_at,:now
            FROM reading_schedules WHERE reminder_minutes IS NOT NULL AND starts_at > :now
              AND starts_at <= :now + reminder_minutes * interval '1 minute'
            ON CONFLICT(member_id,event_key) DO NOTHING
            """).param("now", time).update();
    }
}
