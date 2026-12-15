package br.com.contai.api.shared.handler;

import br.com.contai.api.shared.dto.CampoErro;
import br.com.contai.api.shared.dto.ErroResponse;
import br.com.contai.application.usuario.exception.AcessoBloqueadoException;
import br.com.contai.application.usuario.exception.CredenciaisInvalidasException;
import br.com.contai.application.usuario.exception.SessaoInvalidaException;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ElementKind;
import jakarta.validation.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Converte toda exceção da API no JSON padrão {@link ErroResponse}. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Corpo da requisição anotado com {@code @Valid} que falhou na validação. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErroResponse> corpoInvalido(MethodArgumentNotValidException e) {
        List<CampoErro> campos = e.getBindingResult().getFieldErrors().stream()
                .map(f -> new CampoErro(f.getField(), f.getDefaultMessage()))
                .toList();
        return validacao(campos);
    }

    /** Parâmetros do método (path, query) com anotações de validação. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErroResponse> parametroInvalido(HandlerMethodValidationException e) {
        List<CampoErro> campos = e.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream()
                        .map(erro ->
                                new CampoErro(r.getMethodParameter().getParameterName(), erro.getDefaultMessage())))
                .toList();
        return validacao(campos);
    }

    /** Validação feita fora do controller (por exemplo, num service com {@code @Validated}). */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErroResponse> violacao(ConstraintViolationException e) {
        // Retorno inválido é bug nosso, não erro do cliente
        if (e.getConstraintViolations().stream().anyMatch(this::ehRetorno)) {
            return inesperado(e);
        }
        List<CampoErro> campos = e.getConstraintViolations().stream()
                .map(v -> new CampoErro(nomeDoCampo(v), v.getMessage()))
                .toList();
        return validacao(campos);
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ResponseEntity<ErroResponse> naoEncontrado(RecursoNaoEncontradoException e) {
        return resposta(404, "NAO_ENCONTRADO", e.getMessage(), List.of());
    }

    @ExceptionHandler(RegraDeNegocioException.class)
    public ResponseEntity<ErroResponse> regra(RegraDeNegocioException e) {
        return resposta(422, "REGRA_DE_NEGOCIO", e.getMessage(), List.of());
    }

    /** Rota que não existe. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErroResponse> rotaInexistente(NoResourceFoundException e) {
        return resposta(404, "NAO_ENCONTRADO", "Recurso não encontrado.", List.of());
    }

    /** JSON malformado ou parâmetro com tipo errado (ex.: texto onde se espera número). */
    @ExceptionHandler({HttpMessageNotReadableException.class, TypeMismatchException.class})
    public ResponseEntity<ErroResponse> requisicaoMalformada(Exception e) {
        return resposta(400, "REQUISICAO_INVALIDA", "Requisição inválida.", List.of());
    }

    @ExceptionHandler(CredenciaisInvalidasException.class)
    public ResponseEntity<ErroResponse> credenciais(CredenciaisInvalidasException e) {
        return resposta(401, "NAO_AUTENTICADO", "E-mail ou senha inválidos.", List.of());
    }

    @ExceptionHandler(SessaoInvalidaException.class)
    public ResponseEntity<ErroResponse> sessaoInvalida(SessaoInvalidaException e) {
        return resposta(401, "NAO_AUTENTICADO", "Sessão inválida. Entre novamente.", List.of());
    }

    @ExceptionHandler(AcessoBloqueadoException.class)
    public ResponseEntity<ErroResponse> bloqueado(AcessoBloqueadoException e) {
        return resposta(403, "ACESSO_BLOQUEADO", "Acesso bloqueado", List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErroResponse> inesperado(Exception e) {
        // Exceções do Spring MVC (405, 415...) já sabem o próprio status
        if (e instanceof ErrorResponse erroSpring) {
            int status = erroSpring.getStatusCode().value();
            if (status >= 400 && status < 500) {
                return resposta(status, "REQUISICAO_INVALIDA", "Requisição inválida.", List.of());
            }
        }
        LOG.error("Erro inesperado", e);
        return resposta(500, "ERRO_INTERNO", "Ocorreu um erro inesperado.", List.of());
    }

    private ResponseEntity<ErroResponse> validacao(List<CampoErro> campos) {
        return resposta(400, "VALIDACAO", "Há campos inválidos.", campos);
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

    private ResponseEntity<ErroResponse> resposta(int status, String erro, String mensagem, List<CampoErro> campos) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ErroResponse(status, erro, mensagem, campos));
    }
}
