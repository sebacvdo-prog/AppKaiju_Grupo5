package cl.duoc.appkaiju.inventario;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("cloud")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DisponibilidadCloudApiTest {
    private static final PostgresCloudDePruebas POSTGRES = new PostgresCloudDePruebas();
    private static final String TOKEN = PostgresCloudDePruebas.secretoTemporal();

    @LocalServerPort
    private int puerto;

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry registry) {
        POSTGRES.configurar(registry);
        registry.add("KAIJU_API_TOKEN", () -> TOKEN);
    }

    @AfterAll
    static void cerrarPostgres() throws Exception {
        POSTGRES.close();
    }

    @Test
    void readyDetectaLaCaidaRealDePostgresSinInterrumpirHealthNiLaAutorizacion() throws Exception {
        try (var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build()) {
            var disponible = get(http, "/ready");
            assertThat(disponible.statusCode()).isEqualTo(200);
            assertThat(disponible.body()).isEqualTo("READY");
            assertThat(disponible.headers().firstValue("Cache-Control")).contains("no-store");

            POSTGRES.close();

            var noDisponible = get(http, "/ready");
            assertThat(noDisponible.statusCode()).isEqualTo(503);
            assertThat(noDisponible.body()).isEqualTo("NOT_READY");
            assertThat(noDisponible.headers().firstValue("Cache-Control")).contains("no-store");
            var health = get(http, "/health");
            assertThat(health.statusCode()).isEqualTo(200);
            assertThat(health.body()).isEqualTo("OK");
            assertThat(get(http, "/api/v1/productos").statusCode()).isEqualTo(401);
        }
    }

    private HttpResponse<String> get(HttpClient http, String ruta) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + puerto + ruta))
                .timeout(Duration.ofSeconds(10)).GET().build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
