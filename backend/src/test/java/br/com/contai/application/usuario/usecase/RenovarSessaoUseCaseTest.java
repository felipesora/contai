package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.dto.SessaoDto;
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

/** Testes unitários do RenovarSessaoUseCase, com as portas simuladas em memória. */
class RenovarSessaoUseCaseTest {

    private final RelogioAjustavel relogio = new RelogioAjustavel(Instant.parse("2026-12-10T12:00:00Z"));
    private final UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
    private final TokenRenovacaoRepositoryEmMemoria tokens = new TokenRenovacaoRepositoryEmMemoria();

    // Um só gerador: login e renovação não podem gerar o mesmo valor.
    private final GeradorTokenSequencial gerador = new GeradorTokenSequencial();
    private final EmissorAccessTokenFalso emissor = new EmissorAccessTokenFalso();
    private final AbridorDeSessao abridor = new AbridorDeSessao(gerador, tokens, emissor, relogio);
    private final RenovarSessaoUseCase renovar = new RenovarSessaoUseCase(tokens, usuarios, gerador, emissor, relogio);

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

    private void assertSessaoInvalida(String valor) {
        assertThatThrownBy(() -> renovar.executar(valor)).isInstanceOf(SessaoInvalidaException.class);
    }

    @Nested
    class TokenValido {

        @Test
        void devolveUmRefreshTokenNovo() {
            String antigo = login();

            SessaoDto sessao = renovar.executar(antigo);

            assertThat(sessao.refreshToken()).isNotEqualTo(antigo);
            assertThat(guardado(sessao.refreshToken()).avaliarUso(relogio)).isEqualTo(ResultadoUsoToken.VALIDO);
        }

        @Test
        void revogaOAntigoEApontaParaONovo() {
            String antigo = login();

            SessaoDto sessao = renovar.executar(antigo);

            TokenRenovacao tokenAntigo = guardado(antigo);
            assertThat(tokenAntigo.getRevogadoEm()).isNotNull();
            assertThat(tokenAntigo.getSubstituidoPor())
                    .isEqualTo(guardado(sessao.refreshToken()).getId());
        }

        @Test
        void novoFicaNaMesmaFamiliaEDoMesmoUsuario() {
            String antigo = login();

            SessaoDto sessao = renovar.executar(antigo);

            TokenRenovacao novo = guardado(sessao.refreshToken());
            assertThat(novo.getFamiliaId()).isEqualTo(guardado(antigo).getFamiliaId());
            assertThat(novo.getUserId()).isEqualTo(usuario.getId());
        }

        @Test
        void emiteAccessTokenComAVersaoAtualDoUsuario() {
            String antigo = login();
            usuario.trocarSenha("outro-hash"); // versaoToken vai para 1
            usuarios.salvar(usuario);

            SessaoDto sessao = renovar.executar(antigo);

            assertThat(sessao.accessToken()).isEqualTo("access:" + usuario.getId() + ":v1");
            assertThat(sessao.usuario().id()).isEqualTo(usuario.getId());
        }

        @Test
        void podeRenovarEmSequencia() {
            String primeiro = login();

            String segundo = renovar.executar(primeiro).refreshToken();
            String terceiro = renovar.executar(segundo).refreshToken();

            assertThat(guardado(terceiro).avaliarUso(relogio)).isEqualTo(ResultadoUsoToken.VALIDO);
        }
    }

    @Nested
    class Expiracao {

        @Test
        void seteDiasSemRenovarExpira() {
            String valor = login();

            relogio.avancar(Duration.ofDays(7));

            assertSessaoInvalida(valor);
        }

        @Test
        void familiaExpiraTrintaDiasDepoisDoLoginMesmoRenovando() {
            String valor = login();
            for (int i = 0; i < 4; i++) { // renova nos dias 6, 12, 18 e 24
                relogio.avancar(Duration.ofDays(6));
                valor = renovar.executar(valor).refreshToken();
            }

            relogio.avancar(Duration.ofDays(6)); // dia 30

            assertSessaoInvalida(valor);
        }
    }

    @Nested
    class Reuso {

        @Test
        void dentroDe30SegundosSoRecusaEONovoContinuaValendo() {
            String antigo = login();
            String novo = renovar.executar(antigo).refreshToken();

            relogio.avancar(Duration.ofSeconds(29));
            assertSessaoInvalida(antigo);

            assertThat(guardado(novo).avaliarUso(relogio)).isEqualTo(ResultadoUsoToken.VALIDO);
        }

        @Test
        void depoisDe30SegundosRevogaAFamiliaInteira() {
            String antigo = login();
            String novo = renovar.executar(antigo).refreshToken();

            relogio.avancar(Duration.ofSeconds(30));
            assertSessaoInvalida(antigo);

            assertThat(guardado(novo).getRevogadoEm()).isNotNull();
            assertSessaoInvalida(novo);
        }

        @Test
        void naoAfetaOutraFamiliaDoMesmoUsuario() {
            String antigo = login();
            renovar.executar(antigo);
            String outroLogin = login();

            relogio.avancar(Duration.ofMinutes(1));
            assertSessaoInvalida(antigo);

            assertThat(guardado(outroLogin).avaliarUso(relogio)).isEqualTo(ResultadoUsoToken.VALIDO);
        }

        @Test
        void tokenRevogadoSemSubstitutoEhRecusado() {
            String valor = login();
            tokens.revogarFamilia(guardado(valor).getFamiliaId(), Instant.now(relogio)); // como no logout

            assertSessaoInvalida(valor);
        }
    }

    @Nested
    class Recusas {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"  ", "token-que-nunca-existiu"})
        void tokenAusenteOuDesconhecido(String valor) {
            login();

            assertSessaoInvalida(valor);
        }

        @Test
        void usuarioBloqueado() {
            String valor = login();
            usuario.bloquear(UUID.randomUUID());
            usuarios.salvar(usuario);

            assertSessaoInvalida(valor);
        }

        @Test
        void recusaNaoGeraTokenNovo() {
            String valor = login();
            relogio.avancar(Duration.ofDays(7));

            assertSessaoInvalida(valor);

            assertThat(tokens.todos()).hasSize(1);
        }
    }
}
