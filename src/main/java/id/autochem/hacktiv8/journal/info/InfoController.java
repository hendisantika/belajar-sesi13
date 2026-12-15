package id.autochem.hacktiv8.journal.info;

import id.autochem.hacktiv8.journal.config.AppProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * Created by IntelliJ IDEA.
 * Project : belajar-sesi13
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 15/12/26
 * Time: 09.42
 */
/**
 * Bukti deployment: versi (berubah saat rolling update / rollback), nama Pod (berganti-ganti saat
 * Service membagi request antar replika), dan apakah Secret sudah tersuntik (tanpa membocorkan nilainya).
 */
@Tag(name = "Info", description = "Bukti deployment: versi, Pod, ConfigMap & Secret")
@RestController
@RequestMapping("/api/v1/info")
@RequiredArgsConstructor
public class InfoController {

    private static final Instant STARTED_AT = Instant.now();

    private final AppProperties props;

    @Operation(summary = "Versi, environment, nama Pod, dan status Secret (ter-mask)")
    @GetMapping
    public AppInfo info() {
        String pod = System.getenv().getOrDefault("HOSTNAME", "local");
        String key = props.apiKey();
        boolean secretConfigured = key != null && !key.isBlank();
        return new AppInfo("journal-service", props.version(), props.environment(), pod,
                secretConfigured, secretConfigured ? mask(key) : null, STARTED_AT);
    }

    /** "s3cr3t-lab-key" -> "s3************" : cukup untuk memastikan Secret yang benar terpasang. */
    static String mask(String value) {
        return value.length() <= 2 ? "**" : value.substring(0, 2) + "*".repeat(value.length() - 2);
    }

    public record AppInfo(String app, String version, String environment, String pod, boolean secretConfigured,
                          String apiKeyMasked, Instant startedAt) {
    }
}
