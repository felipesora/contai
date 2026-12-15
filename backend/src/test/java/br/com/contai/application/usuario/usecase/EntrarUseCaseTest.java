package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.dto.SessaoDto;
import br.com.contai.application.usuario.exception.AcessoBloqueadoException;
import br.com.contai.application.usuario.exception.CredenciaisInvalidasException;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Testes unitários do EntrarUseCase, com as portas simuladas em memória. */
class EntrarUseCaseTest {

    private static final String EMAIL = "ana@email.com";
    private static final String SENHA = "senha-forte-123";
    private static final String SENHA_ERRADA = "senha-errada-456";

    private final RelogioAjustavel relogio = new RelogioAjustavel(Instant.parse("2026-12-10T12:00:00Z"));
    private final UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
    private final TokenRenovacaoRepositoryEmMemoria tokens = new TokenRenovacaoRepositoryEmMemoria();
    private final CodificadorSenhaFalso codificador = new CodificadorSenhaFalso();
    private final AbridorDeSessao abridor =
            new AbridorDeSessao(new GeradorTokenSequencial(), tokens, new EmissorAccessTokenFalso(), relogio);
    private final EntrarUseCase entrar = new EntrarUseCase(usuarios, codificador, abridor, relogio);

    /** Usuário salvo com a SENHA, levado até a situação pedida pelas transições válidas. */
    private Usuario cadastrado(Situacao situacao) {
        Usuario u = Usuario.cadastrar("Ana", EMAIL, codificador.codificar(SENHA), relogio);
        UUID idAdmin = UUID.randomUUID();
        switch (situacao) {
            case PENDENTE -> {}
            case APROVADO -> u.aprovar(idAdmin, relogio);
            case RECUSADO -> u.recusar(idAdmin);
            case BLOQUEADO -> u.bloquear(idAdmin);
        }
        usuarios.salvar(u);
        return u;
    }

    private Usuario salvo(Usuario u) {
        return usuarios.buscarPorId(u.getId()).orElseThrow();
    }

    private void errarSenha(int vezes) {
        for (int i = 0; i < vezes; i++) {
            assertThatThrownBy(() -> entrar.executar(EMAIL, SENHA_ERRADA))
                    .isInstanceOf(CredenciaisInvalidasException.class);
        }
    }

    @Nested
    class Sucesso {

        @Test
        void abreSessaoESalvaORefreshToken() {
            Usuario u = cadastrado(Situacao.APROVADO);

            SessaoDto sessao = entrar.executar(EMAIL, SENHA);

            assertThat(sessao.accessToken()).isEqualTo("access:" + u.getId() + ":v0");
            assertThat(sessao.refreshToken()).isEqualTo("token-1");
            assertThat(sessao.usuario().id()).isEqualTo(u.getId());
            assertThat(tokens.todos()).hasSize(1);
        }

        @Test
        void aceitaEmailComOutraGrafia() {
            cadastrado(Situacao.APROVADO);

            SessaoDto sessao = entrar.executar("  ANA@Email.com ", SENHA);

            assertThat(sessao.usuario().email()).isEqualTo(EMAIL);
        }

        @Test
        void zeraAsTentativasAnteriores() {
            Usuario u = cadastrado(Situacao.APROVADO);
            errarSenha(4);

            entrar.executar(EMAIL, SENHA);

            assertThat(salvo(u).getTentativasFalhas()).isZero();
        }

        @ParameterizedTest
        @EnumSource(
                value = Situacao.class,
                names = {"PENDENTE", "APROVADO", "RECUSADO"})
        void quemNaoEstaBloqueadoEntra(Situacao situacao) {
            cadastrado(situacao);

            SessaoDto sessao = entrar.executar(EMAIL, SENHA);

            assertThat(sessao.usuario().situacao()).isEqualTo(situacao);
        }
    }

    @Nested
    class Credenciais {

