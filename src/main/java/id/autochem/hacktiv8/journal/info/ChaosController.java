package id.autochem.hacktiv8.journal.info;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.LivenessState;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Created by IntelliJ IDEA.
 * Project : belajar-sesi13
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 15/12/26
 * Time: 09.43
 */
/**
 * Khusus lab (APP_CHAOS_ENABLED=true): simulasi Pod "hang" / "belum siap" untuk melihat efek probe.
 * <ul>
 *   <li>liveness BROKEN  -> livenessProbe gagal -> kubelet me-restart container (RESTARTS bertambah)</li>
 *   <li>readiness REFUSING -> readinessProbe gagal -> Pod 0/1 Ready, dikeluarkan dari endpoint Service</li>
 * </ul>
 */
@Tag(name = "Chaos (lab)", description = "Simulasi probe gagal; hanya aktif bila APP_CHAOS_ENABLED=true")
@Slf4j
@RestController
@RequestMapping("/api/v1/chaos")
@RequiredArgsConstructor
@ConditionalOnBooleanProperty(name = "app.chaos-enabled")
public class ChaosController {

    private final ApplicationEventPublisher events;

    @Operation(summary = "Liveness BROKEN: kubelet akan me-restart container")
    @PostMapping("/liveness/broken")
    public Map<String, String> breakLiveness() {
        log.warn("CHAOS: liveness -> BROKEN, container akan di-restart oleh kubelet");
        AvailabilityChangeEvent.publish(events, this, LivenessState.BROKEN);
        return Map.of("liveness", "BROKEN");
    }

    @Operation(summary = "Readiness REFUSING_TRAFFIC: Pod keluar dari endpoint Service")
    @PostMapping("/readiness/refuse")
    public Map<String, String> refuseTraffic() {
        log.warn("CHAOS: readiness -> REFUSING_TRAFFIC, Pod keluar dari endpoint Service");
        AvailabilityChangeEvent.publish(events, this, ReadinessState.REFUSING_TRAFFIC);
        return Map.of("readiness", "REFUSING_TRAFFIC");
    }

    @Operation(summary = "Readiness ACCEPTING_TRAFFIC: Pod menerima traffic lagi")
    @PostMapping("/readiness/accept")
    public Map<String, String> acceptTraffic() {
        AvailabilityChangeEvent.publish(events, this, ReadinessState.ACCEPTING_TRAFFIC);
        return Map.of("readiness", "ACCEPTING_TRAFFIC");
    }
}
