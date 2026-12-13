package cl.duoc.appkaiju.inventario;

import cl.duoc.appkaiju.inventario.config.ConfiguracionCloud;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.StandardEnvironment;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConfiguracionCloudTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(context -> {
                // Las pruebas no leen credenciales ni configuración del equipo que ejecuta Maven.
                var sources = context.getEnvironment().getPropertySources();
                sources.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
                sources.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
            })
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(ConfiguracionCloud.class);

    @ParameterizedTest
    @ValueSource(strings = {"KAIJU_DB_URL", "KAIJU_DB_USER", "KAIJU_DB_PASSWORD"})
    void cloudRechazaCadaVariableAusenteAunqueExistanVariablesNativasDeRailway(String variable) {
        var properties = variablesCloud();
        properties.remove(variable);
        properties.put("DATABASE_URL", "postgresql://postgres.railway.internal:5432/pruebas");
        properties.put("PGHOST", "postgres.railway.internal");
        // Tampoco se puede eludir el contrato KAIJU_DB_* con propiedades Spring alternativas.
        properties.put("spring.datasource.url", "jdbc:postgresql://otro.railway.internal:5432/pruebas");
        runner.withPropertyValues(comoPropiedades(properties)).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).isInstanceOf(IllegalStateException.class)
                    .hasMessage("Configura " + variable + ": obligatoria en el perfil cloud.");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"KAIJU_DB_URL", "KAIJU_DB_USER", "KAIJU_DB_PASSWORD"})
    void cloudRechazaCadaVariableVaciaOConEspacios(String variable) {
        for (String vacio : new String[]{"", "   "}) {
            var properties = variablesCloud();
            properties.put(variable, vacio);
            runner.withPropertyValues(comoPropiedades(properties)).run(context -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).hasMessageContaining(variable)
                        .hasMessageNotContaining("jdbc:postgresql:");
            });
        }
    }

    @Test
    void cloudCargaLasVariablesJDBCYResuelveAddressPortYTimeouts() {
        runner.withPropertyValues(comoPropiedades(variablesCloud())).run(context -> {
            assertThat(context).hasNotFailed();
            var env = context.getEnvironment();
            assertThat(env.getProperty("spring.datasource.url"))
                    .isEqualTo("jdbc:postgresql://postgres.railway.internal:5432/pruebas");
            assertThat(env.getProperty("spring.datasource.username")).isEqualTo("pruebas");
            assertThat(env.getProperty("spring.datasource.password"))
                    .isEqualTo(env.getProperty("KAIJU_DB_PASSWORD"));
            assertThat(env.getProperty("server.address")).isEqualTo("0.0.0.0");
            assertThat(env.getProperty("server.port")).isEqualTo("43210");
            assertThat(env.getProperty("spring.datasource.hikari.connection-timeout")).isEqualTo("3000");
            assertThat(env.getProperty("spring.datasource.hikari.validation-timeout")).isEqualTo("1000");
        });
    }

    @Test
    void localConservaLaUrlYLaEscuchaPredeterminadas() {
        runner.withPropertyValues("spring.profiles.active=local").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getEnvironment().getProperty("spring.datasource.url"))
                    .isEqualTo("jdbc:postgresql://localhost:5432/kaiju_inventory");
            assertThat(context.getEnvironment().getProperty("server.address")).isEqualTo("127.0.0.1");
            assertThat(context.getEnvironment().getProperty("server.port")).isEqualTo("8080");
            assertThat(context).doesNotHaveBean(ConfiguracionCloud.class);
        });
    }

    private static Map<String, String> variablesCloud() {
        var variables = new LinkedHashMap<String, String>();
        variables.put("spring.profiles.active", "cloud");
        variables.put("KAIJU_DB_URL", "jdbc:postgresql://postgres.railway.internal:5432/pruebas");
        variables.put("KAIJU_DB_USER", "pruebas");
        variables.put("KAIJU_DB_PASSWORD", PostgresCloudDePruebas.secretoTemporal());
        variables.put("PORT", "43210");
        return variables;
    }

    private static String[] comoPropiedades(Map<String, String> variables) {
        return variables.entrySet().stream().map(entry -> entry.getKey() + "=" + entry.getValue())
                .toArray(String[]::new);
    }
}
