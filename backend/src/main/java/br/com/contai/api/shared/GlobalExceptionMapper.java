package br.com.contai.api.shared;

import br.com.contai.domain.shared.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.RegraDeNegocioException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ElementKind;
import jakarta.validation.Path;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

public class GlobalExceptionMapper {

    private static final Logger LOG = Logger.getLogger(GlobalExceptionMapper.class);

    @ServerExceptionMapper
    public Response validacao(ConstraintViolationException e) {
        if (e.getConstraintViolations().stream().anyMatch(this::ehRetorno)) {
            return inesperado(e);
        }
        List<CampoErro> campos = e.getConstraintViolations().stream()
                .map(v -> new CampoErro(nomeDoCampo(v), v.getMessage()))
                .toList();
        return resposta(400, "VALIDACAO", "Há campos inválidos.", campos);
    }

    @ServerExceptionMapper
    public Response naoEncontrado(RecursoNaoEncontradoException e) {
        return resposta(404, "NAO_ENCONTRADO", e.getMessage(), List.of());
    }

    @ServerExceptionMapper
    public Response regra(RegraDeNegocioException e) {
        return resposta(422, "REGRA_DE_NEGOCIO", e.getMessage(), List.of());
    }

    @ServerExceptionMapper
    public Response http(WebApplicationException e) {
        int status = e.getResponse().getStatus();
        if (status >= 500) {
            return inesperado(e);
        }
        if (status < 400) {
            return e.getResponse();
        }
        if (status == 404) {
            return resposta(404, "NAO_ENCONTRADO", "Recurso não encontrado.", List.of());
        }
        return resposta(status, "REQUISICAO_INVALIDA", "Requisição inválida.", List.of());
    }

    @ServerExceptionMapper
    public Response inesperado(Throwable e) {
        LOG.error("Erro inesperado", e);
        return resposta(500, "ERRO_INTERNO", "Ocorreu um erro inesperado.", List.of());
    }

    private boolean ehRetorno(ConstraintViolation<?> violacao) {
        for (Path.Node no : violacao.getPropertyPath()) {
            if (no.getKind() == ElementKind.RETURN_VALUE) {
                return true;
            }
        }
        return false;
    }

    private String nomeDoCampo(ConstraintViolation<?> violacao) {
        String nome = "";
        for (Path.Node no : violacao.getPropertyPath()) {
            nome = no.getName();
        }
        return nome;
    }

    private Response resposta(int status, String erro, String mensagem, List<CampoErro> campos) {
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ErroResponse(status, erro, mensagem, campos))
                .build();
    }
}
