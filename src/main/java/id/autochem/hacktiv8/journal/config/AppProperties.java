package id.autochem.hacktiv8.journal.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Created by IntelliJ IDEA.
 * Project : belajar-sesi13
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 15/12/26
 * Time: 09.40
 */
/**
 * Konfigurasi dari luar image (12-factor):
 * <ul>
 *   <li>{@code version}, {@code environment} -> ConfigMap journal-config (APP_VERSION, APP_ENVIRONMENT)</li>
 *   <li>{@code apiKey} -> Secret journal-secret (APP_API_KEY); tidak pernah ditampilkan apa adanya</li>
 * </ul>
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(String version, String environment, String apiKey, boolean chaosEnabled) {
}
