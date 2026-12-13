package br.com.contai.api.shared.handler;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Sobe só a camada web (sem banco), por isso não precisa de Docker. */
// Sem os filtros de segurança: aqui só interessa o formato dos erros; a segurança é testada no AuthIntegracaoTest
@WebMvcTest(ExemploController.class)
@AutoConfigureMockMvc(addFilters = false)
class GlobalExceptionHandlerTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void validacaoRetorna400ComCampos() {
        MvcTestResult resultado = mvc.post()
                .uri("/exemplo/validacao")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"\"}")
                .exchange();

        assertThat(resultado).hasStatus(400);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("VALIDACAO");
        assertThat(resultado).bodyJson().extractingPath("$.campos[0].campo").isEqualTo("nome");
    }

    @Test
    void jsonMalformadoRetorna400() {
        MvcTestResult resultado = mvc.post()
                .uri("/exemplo/validacao")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{")
                .exchange();

        verificar(resultado, 400, "REQUISICAO_INVALIDA", "Requisição inválida.");
    }

    @Test
    void naoEncontradoRetorna404() {
        verificar(mvc.get().uri("/exemplo/nao-encontrado").exchange(), 404, "NAO_ENCONTRADO", "Conta não encontrada.");
    }

    @Test
    void rotaInexistenteRetorna404() {
        verificar(mvc.get().uri("/exemplo/nada").exchange(), 404, "NAO_ENCONTRADO", "Recurso não encontrado.");
    }

    @Test
    void metodoNaoSuportadoRetorna405() {
        verificar(mvc.delete().uri("/exemplo/regra").exchange(), 405, "REQUISICAO_INVALIDA", "Requisição inválida.");
    }

    @Test
    void regraRetorna422() {
        verificar(mvc.get().uri("/exemplo/regra").exchange(), 422, "REGRA_DE_NEGOCIO", "Saldo insuficiente.");
    }

    @Test
    void inesperadoRetorna500SemDetalhe() {
        verificar(mvc.get().uri("/exemplo/inesperado").exchange(), 500, "ERRO_INTERNO", "Ocorreu um erro inesperado.");
    }

    private void verificar(MvcTestResult resultado, int status, String erro, String mensagem) {
        assertThat(resultado).hasStatus(status);
        assertThat(resultado).bodyJson().extractingPath("$.status").isEqualTo(status);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo(erro);
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo(mensagem);
        assertThat(resultado).bodyJson().extractingPath("$.campos").asArray().isEmpty();
    }
}
