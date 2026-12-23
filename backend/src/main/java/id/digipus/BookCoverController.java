package id.digipus;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import static id.digipus.Inputs.*;

@RestController
class BookCoverController {
    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private final JdbcClient jdbc;

    BookCoverController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/books/{id}/cover")
    ResponseEntity<byte[]> cover(@PathVariable("id") String id) {
        byte[] jpeg = jdbc.sql("""
            SELECT cover_jpeg FROM books WHERE id=:id AND archived_at IS NULL AND cover_jpeg IS NOT NULL
            """).param("id", id).query((row, index) -> row.getBytes(1)).optional().orElseThrow(Inputs::missing);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
            .cacheControl(CacheControl.noCache()).header("X-Content-Type-Options", "nosniff").body(jpeg);
    }

    @PutMapping(value="/api/staff/books/{id}/cover", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<Void> upload(@PathVariable("id") String id, @RequestParam("cover") MultipartFile file) {
        byte[] jpeg = normalize(file);
        updated(jdbc.sql("UPDATE books SET cover_jpeg=:jpeg, cover_revision=:revision WHERE id=:id AND archived_at IS NULL")
            .param("jpeg", jpeg).param("revision", java.util.UUID.randomUUID()).param("id", id).update());
        return ResponseEntity.noContent().build();
    }

    private static byte[] normalize(MultipartFile file) {
        if (file.isEmpty() || file.getSize() > MAX_BYTES) throw bad("Pilih gambar maksimal 2 MB.");
        try (var raw = file.getInputStream(); var input = new MemoryCacheImageInputStream(raw)) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw bad("Pilih gambar JPEG atau PNG.");
            var reader = readers.next();
            try {
                if (!"JPEG".equalsIgnoreCase(reader.getFormatName()) && !"PNG".equalsIgnoreCase(reader.getFormatName())) {
                    throw bad("Pilih gambar JPEG atau PNG.");
                }
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > 4096 || height > 4096 || (long) width * height > 8_000_000) {
                    throw bad("Dimensi gambar terlalu besar. Pilih gambar yang lebih kecil.");
                }
                var original = reader.read(0);
                double ratio = Math.min(1.0, 960.0 / Math.max(width, height));
                var scaled = new BufferedImage(Math.max(1, (int) (width * ratio)),
                    Math.max(1, (int) (height * ratio)), BufferedImage.TYPE_INT_RGB);
                var graphics = scaled.createGraphics();
                try {
                    graphics.setColor(Color.WHITE);
                    graphics.fillRect(0, 0, scaled.getWidth(), scaled.getHeight());
                    graphics.drawImage(original, 0, 0, scaled.getWidth(), scaled.getHeight(), null);
                } finally {
                    graphics.dispose();
                }
                try (var output = new ByteArrayOutputStream()) {
                    if (!ImageIO.write(scaled, "jpeg", output) || output.size() > MAX_BYTES) {
                        throw bad("Cover tidak dapat diproses. Pilih gambar yang lebih kecil.");
                    }
                    return output.toByteArray();
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw bad("Gambar tidak bisa dibaca. Pilih JPEG atau PNG yang valid.");
        }
    }
}
