package cl.duoc.appkaiju.inventario.seguridad;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.regex.Pattern;

final class TokenInventarioAuthenticationProvider implements AuthenticationProvider {
    private static final Pattern FORMATO = Pattern.compile("[A-Za-z0-9_-]{32,128}");
    private final byte[] tokenEsperado;

    TokenInventarioAuthenticationProvider(String token) {
        if (token == null || !FORMATO.matcher(token).matches()) {
            throw new IllegalStateException(
                    "Configura KAIJU_API_TOKEN (32-128 caracteres aleatorios base64url) antes de publicar la API.");
        }
        this.tokenEsperado = token.getBytes(StandardCharsets.US_ASCII);
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        if (!(authentication.getCredentials() instanceof String recibido)
                || !FORMATO.matcher(recibido).matches()
                || !MessageDigest.isEqual(tokenEsperado, recibido.getBytes(StandardCharsets.US_ASCII))) {
            throw new BadCredentialsException("Token de inventario inválido.");
        }
        return UsernamePasswordAuthenticationToken.authenticated("inventario", null,
                List.of(new SimpleGrantedAuthority("ROLE_INVENTARIO")));
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
