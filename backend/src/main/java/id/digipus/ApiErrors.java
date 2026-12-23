package id.digipus;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ErrorBody> responseStatus(ResponseStatusException error) {
        var status = error.getStatusCode();
        String reason = status.is5xxServerError() || error.getReason() == null
            ? "Permintaan belum dapat diproses." : error.getReason();
        return ResponseEntity.status(status).body(new ErrorBody(status.value(), reason));
    }

    record ErrorBody(int status, String message) {}
}
