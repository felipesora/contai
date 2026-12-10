package br.com.contai.api.shared.handler;

import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Controller só de teste, que dispara cada tipo de erro tratado pelo {@link GlobalExceptionHandler}. */
@RestController
@RequestMapping("/exemplo")
class ExemploController {

    record Entrada(@NotBlank String nome) {}

    @PostMapping("/validacao")
    void validacao(@RequestBody @Valid Entrada entrada) {}

    @GetMapping("/nao-encontrado")
    String naoEncontrado() {
        throw new RecursoNaoEncontradoException("Conta não encontrada.");
    }

    @GetMapping("/regra")
    String regra() {
        throw new RegraDeNegocioException("Saldo insuficiente.");
    }

    @GetMapping("/inesperado")
    String inesperado() {
        throw new IllegalStateException("detalhe interno");
    }
}
