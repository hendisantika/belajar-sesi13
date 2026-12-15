package id.autochem.hacktiv8.journal.journal;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/**
 * Created by IntelliJ IDEA.
 * Project : belajar-sesi13
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 15/12/26
 * Time: 09.34
 */
public interface JournalRepository extends JpaRepository<JournalEntity, Long> {

    /** EntityGraph: jurnal + baris diambil sekaligus (hindari N+1 query). */
    @EntityGraph(attributePaths = "lines")
    List<JournalEntity> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = "lines")
    Optional<JournalEntity> findWithLinesById(Long id);

    /** ID berikutnya dari sequence: aman dipakai bersamaan oleh banyak replika (nextval tidak pernah ganda). */
    @Query(value = "SELECT nextval('journal_entry_seq')", nativeQuery = true)
    long nextId();
}
