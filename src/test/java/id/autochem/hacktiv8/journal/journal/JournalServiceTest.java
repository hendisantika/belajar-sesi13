package id.autochem.hacktiv8.journal.journal;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Created by IntelliJ IDEA.
 * Project : belajar-sesi13
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 15/12/26
 * Time: 09.50
 */
class JournalServiceTest {

    @Test
    void balancedJournalIsPosted() {
        JournalService service = new JournalService();
        Journal j = service.post(new PostJournalRequest(LocalDate.of(2026, 12, 15), "Pendapatan jasa", List.of(
                new JournalLine("1101", new BigDecimal("2500000"), null),
                new JournalLine("4101", null, new BigDecimal("2500000")))));

        assertThat(j.id()).isNotNull();
        assertThat(j.number()).startsWith("JV-20261215-");
        assertThat(j.total()).isEqualByComparingTo("2500000");
        assertThat(service.get(j.id())).isEqualTo(j);
    }

    @Test
    void unbalancedJournalIsRejected() {
        assertThatThrownBy(() -> JournalService.validate(List.of(
                new JournalLine("1101", new BigDecimal("100"), null),
                new JournalLine("4101", null, new BigDecimal("90")))))
                .isInstanceOf(JournalValidationException.class)
                .hasMessageContaining("tidak seimbang");
    }

    @Test
    void lineWithDebitAndCreditIsRejected() {
        assertThatThrownBy(() -> JournalService.validate(List.of(
                new JournalLine("1101", BigDecimal.TEN, BigDecimal.TEN),
                new JournalLine("4101", null, BigDecimal.TEN))))
                .isInstanceOf(JournalValidationException.class)
                .hasMessageContaining("debit ATAU kredit");
    }
}
