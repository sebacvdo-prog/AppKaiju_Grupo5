package cl.duoc.appkaiju.inventario;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("cloud")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SeguridadCloudApiTest {
    private static final String RUTA = "/api/v1/productos";
    private static final String TOKEN = tokenAleatorio();
    private static final PostgresCloudDePruebas POSTGRES = new PostgresCloudDePruebas();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @LocalServerPort
    private int puerto;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Environment environment;

    @Autowired
    private TomcatServletWebServerFactory servidor;

    @DynamicPropertySource
    static void configurarToken(DynamicPropertyRegistry registry) {
        registry.add("KAIJU_API_TOKEN", () -> TOKEN);
        registry.add("PORT", () -> "0");
        POSTGRES.configurar(registry);
    }

    @AfterAll
    static void cerrarPostgres() throws Exception {
        POSTGRES.close();
    }

    @Test
    void escuchaCloudEnTodasLasInterfacesYResuelvePort() {
        assertThat(servidor.getAddress().getHostAddress()).isEqualTo("0.0.0.0");
        assertThat(environment.getProperty("PORT")).isEqualTo("0");
        assertThat(environment.getProperty("server.port")).isEqualTo("0");
        assertThat(puerto).isPositive();
    }

    @Test
    void rutaNormalSinTokenDevuelve401YNoInsertaDatos() throws Exception {
        UUID uuid = UUID.randomUUID();
        long productosAntes = totalProductos();
        assertThat(enviar("GET", RUTA, null, null).statusCode()).isEqualTo(401);
        assertThat(enviar("POST", RUTA, alta(uuid), null).statusCode()).isEqualTo(401);
        assertSinInsercion(uuid, productosAntes);
    }

    @Test
    void rechazaTokenIncorrectoYNoInsertaDatos() throws Exception {
        UUID uuid = UUID.randomUUID();
        long productosAntes = totalProductos();
        String incorrecto = tokenAleatorio();
        assertThat(enviar("GET", RUTA, null, incorrecto).statusCode()).isEqualTo(401);
        assertThat(enviar("POST", RUTA, alta(uuid), incorrecto).statusCode()).isEqualTo(401);
        assertSinInsercion(uuid, productosAntes);
    }

    @Test
    void tokenValidoPermiteConsultarYCrearSinSesion() throws Exception {
        UUID uuid = UUID.randomUUID();
        var alta = enviar("POST", RUTA, alta(uuid), TOKEN);
        assertThat(alta.statusCode()).isEqualTo(201);
        assertThat(alta.headers().allValues("Set-Cookie")).isEmpty();
        var consulta = enviar("GET", RUTA + "/" + uuid, null, TOKEN);
        assertThat(consulta.statusCode()).isEqualTo(200);
        assertThat(consulta.body()).contains(uuid.toString());
        assertThat(consulta.headers().allValues("Set-Cookie")).isEmpty();
        // Una solicitud autenticada no autentica las solicitudes posteriores del mismo cliente.
        assertThat(enviar("GET", RUTA, null, null).statusCode()).isEqualTo(401);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api;review/v1/productos", "/api/v1;review/productos",
            "/api%3Breview/v1/productos", "/api/v1%3breview/productos",
            "/api//v1/productos", "/api/v1/./productos"})
    void firewallRechazaConsultasAmbiguasInclusoConToken(String ruta) throws Exception {
        assertThat(enviar("GET", ruta, null, null).statusCode()).isEqualTo(400);
        assertThat(enviar("GET", ruta, null, TOKEN).statusCode()).isEqualTo(400);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api;review/v1/productos", "/api/v1;review/productos"})
    void firewallRechazaAltasAmbiguasYNoModificaDatos(String ruta) throws Exception {
        UUID uuid = UUID.randomUUID();
        long productosAntes = totalProductos();
        assertThat(enviar("POST", ruta, alta(uuid), null).statusCode()).isEqualTo(400);
        assertThat(enviar("POST", ruta, alta(uuid), TOKEN).statusCode()).isEqualTo(400);
        assertSinInsercion(uuid, productosAntes);
    }

    @Test
    void solamenteGetHealthYReadySonPublicos() throws Exception {
        var health = enviar("GET", "/health", null, null);
        assertThat(health.statusCode()).isEqualTo(200);
        assertThat(health.body()).isEqualTo("OK");
        assertThat(enviar("GET", "/health", null, "incorrecto").statusCode()).isEqualTo(200);
        assertThat(enviar("GET", "/ready", null, null).statusCode()).isEqualTo(200);
        assertThat(enviar("GET", "/ready", null, "incorrecto").statusCode()).isEqualTo(200);
        for (String ruta : List.of("/health", "/ready")) {
            for (String metodo : List.of("HEAD", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")) {
                assertThat(enviar(metodo, ruta, null, null).statusCode()).isEqualTo(401);
            }
        }
        for (String ruta : List.of("/", "/health/", "/ready/", "/error", "/login", "/logout", "/otro-endpoint")) {
            assertThat(enviar("GET", ruta, null, null).statusCode()).isEqualTo(401);
        }
    }

    @Test
    void todosLosMetodosDelInventarioExigenToken() throws Exception {
        String producto = RUTA + "/" + UUID.randomUUID();
        for (String metodo : List.of("GET", "PUT", "DELETE", "PATCH", "OPTIONS")) {
            assertThat(enviar(metodo, producto, null, null).statusCode()).isEqualTo(401);
        }
        assertThat(enviar("POST", producto + "/ajustes-stock", "{}", null).statusCode()).isEqualTo(401);
    }

    @Test
    void rechazaCabecerasDeTokenDuplicadas() throws Exception {
        var request = HttpRequest.newBuilder(uri(RUTA)).timeout(Duration.ofSeconds(10))
                .header("X-Kaiju-Token", TOKEN)
                .header("X-Kaiju-Token", tokenAleatorio())
                .GET().build();
        assertThat(http.send(request, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String cuerpo, String token) throws Exception {
        var request = HttpRequest.newBuilder(uri(ruta)).timeout(Duration.ofSeconds(10));
        if (token != null) {
            request.header("X-Kaiju-Token", token);
        }
        if (cuerpo != null) {
            request.header("Content-Type", "application/json");
        }
        request.method(metodo, cuerpo == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(cuerpo));
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String ruta) {
        // URI directa: el cliente no elimina los segmentos ambiguos antes de enviarlos a Tomcat.
        return URI.create("http://127.0.0.1:" + puerto + ruta);
    }

    private long totalProductos() {
        return jdbc.queryForObject("SELECT count(*) FROM productos", Long.class);
    }

    private void assertSinInsercion(UUID uuid, long productosAntes) {
        assertThat(totalProductos()).isEqualTo(productosAntes);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM productos WHERE uuid = ?", Long.class, uuid)).isZero();
    }

    private static String alta(UUID uuid) {
        return """
                {"uuid":"%s","nombre":"Prueba de seguridad","categoria":"Prueba",
                 "ubicacion":"Temporal","stock":1,"stockMinimo":0}
                """.formatted(uuid);
    }

    private static String tokenAleatorio() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
