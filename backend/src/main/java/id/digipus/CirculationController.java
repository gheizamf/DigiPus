package id.digipus;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
class CirculationController {
    private final Circulation circulation;

    CirculationController(Circulation circulation) {
        this.circulation = circulation;
    }

    @GetMapping("/api/member/books/{id}/stock")
    Circulation.Stock stock(@PathVariable("id") String id, Authentication auth) {
        return circulation.stock(id, auth.getName());
    }

    @GetMapping("/api/member/loans")
    List<Circulation.Loan> loans(Authentication auth) {
        return circulation.loans(auth.getName());
    }

    @PostMapping("/api/member/books/{id}/loan")
    @ResponseStatus(HttpStatus.CREATED)
    Circulation.Loan borrow(@PathVariable("id") String id,
                            @RequestBody(required = false) LoanInput input, Authentication auth) {
        return circulation.borrow(auth.getName(), id, input == null ? null : input.durationDays());
    }

    @PostMapping("/api/member/loans/{id}/return")
    Circulation.Loan giveBack(@PathVariable("id") long id, Authentication auth) {
        return circulation.giveBack(auth.getName(), id);
    }

    @PostMapping("/api/member/loans/{id}/demo-extension")
    Circulation.Extension extend(@PathVariable("id") long id,
                                 @RequestBody PaymentInput input, Authentication auth) {
        return circulation.simulateExtension(auth.getName(), id, input.expectedFee());
    }

    @GetMapping("/api/member/queue")
    List<Circulation.QueueItem> queue(Authentication auth) {
        return circulation.myQueue(auth.getName());
    }

    @PostMapping("/api/member/books/{id}/queue")
    Circulation.Stock join(@PathVariable("id") String id, Authentication auth) {
        return circulation.join(auth.getName(), id);
    }

    @DeleteMapping("/api/member/books/{id}/queue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void leave(@PathVariable("id") String id, Authentication auth) {
        circulation.leave(auth.getName(), id);
    }

    @GetMapping("/api/staff/books/{id}/stock")
    Circulation.Stock staffStock(@PathVariable("id") String id, Authentication auth) {
        return circulation.stock(id, auth.getName());
    }

    @GetMapping("/api/staff/books")
    List<Circulation.StaffBook> books() {
        return circulation.collection();
    }

    @PostMapping("/api/staff/books")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, String> create(@RequestBody Circulation.BookInput input) {
        return Map.of("id", circulation.writeBook(null, input));
    }

    @PutMapping("/api/staff/books/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable("id") String id, @RequestBody Circulation.BookInput input) {
        circulation.writeBook(id, input);
    }

    @DeleteMapping("/api/staff/books/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void archive(@PathVariable("id") String id) {
        circulation.archive(id);
    }

    @GetMapping({"/api/staff/policy", "/api/member/policy"})
    Circulation.Policy policy() {
        return circulation.policy();
    }

    @PutMapping("/api/staff/policy")
    Circulation.Policy updatePolicy(@RequestBody Circulation.PolicyInput input) {
        return circulation.updatePolicy(input);
    }

    record LoanInput(Integer durationDays) {}
    record PaymentInput(Integer expectedFee) {}
}
