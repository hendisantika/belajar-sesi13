package id.autochem.hacktiv8.journal.journal;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Created by IntelliJ IDEA.
 * Project : belajar-sesi13
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 15/12/26
 * Time: 09.46
 */
/**
 * Penyimpanan jurnal IN-MEMORY (sengaja tanpa database agar fokus ke Kubernetes).
 * Konsekuensi yang perlu diamati di lab:
 * <ul>
 *   <li>tiap replika punya data sendiri -> POST ke Pod A tidak terlihat dari Pod B</li>
 *   <li>Pod di-restart / rolling update -> jurnal hasil POST hilang, hanya data contoh yang dimuat ulang</li>
 * </ul>
 * Itulah alasan aplikasi harus stateless dan data jurnal disimpan di database (PostgreSQL + PVC) pada tahap berikutnya.
 */
@Service
public class JournalService {

    private final Map<Long, Journal> store = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @PostConstruct
    void seed() {
        post(new PostJournalRequest(LocalDate.of(2026, 12, 1), "Setoran modal awal", List.of(
                new JournalLine("1101", new BigDecimal("50000000"), null),
                new JournalLine("3101", null, new BigDecimal("50000000")))));
        post(new PostJournalRequest(LocalDate.of(2026, 12, 5), "Bayar sewa kantor Desember", List.of(
                new JournalLine("5102", new BigDecimal("7500000"), null),
                new JournalLine("1101", null, new BigDecimal("7500000")))));
    }

    public Journal post(PostJournalRequest req) {
        BigDecimal total = validate(req.lines());
        long id = sequence.incrementAndGet();
        String number = "JV-%s-%04d".formatted(req.journalDate().toString().replace("-", ""), id);
        Journal journal = new Journal(id, number, req.journalDate(), req.description(), List.copyOf(req.lines()),
                total, Instant.now(), System.getenv().getOrDefault("HOSTNAME", "local"));
        store.put(id, journal);
        return journal;
    }

    public Journal get(Long id) {
        Journal journal = store.get(id);
        if (journal == null) {
            throw new NoSuchElementException("Jurnal " + id + " tidak ditemukan");
        }
        return journal;
    }

    public List<Journal> findAll() {
        return store.values().stream().sorted(Comparator.comparing(Journal::id)).toList();
    }

    /** Double entry: tiap baris debit XOR kredit, total debit = total kredit. Mengembalikan total. */
    static BigDecimal validate(List<JournalLine> lines) {
        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (JournalLine l : lines) {
            boolean hasDebit = l.debitOrZero().signum() > 0;
            boolean hasCredit = l.creditOrZero().signum() > 0;
            if (hasDebit == hasCredit) {
                throw new JournalValidationException("Akun " + l.accountCode() + ": isi debit ATAU kredit (> 0), tidak keduanya");
            }
            debit = debit.add(l.debitOrZero());
            credit = credit.add(l.creditOrZero());
        }
        if (debit.compareTo(credit) != 0) {
            throw new JournalValidationException("Jurnal tidak seimbang: debit " + debit + " != kredit " + credit);
        }
        return debit;
    }
}
