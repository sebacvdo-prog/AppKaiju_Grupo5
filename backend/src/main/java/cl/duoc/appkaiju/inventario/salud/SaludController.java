package cl.duoc.appkaiju.inventario.salud;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.SQLException;

@RestController
public class SaludController {
    private final DataSource dataSource;

    public SaludController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping("/health")
    public String health() {
        return "OK";
    }

    @GetMapping(value = "/ready", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> ready() {
        try (var conexion = dataSource.getConnection()) {
            if (conexion.isValid(2)) {
                return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body("READY");
            }
        } catch (SQLException exception) {
            // El diagnóstico público no expone errores, direcciones ni credenciales de PostgreSQL.
        }
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .cacheControl(CacheControl.noStore()).body("NOT_READY");
    }
}
