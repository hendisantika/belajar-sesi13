package id.autochem.hacktiv8.journal.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Created by IntelliJ IDEA.
 * Project : belajar-sesi13
 * User: hendisantika
 * Email: hendisantika@gmail.com
 * Telegram : @hendisantika34
 * Link : s.id/hendisantika
 * Date: 15/12/26
 * Time: 12.56
 */
/**
 * Info OpenAPI untuk Swagger UI ({@code /swagger-ui.html}). Versi diambil dari {@code APP_VERSION}
 * (ConfigMap / build-arg image), jadi ikut berubah saat rolling update dan rollback.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI journalOpenApi(AppProperties props) {
        return new OpenAPI().info(new Info()
                .title("journal-service API")
                .description("""
                        Lab Sesi 13 - Kubernetes, Messaging & Hybrid-Cloud Deployment: posting jurnal akuntansi
                        (debit = kredit) yang disimpan di PostgreSQL. Environment: %s.""".formatted(props.environment()))
                .version(props.version())
                .contact(new Contact().name("hendisantika").url("https://github.com/hendisantika/belajar-sesi13"))
                .license(new License().name("Untuk belajar")));
    }
}
