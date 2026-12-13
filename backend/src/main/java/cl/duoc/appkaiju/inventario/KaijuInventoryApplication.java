package cl.duoc.appkaiju.inventario;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class KaijuInventoryApplication {
    public static void main(String[] args) {
        SpringApplication.run(KaijuInventoryApplication.class, args);
    }
}
