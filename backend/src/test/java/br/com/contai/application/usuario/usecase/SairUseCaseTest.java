package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.exception.SessaoInvalidaException;
import br.com.contai.domain.usuario.model.ResultadoUsoToken;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Testes unitários do SairUseCase, com as portas simuladas em memória. */
class SairUseCaseTest {

    private final RelogioAjustavel relogio = new RelogioAjustavel(Instant.parse("2026-12-10T12:00:00Z"));
    private final UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
    private final TokenRenovacaoRepositoryEmMemoria tokens = new TokenRenovacaoRepositoryEmMemoria();

    private final GeradorTokenSequencial gerador = new GeradorTokenSequencial();
    private final EmissorAccessTokenFalso emissor = new EmissorAccessTokenFalso();
    private final AbridorDeSessao abridor = new AbridorDeSessao(gerador, tokens, emissor, relogio);
    private final RenovarSessaoUseCase renovar = new RenovarSessaoUseCase(tokens, usuarios, gerador, emissor, relogio);
    private final SairUseCase sair = new SairUseCase(tokens, relogio);

    private Usuario usuario;

    @BeforeEach
    void cadastrarUsuarioAprovado() {
        usuario = Usuario.cadastrar("Ana", "ana@email.com", "hash", relogio);
        usuario.aprovar(UUID.randomUUID(), relogio);
        usuarios.salvar(usuario);
    }

    /** Simula o login: devolve o valor puro do refresh token, como no cookie. */
    private String login() {
        return abridor.abrir(usuario).refreshToken();
    }

    private TokenRenovacao guardado(String valor) {
        return tokens.buscarPorHash(TokenRenovacao.hashDe(valor)).orElseThrow();
    }

    @Nested
    class Revoga {

        @Test
        void tokenApresentadoFicaRevogado() {
            String valor = login();

            sair.executar(valor);

            assertThat(guardado(valor).getRevogadoEm()).isEqualTo(Instant.now(relogio));
        }

        @Test
        void revogaAFamiliaInteiraEMantemORevogadoEmDosAntigos() {
            String antigo = login();
            Instant rotacaoEm = Instant.now(relogio);
            String atual = renovar.executar(antigo).refreshToken();
            relogio.avancar(Duration.ofMinutes(5));

            sair.executar(atual);

            assertThat(guardado(atual).getRevogadoEm()).isEqualTo(Instant.now(relogio));
            assertThat(guardado(antigo).getRevogadoEm()).isEqualTo(rotacaoEm);
        }

        @Test
        void depoisDoLogoutNaoDaParaRenovar() {
            String valor = login();

            sair.executar(valor);

            assertThatThrownBy(() -> renovar.executar(valor)).isInstanceOf(SessaoInvalidaException.class);
        }
    }

    @Nested
    class SoEstaSessao {

        @Test
        void outroLoginDoMesmoUsuarioContinuaValendo() {
            String estaSessao = login();
            String outraSessao = login();

            sair.executar(estaSessao);

            assertThat(guardado(outraSessao).avaliarUso(relogio)).isEqualTo(ResultadoUsoToken.VALIDO);
            assertThat(renovar.executar(outraSessao).refreshToken()).isNotNull();
        }
    }

    @Nested
    class Idempotente {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"  ", "token-que-nunca-existiu"})
        void tokenAusenteOuDesconhecidoNaoLancaNemRevogaNada(String valor) {
            String outraSessao = login();

            assertThatCode(() -> sair.executar(valor)).doesNotThrowAnyException();

            assertThat(guardado(outraSessao).getRevogadoEm()).isNull();
        }

        @Test
        void sairDuasVezesNaoLancaEMantemOPrimeiroRevogadoEm() {
            String valor = login();
            sair.executar(valor);
            Instant primeiroLogout = Instant.now(relogio);
            relogio.avancar(Duration.ofMinutes(1));

            assertThatCode(() -> sair.executar(valor)).doesNotThrowAnyException();

            assertThat(guardado(valor).getRevogadoEm()).isEqualTo(primeiroLogout);
        }

        @Test
        void tokenExpiradoTambemEhRevogadoSemErro() {
            String valor = login();
            relogio.avancar(Duration.ofDays(8));

            assertThatCode(() -> sair.executar(valor)).doesNotThrowAnyException();

            assertThat(guardado(valor).getRevogadoEm()).isNotNull();
        }
    }
}
