package cl.duoc.appkaiju.inventario.seguridad;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenInventarioAuthenticationProviderTest {
    private static final String TOKEN = tokenAleatorio();

    @Test
    void rechazaConfiguracionesSinTokenValido() {
        for (String invalido : Arrays.asList(null, "", "corto", "A".repeat(129), "A".repeat(32) + "=", " ".repeat(32))) {
            assertThatThrownBy(() -> new TokenInventarioAuthenticationProvider(invalido))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("KAIJU_API_TOKEN");
        }
    }

    @Test
    void cloudNoArrancaSinToken() {
        new WebApplicationContextRunner()
                .withUserConfiguration(SeguridadInventarioConfiguration.class)
                .withPropertyValues("spring.profiles.active=cloud", "KAIJU_API_TOKEN=")
                .run(context -> assertThat(context).hasFailed()
                        .getFailure().hasRootCauseInstanceOf(IllegalStateException.class)
                        .hasStackTraceContaining("Configura KAIJU_API_TOKEN"));
    }

    @Test
    void autenticaSinConservarElSecretoEnElResultado() {
        var manager = new ProviderManager(new TokenInventarioAuthenticationProvider(TOKEN));
        var resultado = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated("inventario", TOKEN));
        assertThat(resultado.isAuthenticated()).isTrue();
        assertThat(resultado.getName()).isEqualTo("inventario");
        assertThat(resultado.getCredentials()).isNull();
    }

    @Test
    void rechazaCredencialesAusentesMalformadasOIncorrectas() {
        var provider = new TokenInventarioAuthenticationProvider(TOKEN);
        for (String invalido : Arrays.asList(null, "", "corto", tokenAleatorio(), TOKEN + "=")) {
            assertThatThrownBy(() -> provider.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated("inventario", invalido)))
                    .isInstanceOf(BadCredentialsException.class);
        }
    }

    private static String tokenAleatorio() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
