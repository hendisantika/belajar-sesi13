package id.autochem.hacktiv8.journal.journal;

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
/** Aturan double entry dilanggar -> HTTP 422. */
public class JournalValidationException extends RuntimeException {

    public JournalValidationException(String message) {
        super(message);
    }
}
