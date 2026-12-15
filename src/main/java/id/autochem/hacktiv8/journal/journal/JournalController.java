package id.autochem.hacktiv8.journal.journal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ProblemDetail;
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
@Tag(name = "Journals", description = "Jurnal akuntansi (data di PostgreSQL, skema dari Flyway)")
@RestController
@RequestMapping("/api/v1/journals")
@RequiredArgsConstructor
public class JournalController {

    private final JournalService journals;

    @Operation(summary = "Daftar semua jurnal", description = "Urut berdasarkan id; termasuk 2 jurnal contoh dari Flyway V2.")
    @GetMapping
    public List<Journal> list() {
        return journals.findAll();
    }

    @Operation(summary = "Detail satu jurnal beserta barisnya")
    @ApiResponse(responseCode = "200", description = "Jurnal ditemukan")
    @ApiResponse(responseCode = "404", description = "Jurnal tidak ditemukan",
            content = @Content(
                    schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}")
    public Journal get(@Parameter(description = "id jurnal", example = "1") @PathVariable Long id) {
        return journals.get(id);
    }

    @Operation(summary = "Posting jurnal baru",
            description = "Minimal 2 baris; tiap baris diisi debit ATAU kredit, dan total debit harus sama dengan total kredit.")
    @ApiResponse(responseCode = "201", description = "Jurnal tersimpan; header Location menunjuk ke jurnal baru")
    @ApiResponse(responseCode = "400", description = "Request tidak lengkap (validasi field)")
    @ApiResponse(responseCode = "422", description = "Jurnal tidak seimbang / baris tidak valid",
            content = @Content(
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    public ResponseEntity<Journal> post(@Valid @RequestBody PostJournalRequest request) {
        Journal posted = journals.post(request);
        return ResponseEntity.created(URI.create("/api/v1/journals/" + posted.id())).body(posted);
    }
}
