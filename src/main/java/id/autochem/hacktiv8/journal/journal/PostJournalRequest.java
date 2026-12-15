package id.autochem.hacktiv8.journal.journal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * Created by IntelliJ IDEA.
 * Project : belajar-sesi13
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 15/12/26
 * Time: 09.45
 */
public record PostJournalRequest(@NotNull LocalDate journalDate,
                                 @NotBlank @Size(max = 255) String description,
                                 @NotNull @Size(min = 2, message = "jurnal minimal 2 baris") List<@Valid JournalLine> lines) {
}
