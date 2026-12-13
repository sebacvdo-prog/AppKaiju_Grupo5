package cl.duoc.appkaiju.inventario.seguridad;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.AuthenticationFilter;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.firewall.StrictHttpFirewall;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;

import java.io.IOException;
import java.util.Collections;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SeguridadInventarioConfiguration {
    @Bean
    @Profile("cloud")
    AuthenticationManager autenticacionInventario(@Value("${KAIJU_API_TOKEN:}") String token) {
        return new ProviderManager(new TokenInventarioAuthenticationProvider(token));
    }

    @Bean
    @Profile("cloud")
    StrictHttpFirewall firewallCloud() {
        // Se conservan todas las restricciones predeterminadas, incluidos los puntos y coma.
        return new StrictHttpFirewall();
    }

    @Bean
    @Profile("cloud")
    WebSecurityCustomizer seguridadWebCloud(StrictHttpFirewall firewall) {
        return web -> web.httpFirewall(firewall).requestRejectedHandler((request, response, exception) ->
                responderProblema(response, HttpServletResponse.SC_BAD_REQUEST, "Solicitud rechazada"));
    }

    @Bean
    @Profile("cloud")
    SecurityFilterChain seguridadCloud(HttpSecurity http, AuthenticationManager autenticacion) throws Exception {
        var diagnosticosPublicos = new OrRequestMatcher(
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/health"),
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/ready"));
        var repositorio = new RequestAttributeSecurityContextRepository();
        AuthenticationEntryPoint noAutorizado = (request, response, exception) ->
                responderProblema(response, HttpServletResponse.SC_UNAUTHORIZED, "Acceso no autorizado");

        // Solo forma parte de SecurityFilterChain: no es un bean ni un filtro servlet adicional.
        var filtro = new AuthenticationFilter(autenticacion, request -> {
            var cabeceras = Collections.list(request.getHeaders("X-Kaiju-Token"));
            if (cabeceras.isEmpty()) {
                return null;
            }
            if (cabeceras.size() != 1) {
                throw new BadCredentialsException("Envía una única cabecera de autenticación.");
            }
            return UsernamePasswordAuthenticationToken.unauthenticated("inventario", cabeceras.getFirst());
        });
        filtro.setRequestMatcher(new NegatedRequestMatcher(diagnosticosPublicos));
        filtro.setSecurityContextRepository(repositorio);
        filtro.setFailureHandler((request, response, exception) -> noAutorizado.commence(request, response, exception));
        filtro.setSuccessHandler(new AuthenticationSuccessHandler() {
            @Override
            public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                                Authentication authentication) {
                // AuthenticationFilter utiliza la variante con FilterChain para continuar la solicitud.
            }

            @Override
            public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                                FilterChain chain, Authentication authentication)
                    throws IOException, ServletException {
                chain.doFilter(request, response);
            }
        });

        return apiSinSesion(http)
                .authenticationManager(autenticacion)
                .securityContext(context -> context.securityContextRepository(repositorio))
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(noAutorizado))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(diagnosticosPublicos).permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(filtro, AnonymousAuthenticationFilter.class)
                .build();
    }

    @Bean
    @Profile("!cloud")
    SecurityFilterChain seguridadLocal(HttpSecurity http) throws Exception {
        return apiSinSesion(http)
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .build();
    }

    private static HttpSecurity apiSinSesion(HttpSecurity http) throws Exception {
        // La API no autentica mediante cookies ni sesiones; el token se envía en cada solicitud.
        return http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    }

    private static void responderProblema(HttpServletResponse response, int status, String titulo) throws IOException {
        response.setStatus(status);
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/problem+json;charset=UTF-8");
        response.getWriter().write("{\"title\":\"" + titulo + "\",\"status\":" + status + "}");
    }
}
