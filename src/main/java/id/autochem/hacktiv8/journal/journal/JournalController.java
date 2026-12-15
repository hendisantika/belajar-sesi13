package id.autochem.hacktiv8.journal.journal;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/**
 * Created by IntelliJ IDEA.
 * Project : belajar-sesi13
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 15/12/26
 * Time: 09.47
 */
@RestController
@RequestMapping("/api/v1/journals")
@RequiredArgsConstructor
public class JournalController {

    private final JournalService journals;

    @GetMapping
    public List<Journal> list() {
        return journals.findAll();
    }

    @GetMapping("/{id}")
    public Journal get(@PathVariable Long id) {
        return journals.get(id);
    }

    @PostMapping
    public ResponseEntity<Journal> post(@Valid @RequestBody PostJournalRequest request) {
        Journal posted = journals.post(request);
        return ResponseEntity.created(URI.create("/api/v1/journals/" + posted.id())).body(posted);
    }
}
