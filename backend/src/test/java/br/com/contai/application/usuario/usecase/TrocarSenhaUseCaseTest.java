package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.application.usuario.dto.SessaoDto;
import br.com.contai.application.usuario.exception.CredenciaisInvalidasException;
import br.com.contai.application.usuario.exception.SenhaAtualIncorretaException;
import br.com.contai.application.usuario.exception.SessaoInvalidaException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.usuario.model.ResultadoUsoToken;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Testes unitários do TrocarSenhaUseCase, com as portas simuladas em memória. */
class TrocarSenhaUseCaseTest {

    private static final String SENHA_ATUAL = "senha-atual-123";
    private static final String NOVA_SENHA = "senha-nova-456";
    private static final String SENHA_ERRADA = "senha-errada-789";

    private final RelogioAjustavel relogio = new RelogioAjustavel(Instant.parse("2026-12-10T12:00:00Z"));
    private final UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
    private final TokenRenovacaoRepositoryEmMemoria tokens = new TokenRenovacaoRepositoryEmMemoria();
    private final CodificadorSenhaFalso codificador = new CodificadorSenhaFalso();

    private final GeradorTokenSequencial gerador = new GeradorTokenSequencial();
    private final EmissorAccessTokenFalso emissor = new EmissorAccessTokenFalso();
    private final AbridorDeSessao abridor = new AbridorDeSessao(gerador, tokens, emissor, relogio);
    private final RenovarSessaoUseCase renovar = new RenovarSessaoUseCase(tokens, usuarios, gerador, emissor, relogio);
    private final EntrarUseCase entrar = new EntrarUseCase(usuarios, codificador, abridor, relogio);

    private Usuario usuario;
    private TrocarSenhaUseCase trocarSenha;

    @BeforeEach
    void cadastrarUsuarioAprovado() {
        usuario = Usuario.cadastrar("Ana", "ana@email.com", codificador.codificar(SENHA_ATUAL), relogio);
        usuario.aprovar(UUID.randomUUID(), relogio);
        usuarios.salvar(usuario);

        // CurrentUser tem um método só: uma lambda basta como "usuário logado".
        CurrentUser currentUser = () -> usuario.getId();
        trocarSenha = new TrocarSenhaUseCase(usuarios, tokens, codificador, abridor, currentUser, relogio);
    }

    private Usuario salvo() {
        return usuarios.buscarPorId(usuario.getId()).orElseThrow();
    }

    private TokenRenovacao guardado(String valor) {
        return tokens.buscarPorHash(TokenRenovacao.hashDe(valor)).orElseThrow();
    }

    private void errarSenhaAtual(int vezes) {
        for (int i = 0; i < vezes; i++) {
            assertThatThrownBy(() -> trocarSenha.executar(SENHA_ERRADA, NOVA_SENHA))
                    .isInstanceOf(SenhaAtualIncorretaException.class);
        }
    }

    @Nested
    class Sucesso {

        @Test
        void novaSenhaPassaAValerEAAntigaNao() {
            trocarSenha.executar(SENHA_ATUAL, NOVA_SENHA);

            assertThat(entrar.executar("ana@email.com", NOVA_SENHA)).isNotNull();
            assertThatThrownBy(() -> entrar.executar("ana@email.com", SENHA_ATUAL))
                    .isInstanceOf(CredenciaisInvalidasException.class);
        }

        @Test
        void desmarcaSenhaTemporariaEIncrementaAVersao() {
            usuario.definirSenhaTemporaria(
                    codificador.codificar(SENHA_ATUAL), UUID.randomUUID()); // versaoToken vai para 1
            usuarios.salvar(usuario);

            trocarSenha.executar(SENHA_ATUAL, NOVA_SENHA);

            assertThat(salvo().isSenhaTemporaria()).isFalse();
            assertThat(salvo().getVersaoToken()).isEqualTo(2);
        }

        @Test
        void zeraAsTentativasAnteriores() {
            errarSenhaAtual(3);

            trocarSenha.executar(SENHA_ATUAL, NOVA_SENHA);

            assertThat(salvo().getTentativasFalhas()).isZero();
        }

        @Test
        void devolveOsDadosAtualizadosDoUsuario() {
            usuario.definirSenhaTemporaria(codificador.codificar(SENHA_ATUAL), UUID.randomUUID());
            usuarios.salvar(usuario);

            SessaoDto sessao = trocarSenha.executar(SENHA_ATUAL, NOVA_SENHA);

            assertThat(sessao.usuario().id()).isEqualTo(usuario.getId());
            assertThat(sessao.usuario().senhaTemporaria()).isFalse();
        }
    }

    @Nested
    class Sessoes {

