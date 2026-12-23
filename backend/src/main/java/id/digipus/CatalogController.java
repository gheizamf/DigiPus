package id.digipus;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class CatalogController {
    private final JdbcClient jdbc;

    CatalogController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/books")
    CatalogPage catalog(
        @RequestParam(name = "q", defaultValue = "") String q,
        @RequestParam(name = "category", defaultValue = "") String category,
        @RequestParam(name = "page", defaultValue = "0") int page,
        @RequestParam(name = "size", defaultValue = "12") int size
    ) {
        if (page < 0 || page > 10000 || size < 1 || size > 50 ||
            q.length() > 120 || category.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        var results = jdbc.sql("""
            SELECT id, title, author, category, isbn, synopsis, copies, lending_enabled, cover_jpeg IS NOT NULL AS has_cover, cover_revision
            FROM books
            WHERE archived_at IS NULL AND (:category = '' OR lower(category) = :category)
              AND (:q = '' OR strpos(lower(concat_ws(' ', title, author, isbn, category)), :q) > 0)
            ORDER BY lower(title), id
            LIMIT :limit OFFSET :offset
            """)
            .param("category", category.trim().toLowerCase(Locale.ROOT))
            .param("q", q.trim().toLowerCase(Locale.ROOT))
            .param("limit", size + 1)
            .param("offset", (long) page * size)
            .query(CatalogController::mapBook)
            .list();

        boolean hasNext = results.size() > size;
        return new CatalogPage(hasNext ? results.subList(0, size) : results, page, size, hasNext);
    }

    @GetMapping("/api/books/{id}")
    Book detail(@PathVariable("id") String id) {
        return jdbc.sql("""
            SELECT id, title, author, category, isbn, synopsis, copies, lending_enabled, cover_jpeg IS NOT NULL AS has_cover, cover_revision
            FROM books WHERE id = :id AND archived_at IS NULL
            """)
            .param("id", id)
            .query(CatalogController::mapBook)
            .optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private static Book mapBook(ResultSet row, int index) throws SQLException {
        return new Book(
            row.getString("id"), row.getString("title"), row.getString("author"),
            row.getString("category"), row.getString("isbn"), row.getString("synopsis"),
            row.getInt("copies"), row.getBoolean("lending_enabled"), row.getBoolean("has_cover"), row.getObject("cover_revision", java.util.UUID.class)
        );
    }

    record Book(String id, String title, String author, String category, String isbn,
                String synopsis, int copies, boolean available, boolean hasCover, java.util.UUID coverRevision) {}

    record CatalogPage(List<Book> items, int page, int size, boolean hasNext) {}
}
