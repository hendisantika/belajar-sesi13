package id.autochem.hacktiv8.journal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Konfigurasi meniru Kubernetes: APP_VERSION & APP_ENVIRONMENT dari ConfigMap, APP_API_KEY dari Secret.
 */
@SpringBootTest(properties = {"app.version=1.0", "app.environment=k8s", "app.api-key=s3cr3t-lab-key",
        "app.chaos-enabled=true"})
@AutoConfigureMockMvc
class JournalServiceApplicationTests {

    @Autowired
    MockMvc mvc;

    @Test
    void infoShowsConfigMapValuesAndMaskedSecret() throws Exception {
        mvc.perform(get("/api/v1/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value("1.0"))
                .andExpect(jsonPath("$.environment").value("k8s"))
                .andExpect(jsonPath("$.secretConfigured").value(true))
                .andExpect(jsonPath("$.apiKeyMasked").value("s3************"));
    }

    @Test
    void seededJournalsAreListed() throws Exception {
        mvc.perform(get("/api/v1/journals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].description").value("Setoran modal awal"));
    }

    @Test
    void postJournalReturns201AndUnbalancedReturns422() throws Exception {
        mvc.perform(post("/api/v1/journals").contentType(MediaType.APPLICATION_JSON).content("""
                        {"journalDate":"2026-12-15","description":"Pendapatan jasa",
                         "lines":[{"accountCode":"1101","debit":2500000},{"accountCode":"4101","credit":2500000}]}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number", startsWith("JV-20261215-")));

        mvc.perform(post("/api/v1/journals").contentType(MediaType.APPLICATION_JSON).content("""
                        {"journalDate":"2026-12-15","description":"Salah input",
                         "lines":[{"accountCode":"1101","debit":100},{"accountCode":"4101","credit":90}]}
                        """))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void probesAreUpAndReadinessCanBeToggled() throws Exception {
        mvc.perform(get("/actuator/health/liveness")).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/health/readiness")).andExpect(jsonPath("$.status").value("UP"));

        mvc.perform(post("/api/v1/chaos/readiness/refuse")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isServiceUnavailable());

        mvc.perform(post("/api/v1/chaos/readiness/accept")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }
}
