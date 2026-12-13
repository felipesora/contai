package br.com.contai.infra.usuario.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.stereotype.Component;

/**
 * Lê o access token do cookie access_token, e não do header Authorization (ADR 0018).
 *
 * <p>Nas rotas públicas de auth o cookie é ignorado. Como ele tem Path=/api, o navegador manda o
 * access token também no login e no refresh. Se o token estiver expirado, o filtro devolveria 401
 * antes de chegar ao controller, e um token vencido impediria justamente a renovação.
 */
@Component
public class CookieBearerTokenResolver implements BearerTokenResolver {

    public static final String COOKIE = "access_token";

    private static final Set<String> ROTAS_PUBLICAS =
            Set.of("/api/auth/csrf", "/api/auth/cadastro", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout");

    @Override
    public @Nullable String resolve(HttpServletRequest request) {
        if (ROTAS_PUBLICAS.contains(request.getRequestURI()) || request.getCookies() == null) {
            return null;
        }
        return Arrays.stream(request.getCookies())
                .filter(c -> COOKIE.equals(c.getName()))
                .map(Cookie::getValue)
                .filter(v -> !v.isBlank())
                .findFirst()
                .orElse(null);
    }
}
