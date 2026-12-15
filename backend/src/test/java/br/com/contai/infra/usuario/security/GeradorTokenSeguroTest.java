package br.com.contai.infra.usuario.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import br.com.contai.domain.usuario.model.RegrasSenha;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class GeradorTokenSeguroTest {

    private final GeradorTokenSeguro gerador = new GeradorTokenSeguro();

    @Test
    void temSempre43CaracteresSoDoAlfabetoSeguroParaCookie() {
        for (int i = 0; i < 1_000; i++) {
            // sem +, / ou = (Base64 comum), que têm significado em cookie e URL
            assertThat(gerador.gerar()).hasSize(43).matches("[A-Za-z0-9_-]{43}");
        }
    }

    @Test
    void decodificadoVoltaATer32Bytes() {
        byte[] bytes = Base64.getUrlDecoder().decode(gerador.gerar());

        assertThat(bytes).hasSize(32);
    }

    @Test
    void naoSeRepete() {
        Set<String> gerados = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            gerados.add(gerador.gerar());
        }

        assertThat(gerados).hasSize(10_000);
    }

    @Test
    void naoSeRepeteComVariasThreadsAoMesmoTempo() {
        // Uma instância só para a aplicação toda: várias requisições geram tokens em paralelo
        List<String> gerados = IntStream.range(0, 10_000)
                .parallel()
                .mapToObj(i -> gerador.gerar())
                .toList();

        assertThat(gerados).doesNotHaveDuplicates();
    }

    @Test
    void nenhumaPosicaoDoTokenFicaFixa() {
        // Pega um erro bobo, como esquecer o nextBytes e codificar um array de zeros só em parte:
        // em 1.000 tokens, cada um dos 32 bytes precisa variar.
        byte[][] tokens = IntStream.range(0, 1_000)
                .mapToObj(i -> Base64.getUrlDecoder().decode(gerador.gerar()))
                .toArray(byte[][]::new);

        for (int posicao = 0; posicao < 32; posicao++) {
            Set<Byte> valores = new HashSet<>();
            for (byte[] token : tokens) {
                valores.add(token[posicao]);
            }
            assertThat(valores).as("byte na posição %d", posicao).hasSizeGreaterThan(1);
        }
    }

    @Test
    void serveDeSenhaTemporaria() {
        // O mesmo gerador cria a senha temporária: ela precisa passar nas regras de senha
        assertThatCode(() -> RegrasSenha.validar(gerador.gerar())).doesNotThrowAnyException();
    }

    @Test
    void oHashDoTokenCabeNaColunaChar64() {
        // O cookie leva o valor puro; o banco guarda só o SHA-256 em hexadecimal
        String token = gerador.gerar();

        assertThat(TokenRenovacao.hashDe(token))
                .hasSize(64)
                .matches("[0-9a-f]{64}")
                .isNotEqualTo(token);
    }
}
