package cl.duoc.appkaiju.inventario;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.SecureRandom;
import java.util.Base64;

final class PostgresCloudDePruebas implements AutoCloseable {
    private final EmbeddedPostgres postgres;
    private final String password = secretoTemporal();

    PostgresCloudDePruebas() {
        try {
            postgres = EmbeddedPostgres.builder().start();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    void configurar(DynamicPropertyRegistry registry) {
        // Se usa el datasource Hikari de producción, no un bean que lo sustituya.
        registry.add("KAIJU_DB_URL", () -> ((PGSimpleDataSource) postgres.getPostgresDatabase()).getURL());
        registry.add("KAIJU_DB_USER", () -> "postgres");
        // El PostgreSQL temporal usa trust; el valor no vacío verifica el contrato cloud.
        registry.add("KAIJU_DB_PASSWORD", () -> password);
    }

    static String secretoTemporal() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    @Override
    public void close() throws IOException {
        postgres.close();
    }
}
