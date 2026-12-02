package br.com.contai.api.shared;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;

import br.com.contai.application.shared.CurrentUser;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

@QuarkusTest
class GlobalExceptionMapperTest {

    @Inject
    CurrentUser currentUser;

    @Test
    void currentUserRetornaUsuarioFixo() {
        Assertions.assertEquals(
                "00000000-0000-0000-0000-000000000001", currentUser.id().toString());
    }

    @Test
    void validacaoRetorna400ComCampos() {
        given().contentType(ContentType.JSON)
                .body("{\"nome\": \"\"}")
                .when()
                .post("/exemplo/validacao")
                .then()
                .statusCode(400)
                .body("status", is(400))
                .body("erro", is("VALIDACAO"))
                .body("campos[0].campo", is("nome"));
    }

    @Test
    void naoEncontradoRetorna404() {
        verificar("/exemplo/nao-encontrado", 404, "NAO_ENCONTRADO", "Conta não encontrada.");
    }

    @Test
    void rotaInexistenteRetorna404() {
        verificar("/exemplo/nada", 404, "NAO_ENCONTRADO", "Recurso não encontrado.");
    }

    @Test
    void regraRetorna422() {
        verificar("/exemplo/regra", 422, "REGRA_DE_NEGOCIO", "Saldo insuficiente.");
    }

    @Test
    void inesperadoRetorna500SemDetalhe() {
        verificar("/exemplo/inesperado", 500, "ERRO_INTERNO", "Ocorreu um erro inesperado.");
    }

    private void verificar(String rota, int status, String erro, String mensagem) {
        given().when()
                .get(rota)
                .then()
                .statusCode(status)
                .body("status", is(status))
                .body("erro", is(erro))
                .body("mensagem", is(mensagem))
                .body("campos", empty());
    }
}
