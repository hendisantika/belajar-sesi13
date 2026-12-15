package id.autochem.hacktiv8.journal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Konfigurasi meniru Kubernetes: APP_VERSION & APP_ENVIRONMENT dari ConfigMap, APP_API_KEY dari Secret,
 * PostgreSQL asli dari Testcontainers (Flyway V1 skema + V2 data contoh). Dilewati bila Docker tidak tersedia.
 */
@SpringBootTest(properties = {"app.version=1.0", "app.environment=k8s", "app.api-key=s3cr3t-lab-key",
        "app.chaos-enabled=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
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
    void flywaySeedJournalsAreListed() throws Exception {
        mvc.perform(get("/api/v1/journals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].number").value("JV-20261201-0001"))
                .andExpect(jsonPath("$[0].description").value("Setoran modal awal"))
                .andExpect(jsonPath("$[0].postedBy").value("flyway-seed"))
                .andExpect(jsonPath("$[0].lines.length()").value(2));
    }

    @Test
    void postJournalReturns201AndUnbalancedReturns422() throws Exception {
        mvc.perform(post("/api/v1/journals").contentType(MediaType.APPLICATION_JSON).content("""
                        {"journalDate":"2026-12-15","description":"Pendapatan jasa",
                         "lines":[{"accountCode":"1101","debit":2500000},{"accountCode":"4101","credit":2500000}]}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number", startsWith("JV-20261215-")))
                .andExpect(jsonPath("$.lines[1].credit").value(2500000));

        // Tersimpan di database: bisa dibaca ulang lewat GET
        mvc.perform(get("/api/v1/journals"))
                .andExpect(jsonPath("$[?(@.description == 'Pendapatan jasa')].total").value(2500000.0));

        mvc.perform(post("/api/v1/journals").contentType(MediaType.APPLICATION_JSON).content("""
                        {"journalDate":"2026-12-15","description":"Salah input",
                         "lines":[{"accountCode":"1101","debit":100},{"accountCode":"4101","credit":90}]}
                        """))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void probesAreUpAndReadinessCanBeToggled() throws Exception {
        mvc.perform(get("/actuator/health/liveness")).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/health/readiness"))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.db.status").value("UP"));

        mvc.perform(post("/api/v1/chaos/readiness/refuse")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isServiceUnavailable());

        mvc.perform(post("/api/v1/chaos/readiness/accept")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }

    @Test
    void openApiDocsDescribeApiAndSwaggerUiIsServed() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("journal-service API"))
                .andExpect(jsonPath("$.info.version").value("1.0"))
                .andExpect(jsonPath("$.paths['/api/v1/journals'].post.responses['422']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/journals/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/info'].get").exists())
                .andExpect(jsonPath("$.paths['/actuator/health']").doesNotExist());
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Swagger UI")));
    }
}
