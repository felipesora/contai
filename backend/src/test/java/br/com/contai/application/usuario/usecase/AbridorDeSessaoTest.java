package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.application.usuario.dto.SessaoDto;
import br.com.contai.domain.usuario.model.ResultadoUsoToken;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** Testes unitários do AbridorDeSessao, com as portas simuladas em memória. */
class AbridorDeSessaoTest {

    private static final Instant AGORA = Instant.parse("2026-12-10T12:00:00Z");
    private final Clock clock = Clock.fixed(AGORA, ZoneOffset.UTC);

    private final TokenRenovacaoRepositoryEmMemoria tokens = new TokenRenovacaoRepositoryEmMemoria();
    private final AbridorDeSessao abridor =
            new AbridorDeSessao(new GeradorTokenSequencial(), tokens, new EmissorAccessTokenFalso(), clock);

    private final Usuario usuario = Usuario.cadastrar("Ana", "ana@email.com", "hash", clock);

    @Test
    void devolveOValorPuroDoRefreshTokenEGuardaSoOHash() {
        SessaoDto sessao = abridor.abrir(usuario);

        assertThat(sessao.refreshToken()).isEqualTo("token-1");
        assertThat(tokens.todos()).singleElement().satisfies(t -> {
            assertThat(t.getHashToken()).isEqualTo(TokenRenovacao.hashDe("token-1"));
            assertThat(t.getHashToken()).isNotEqualTo("token-1");
        });
    }

    @Test
    void tokenGuardadoEhDoUsuarioEEstaValido() {
        abridor.abrir(usuario);

        TokenRenovacao salvo = tokens.todos().getFirst();
        assertThat(salvo.getUserId()).isEqualTo(usuario.getId());
        assertThat(salvo.avaliarUso(clock)).isEqualTo(ResultadoUsoToken.VALIDO);
    }

    @Test
    void cadaSessaoAbreUmaFamiliaNova() {
        abridor.abrir(usuario);
        abridor.abrir(usuario);

        assertThat(tokens.todos())
                .extracting(TokenRenovacao::getFamiliaId)
                .doesNotHaveDuplicates()
                .hasSize(2);
    }

    @Test
    void emiteOAccessTokenComAVersaoAtualDoUsuario() {
        usuario.trocarSenha("novo-hash"); // versaoToken vai para 1

        SessaoDto sessao = abridor.abrir(usuario);

        assertThat(sessao.accessToken()).isEqualTo("access:" + usuario.getId() + ":v1");
    }

    @Test
    void devolveOsDadosDoUsuario() {
        SessaoDto sessao = abridor.abrir(usuario);

        assertThat(sessao.usuario().id()).isEqualTo(usuario.getId());
        assertThat(sessao.usuario().email()).isEqualTo("ana@email.com");
        assertThat(sessao.usuario().situacao()).isEqualTo(Situacao.PENDENTE);
    }

    @Test
    void toStringNaoExpoeOsTokens() {
        SessaoDto sessao = abridor.abrir(usuario);

        assertThat(sessao.toString()).doesNotContain(sessao.refreshToken()).doesNotContain(sessao.accessToken());
    }
}