        @Test
        void revogaTodosOsRefreshTokensAntigosInclusiveDeOutrosLogins() {
            String estaSessao = abridor.abrir(usuario).refreshToken();
            String outroLogin = abridor.abrir(usuario).refreshToken();

            trocarSenha.executar(SENHA_ATUAL, NOVA_SENHA);

            assertThat(guardado(estaSessao).getRevogadoEm()).isNotNull();
            assertThat(guardado(outroLogin).getRevogadoEm()).isNotNull();
            assertThatThrownBy(() -> renovar.executar(outroLogin)).isInstanceOf(SessaoInvalidaException.class);
        }

        /** Protege a ordem: revogar todos antes de abrir a sessão nova. */
        @Test
        void sessaoNovaContinuaValidaEConsegueRenovar() {
            abridor.abrir(usuario);

            SessaoDto nova = trocarSenha.executar(SENHA_ATUAL, NOVA_SENHA);

            assertThat(guardado(nova.refreshToken()).avaliarUso(relogio)).isEqualTo(ResultadoUsoToken.VALIDO);
            assertThat(renovar.executar(nova.refreshToken()).refreshToken()).isNotNull();
        }

        /** Protege a ordem: trocar a senha (versão + 1) antes de emitir o access token. */
        @Test
        void accessTokenNovoSaiComAVersaoNova() {
            SessaoDto nova = trocarSenha.executar(SENHA_ATUAL, NOVA_SENHA);

            assertThat(nova.accessToken()).isEqualTo("access:" + usuario.getId() + ":v1");
        }
    }

    @Nested
    class SenhaAtualErrada {

        @Test
        void responde422ESomaUmaTentativa() {
            assertThatThrownBy(() -> trocarSenha.executar(SENHA_ERRADA, NOVA_SENHA))
                    .isInstanceOf(SenhaAtualIncorretaException.class)
                    .isInstanceOf(RegraDeNegocioException.class) // o handler responde 422
                    .hasMessage("A senha atual está incorreta.");

            assertThat(salvo().getTentativasFalhas()).isEqualTo(1);
        }

        @Test
        void naoMudaSenhaVersaoNemTokens() {
            String sessao = abridor.abrir(usuario).refreshToken();

            errarSenhaAtual(1);

            assertThat(salvo().getHashSenha()).isEqualTo(codificador.codificar(SENHA_ATUAL));
            assertThat(salvo().getVersaoToken()).isZero();
            assertThat(guardado(sessao).getRevogadoEm()).isNull();
            assertThat(tokens.todos()).hasSize(1);
        }

        @Test
        void quintoErroTravaETravadoRecusaMesmoComASenhaCerta() {
            errarSenhaAtual(5);

            assertThat(salvo().estaTravado(relogio)).isTrue();
            assertThatThrownBy(() -> trocarSenha.executar(SENHA_ATUAL, NOVA_SENHA))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .isNotInstanceOf(SenhaAtualIncorretaException.class)
                    .hasMessageContaining("Muitas tentativas");
            assertThat(salvo().getHashSenha()).isEqualTo(codificador.codificar(SENHA_ATUAL));
        }

        @Test
        void travamentoDaTrocaTambemTravaOLogin() {
            errarSenhaAtual(5);

            assertThatThrownBy(() -> entrar.executar("ana@email.com", SENHA_ATUAL))
                    .isInstanceOf(CredenciaisInvalidasException.class);
        }

        @Test
        void travamentoExpiraDepoisDe15Minutos() {
            errarSenhaAtual(5);

            relogio.avancar(Duration.ofMinutes(15));

            assertThat(trocarSenha.executar(SENHA_ATUAL, NOVA_SENHA)).isNotNull();
        }
    }

    @Nested
    class SenhaNova {

        @Test
        void invalidaEhRecusadaSemContarTentativa() {
            assertThatThrownBy(() -> trocarSenha.executar(SENHA_ATUAL, "curta"))
                    .isInstanceOf(RegraDeNegocioException.class);

            assertThat(salvo().getTentativasFalhas()).isZero();
            assertThat(salvo().getVersaoToken()).isZero();
        }

        @Test
        void igualAAtualEhRecusada() {
            assertThatThrownBy(() -> trocarSenha.executar(SENHA_ATUAL, SENHA_ATUAL))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("diferente da atual");

            assertThat(salvo().getVersaoToken()).isZero();
        }

        @Test
        void senhaTemporariaNaoPodeSerTrocadaPorElaMesma() {
            String temporaria = "temporaria-do-admin";
            usuario.definirSenhaTemporaria(codificador.codificar(temporaria), UUID.randomUUID());
            usuarios.salvar(usuario);

            assertThatThrownBy(() -> trocarSenha.executar(temporaria, temporaria))
                    .isInstanceOf(RegraDeNegocioException.class);

            assertThat(salvo().isSenhaTemporaria()).isTrue();
        }
    }
}
