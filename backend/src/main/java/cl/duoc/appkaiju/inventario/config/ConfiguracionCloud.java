package cl.duoc.appkaiju.inventario.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

import java.util.List;

@Configuration(proxyBeanMethods = false)
@Profile("cloud")
public class ConfiguracionCloud {
    @Bean
    static BeanFactoryPostProcessor validarConexionCloud(Environment environment) {
        // Antes de crear el datasource o ejecutar Flyway; nunca incluir valores en el error.
        return beanFactory -> {
            for (String variable : List.of("KAIJU_DB_URL", "KAIJU_DB_USER", "KAIJU_DB_PASSWORD")) {
                if (!StringUtils.hasText(environment.getProperty(variable))) {
                    throw new IllegalStateException("Configura " + variable + ": obligatoria en el perfil cloud.");
                }
            }
        };
    }
}
