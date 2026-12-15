package id.autochem.hacktiv8.journal.journal;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.NoSuchElementException;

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
 * Jurnal disimpan di PostgreSQL. Semua replika journal-service berbagi database yang sama, dan data tetap ada
 * saat Pod di-restart, rolling update, atau rollback (data di PVC PostgreSQL, bukan di Pod aplikasi).
 * Data contoh dimuat Flyway (V2), bukan oleh aplikasi saat start.
 */
@Service
@RequiredArgsConstructor
public class JournalService {

    private static final DateTimeFormatter NUMBER_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final JournalRepository repo;
    private final EntityManager entityManager;

    @Transactional
    public Journal post(PostJournalRequest req) {
        BigDecimal total = validate(req.lines());
        long id = repo.nextId();
        String number = "JV-%s-%04d".formatted(req.journalDate().format(NUMBER_DATE), id);
        JournalEntity journal = new JournalEntity(id, number, req.journalDate(), req.description(), total,
                System.getenv().getOrDefault("HOSTNAME", "local"));
        req.lines().forEach(journal::addLine);
        entityManager.persist(journal);   // persist (bukan save/merge): ID sudah diisi, entity pasti baru
        return journal.toDto();
    }

    @Transactional(readOnly = true)
    public Journal get(Long id) {
        return repo.findWithLinesById(id).map(JournalEntity::toDto)
                .orElseThrow(() -> new NoSuchElementException("Jurnal " + id + " tidak ditemukan"));
    }

    @Transactional(readOnly = true)
    public List<Journal> findAll() {
        return repo.findAllByOrderByIdAsc().stream().map(JournalEntity::toDto).toList();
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
