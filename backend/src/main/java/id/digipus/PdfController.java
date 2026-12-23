package id.digipus;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import static id.digipus.Inputs.*;

@RestController
class PdfController {
    private static final long MAX_BYTES = 20L * 1024 * 1024;
    private static final float DPI = 96;
    private final Semaphore work = new Semaphore(2);
    private final Path directory;
    private final JdbcClient jdbc;
    private final Circulation circulation;

    PdfController(@Value("${digipus.pdf-directory}") String directory,
                  JdbcClient jdbc, Circulation circulation) throws IOException {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        Files.createDirectories(this.directory);
        this.jdbc = jdbc;
        this.circulation = circulation;
    }

    @PostMapping("/api/staff/books/{id}/pdf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void upload(@PathVariable("id") String id, @RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty() || file.getSize() > MAX_BYTES) throw bad("Ukuran PDF harus antara 1 byte dan 20 MB.");
        acquire();
        Path pending = null;
        Path destination = null;
        boolean linked = false;

        try {
            pending = Files.createTempFile(directory, "pending-", ".tmp");
            try (var stream = file.getInputStream()) {
                Files.copy(stream, pending, StandardCopyOption.REPLACE_EXISTING);
            }

            int pages = inspect(pending);
            UUID key = UUID.randomUUID();
            destination = directory.resolve(key + ".pdf");
            try {
                Files.move(pending, destination, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unavailable) {
                Files.move(pending, destination);
            }

            updated(jdbc.sql("""
                UPDATE books SET pdf_key=:key, pdf_pages=:pages WHERE id=:id AND archived_at IS NULL
                """).param("key", key).param("pages", pages).param("id", id).update());
            linked = true;
        } finally {
            try {
                if (pending != null) Files.deleteIfExists(pending);
                if (!linked && destination != null) Files.deleteIfExists(destination);
            } finally {
                work.release();
            }
        }
    }

    private int inspect(Path path) throws IOException {
        try (var input = Files.newInputStream(path)) {
            if (!"%PDF-".equals(new String(input.readNBytes(5), StandardCharsets.US_ASCII))) {
                throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "File bukan PDF.");
            }
        }
        try (PDDocument document = Loader.loadPDF(path.toFile())) {
            int pages = document.getNumberOfPages();
            if (document.isEncrypted() || pages < 1 || pages > 500) throw bad("PDF terkunci atau jumlah halaman tidak didukung.");
            for (var page : document.getPages()) validateDimensions(page.getCropBox());
            return pages;
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "PDF gagal dibaca.");
        }
    }

    @GetMapping("/api/books/{id}/reader")
    ResponseEntity<ReaderInfo> reader(@PathVariable("id") String id, Authentication auth) {
        circulation.requireReading(auth.getName(), id);
        Doc doc = document(id);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new ReaderInfo(doc.pages()));
    }

    @GetMapping("/api/books/{id}/reader/pages/{page}")
    ResponseEntity<byte[]> render(@PathVariable("id") String id, @PathVariable("page") int page,
                                  Authentication auth) throws IOException {
        circulation.requireReading(auth.getName(), id);
        Doc doc = document(id);
        if (page < 1 || page > doc.pages()) throw missing();
        acquire();

        try (PDDocument pdf = Loader.loadPDF(doc.path().toFile())) {
            validateDimensions(pdf.getPage(page - 1).getCropBox());
            var image = new PDFRenderer(pdf).renderImageWithDPI(page - 1, DPI, ImageType.RGB);
            var bytes = new ByteArrayOutputStream();

            try {
                if (!ImageIO.write(image, "png", bytes)) throw new IOException("PNG encoder missing");
            } finally {
                image.flush();
            }

            circulation.requireReading(auth.getName(), id);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_PNG).body(bytes.toByteArray());
        } finally {
            work.release();
        }
    }

    private Doc document(String id) {
        var doc = jdbc.sql("""
            SELECT pdf_key,pdf_pages FROM books WHERE id=:id AND archived_at IS NULL AND pdf_key IS NOT NULL
            """).param("id", id).query((row,n) -> new Doc(
                directory.resolve(row.getObject("pdf_key", UUID.class) + ".pdf"), row.getInt("pdf_pages")
            )).optional().orElseThrow(Inputs::missing);
        if (!Files.isRegularFile(doc.path(), LinkOption.NOFOLLOW_LINKS)) throw missing();
        return doc;
    }

    private void acquire() {
        if (!work.tryAcquire()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
    }

    private static void validateDimensions(PDRectangle box) {
        double width = Math.ceil(box.getWidth() * DPI / 72);
        double height = Math.ceil(box.getHeight() * DPI / 72);
        if (!Double.isFinite(width) || !Double.isFinite(height) || width < 1 || height < 1 ||
            width > 4096 || height > 4096 || width * height > 8_000_000) {
            throw bad("Ukuran halaman PDF tidak didukung.");
        }
    }

    record ReaderInfo(int pageCount) {}
    private record Doc(Path path,int pages) {}
}
