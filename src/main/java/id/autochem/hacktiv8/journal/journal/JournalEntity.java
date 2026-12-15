package id.autochem.hacktiv8.journal.journal;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Created by IntelliJ IDEA.
 * Project : belajar-sesi13
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 15/12/26
 * Time: 09.33
 */
/**
 * Tabel journal_entry (skema dari Flyway V1). ID diambil lebih dulu dari journal_entry_seq oleh
 * {@link JournalService}, sehingga nomor jurnal (JV-yyyyMMdd-0001) sudah lengkap saat INSERT.
 */
@Entity
@Table(name = "journal_entry")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JournalEntity {

    @Id
    private Long id;

    @Column(nullable = false, length = 30)
    private String number;

    @Column(name = "journal_date", nullable = false)
    private LocalDate journalDate;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal total;

    @Column(name = "posted_at", nullable = false)
    private Instant postedAt;

    /** Nama Pod yang menerima POST: bukti semua replika berbagi database yang sama. */
    @Column(name = "posted_by", nullable = false, length = 100)
    private String postedBy;

    @OneToMany(mappedBy = "journal", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineNo")
    private List<JournalLineEntity> lines = new ArrayList<>();

    public JournalEntity(Long id, String number, LocalDate journalDate, String description, BigDecimal total,
                         String postedBy) {
        this.id = id;
        this.number = number;
        this.journalDate = journalDate;
        this.description = description;
        this.total = total;
        this.postedBy = postedBy;
        this.postedAt = Instant.now();
    }

    void addLine(JournalLine line) {
        lines.add(new JournalLineEntity(this, lines.size() + 1, line.accountCode(), line.debit(), line.credit()));
    }

    Journal toDto() {
        List<JournalLine> dtoLines = lines.stream()
                .map(l -> new JournalLine(l.getAccountCode(), l.getDebit(), l.getCredit()))
                .toList();
        return new Journal(id, number, journalDate, description, dtoLines, total, postedAt, postedBy);
    }
}