        @Test
        void emailInexistenteESenhaErradaDaoAMesmaMensagem() {
            cadastrado(Situacao.APROVADO);

            assertThatThrownBy(() -> entrar.executar("ninguem@email.com", SENHA))
                    .isInstanceOf(CredenciaisInvalidasException.class)
                    .hasMessage("E-mail ou senha inválidos.");
            assertThatThrownBy(() -> entrar.executar(EMAIL, SENHA_ERRADA))
                    .isInstanceOf(CredenciaisInvalidasException.class)
                    .hasMessage("E-mail ou senha inválidos.");
        }

        @Test
        void senhaErradaSomaUmaTentativaESalva() {
            Usuario u = cadastrado(Situacao.APROVADO);

            errarSenha(1);

            assertThat(salvo(u).getTentativasFalhas()).isEqualTo(1);
            assertThat(tokens.todos()).isEmpty();
        }

        @Test
        void quintoErroTrava() {
            Usuario u = cadastrado(Situacao.APROVADO);

            errarSenha(5);

            assertThat(salvo(u).estaTravado(relogio)).isTrue();
        }

        @Test
        void travadoRecusaMesmoComSenhaCerta() {
            cadastrado(Situacao.APROVADO);
            errarSenha(5);

            assertThatThrownBy(() -> entrar.executar(EMAIL, SENHA))
                    .isInstanceOf(CredenciaisInvalidasException.class)
                    .hasMessage("E-mail ou senha inválidos.");
            assertThat(tokens.todos()).isEmpty();
        }

        @Test
        void travamentoExpiraDepoisDe15Minutos() {
            cadastrado(Situacao.APROVADO);
            errarSenha(5);

            relogio.avancar(Duration.ofMinutes(15));

            assertThat(entrar.executar(EMAIL, SENHA).refreshToken()).isNotNull();
        }
    }

    @Nested
    class Bloqueado {

        @Test
        void comSenhaCertaDaAcessoBloqueadoSemTokens() {
            cadastrado(Situacao.BLOQUEADO);

            assertThatThrownBy(() -> entrar.executar(EMAIL, SENHA))
                    .isInstanceOf(AcessoBloqueadoException.class)
                    .hasMessage("Acesso bloqueado.");
            assertThat(tokens.todos()).isEmpty();
        }

        @Test
        void comSenhaErradaNaoRevelaOBloqueio() {
            cadastrado(Situacao.BLOQUEADO);

            assertThatThrownBy(() -> entrar.executar(EMAIL, SENHA_ERRADA))
                    .isInstanceOf(CredenciaisInvalidasException.class);
        }
    }

    /** Todo caminho confere a senha uma vez: o tempo de resposta não pode revelar nada. */
    @Nested
    class TempoConstante {

        private void tentar(String email, String senha) {
            try {
                entrar.executar(email, senha);
            } catch (CredenciaisInvalidasException | AcessoBloqueadoException ignorada) {
                // só interessa quantas vezes a senha foi conferida
            }
        }

        @Test
        void emailInexistente() {
            tentar("ninguem@email.com", SENHA);

            assertThat(codificador.conferencias()).isEqualTo(1);
        }

        @Test
        void senhaErrada() {
            cadastrado(Situacao.APROVADO);

            tentar(EMAIL, SENHA_ERRADA);

            assertThat(codificador.conferencias()).isEqualTo(1);
        }

        @Test
        void loginTravado() {
            cadastrado(Situacao.APROVADO);
            errarSenha(5);
            int antes = codificador.conferencias();

            tentar(EMAIL, SENHA);

            assertThat(codificador.conferencias() - antes).isEqualTo(1);
        }

        @Test
        void usuarioBloqueado() {
            cadastrado(Situacao.BLOQUEADO);

            tentar(EMAIL, SENHA);

            assertThat(codificador.conferencias()).isEqualTo(1);
        }

        @Test
        void loginComSucesso() {
            cadastrado(Situacao.APROVADO);

            tentar(EMAIL, SENHA);

            assertThat(codificador.conferencias()).isEqualTo(1);
        }
    }
}
