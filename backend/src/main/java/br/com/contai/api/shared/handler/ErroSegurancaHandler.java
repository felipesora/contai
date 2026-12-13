package br.com.contai.api.shared.handler;

import br.com.contai.api.shared.dto.ErroResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * 401 e 403 gerados nos filtros do Spring Security, no mesmo JSON do GlobalExceptionHandler. Erros de
 * filtro não passam pelo @RestControllerAdvice, que só vê o que acontece dentro dos controllers.
 */
@Component
public class ErroSegurancaHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper jsonMapper;

    public ErroSegurancaHandler(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        escrever(response, new ErroResponse(401, "NAO_AUTENTICADO", "Sessão inválida. Entre novamente.", List.of()));
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        String mensagem = (e instanceof CsrfException)
                ? "Token CSRF ausente ou inválido."
                : "Você não tem acesso a este recurso.";
        escrever(response, new ErroResponse(403, "ACESSO_NEGADO", mensagem, List.of()));
    }

    private void escrever(HttpServletResponse response, ErroResponse corpo) throws IOException {
        response.setStatus(corpo.status());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        jsonMapper.writeValue(response.getOutputStream(), corpo);
    }
}
