package br.com.contai.api.usuario;

import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class CookiesSessao {

    static final String ACCESS = "access_token";
    static final String REFRESH = "refresh_token";

    private static final Duration VALIDADE_ACCESS = Duration.ofMinutes(15);
    private static final Duration VALIDADE_REFRESH = Duration.ofDays(30);

    private final boolean secure;

    public CookiesSessao(@Value("${contai.cookies.secure:true}") boolean secure) {
        this.secure = secure;
    }

    public void gravar(HttpServletResponse response, String accessToken, String refreshToken) {
        adicionar(response, access(accessToken, VALIDADE_ACCESS));
        adicionar(response, refresh(refreshToken, VALIDADE_REFRESH));
    }

    public void apagar(HttpServletResponse response) {
        adicionar(response, access("", Duration.ZERO));
        adicionar(response, refresh("", Duration.ZERO));
    }

    private ResponseCookie access(String valor, Duration maxAge) {
        return ResponseCookie.from(ACCESS, valor)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/api")
                .maxAge(maxAge)
                .build();
    }

    private ResponseCookie refresh(String valor, Duration maxAge) {
        return ResponseCookie.from(REFRESH, valor)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(maxAge)
                .build();
    }

    private static void adicionar(HttpServletResponse response, ResponseCookie cookie) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
