package id.autochem.hacktiv8.journal.journal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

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
@Entity
@Table(name = "journal_line")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JournalLineEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // BIGSERIAL (Flyway V1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_id")
    private JournalEntity journal;

    @Column(name = "line_no", nullable = false)
    private int lineNo;

    @Column(name = "account_code", nullable = false, length = 20)
    private String accountCode;

    @Column(precision = 19, scale = 2)
    private BigDecimal debit;

    @Column(precision = 19, scale = 2)
    private BigDecimal credit;

    JournalLineEntity(JournalEntity journal, int lineNo, String accountCode, BigDecimal debit, BigDecimal credit) {
        this.journal = journal;
        this.lineNo = lineNo;
        this.accountCode = accountCode;
        this.debit = debit;
        this.credit = credit;
    }
}
