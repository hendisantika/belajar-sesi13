package id.autochem.hacktiv8.journal.journal;

import java.math.BigDecimal;
import java.time.Instant;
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
 * Time: 09.44
 */
/** Jurnal yang sudah diposting. {@code postedBy} = nama Pod yang menerima request (bukti load balancing). */
public record Journal(Long id, String number, LocalDate journalDate, String description, List<JournalLine> lines,
                      BigDecimal total, Instant postedAt, String postedBy) {
}
