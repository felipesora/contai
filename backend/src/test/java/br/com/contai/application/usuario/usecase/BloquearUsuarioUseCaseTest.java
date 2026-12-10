package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.application.usuario.exception.SessaoInvalidaException;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.usuario.model.ResultadoUsoToken;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Testes unitários do BloquearUsuarioUseCase: o bloqueado perde o acesso na hora. */
class BloquearUsuarioUseCaseTest {

    private final CenarioAdmin cenario = new CenarioAdmin();
    private final BloquearUsuarioUseCase bloquear =
            new BloquearUsuarioUseCase(cenario.usuarios, cenario.tokens, cenario.comoAdmin(), cenario.relogio);
    private final RenovarSessaoUseCase renovar = new RenovarSessaoUseCase(
            cenario.tokens, cenario.usuarios, cenario.gerador, cenario.emissor, cenario.relogio);

    private TokenRenovacao guardado(String valor) {
        return cenario.tokens.buscarPorHash(TokenRenovacao.hashDe(valor)).orElseThrow();
    }

    @ParameterizedTest
    @EnumSource(
            value = Situacao.class,
            names = {"PENDENTE", "APROVADO", "RECUSADO"})
    void qualquerSituacaoViraBloqueado(Situacao situacao) {
        Usuario alvo = cenario.usuarioEm(situacao);

        UsuarioDto view = bloquear.executar(alvo.getId());

        assertThat(view.situacao()).isEqualTo(Situacao.BLOQUEADO);
        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(Situacao.BLOQUEADO);
    }

    /** O access token que ele já tem deixa de valer: o filtro compara ver com a versaoToken. */
    @Test
    void incrementaAVersaoDoToken() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        int versaoAntes = alvo.getVersaoToken();

        bloquear.executar(alvo.getId());

        assertThat(cenario.salvo(alvo).getVersaoToken()).isEqualTo(versaoAntes + 1);
    }

    @Test
    void revogaTodosOsRefreshTokensENaoConsegueRenovar() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        String sessao1 = cenario.abridor.abrir(alvo).refreshToken();
        String sessao2 = cenario.abridor.abrir(alvo).refreshToken();

        bloquear.executar(alvo.getId());

        assertThat(guardado(sessao1).getRevogadoEm()).isNotNull();
        assertThat(guardado(sessao2).getRevogadoEm()).isNotNull();
        assertThatThrownBy(() -> renovar.executar(sessao1)).isInstanceOf(SessaoInvalidaException.class);
    }

    @Test
    void naoMexeNasSessoesDeOutrosUsuarios() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        Usuario outro = cenario.usuarioEm(Situacao.APROVADO);
        String sessaoDoOutro = cenario.abridor.abrir(outro).refreshToken();

        bloquear.executar(alvo.getId());

        assertThat(guardado(sessaoDoOutro).avaliarUso(cenario.relogio)).isEqualTo(ResultadoUsoToken.VALIDO);
    }

    @Test
    void jaBloqueadoRecebe422() {
        Usuario alvo = cenario.usuarioEm(Situacao.BLOQUEADO);

        assertThatThrownBy(() -> bloquear.executar(alvo.getId())).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void adminNaoBloqueiaASiMesmoENemPerdeASessao() {
        String sessaoDoAdmin = cenario.abridor.abrir(cenario.admin).refreshToken();

        assertThatThrownBy(() -> bloquear.executar(cenario.admin.getId()))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O administrador não pode bloquear a si mesmo.");

        assertThat(cenario.salvo(cenario.admin).getSituacao()).isEqualTo(Situacao.APROVADO);
        assertThat(guardado(sessaoDoAdmin).getRevogadoEm()).isNull();
    }

    @Test
    void usuarioComumRecebe404ENadaMuda() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        String sessao = cenario.abridor.abrir(alvo).refreshToken();
        BloquearUsuarioUseCase bloquearComoComum = new BloquearUsuarioUseCase(
                cenario.usuarios, cenario.tokens, cenario.comoUsuarioComum(), cenario.relogio);

        assertThatThrownBy(() -> bloquearComoComum.executar(alvo.getId()))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(Situacao.APROVADO);
        assertThat(guardado(sessao).getRevogadoEm()).isNull();
    }

    @Test
    void alvoInexistenteRecebe404() {
        assertThatThrownBy(() -> bloquear.executar(UUID.randomUUID()))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
