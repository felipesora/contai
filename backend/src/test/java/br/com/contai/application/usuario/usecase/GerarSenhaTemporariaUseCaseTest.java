package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.dto.SenhaTemporariaDto;
import br.com.contai.application.usuario.exception.SessaoInvalidaException;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.usuario.model.ResultadoUsoToken;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Testes unitários do GerarSenhaTemporariaUseCase: senha devolvida uma vez, sessões derrubadas. */
class GerarSenhaTemporariaUseCaseTest {

    private final CenarioAdmin cenario = new CenarioAdmin();
    private final GerarSenhaTemporariaUseCase gerar = new GerarSenhaTemporariaUseCase(
            cenario.usuarios,
            cenario.tokens,
            cenario.comoAdmin(),
            cenario.codificador,
            cenario.gerador,
            cenario.relogio);
    private final RenovarSessaoUseCase renovar = new RenovarSessaoUseCase(
            cenario.tokens, cenario.usuarios, cenario.gerador, cenario.emissor, cenario.relogio);

    private TokenRenovacao guardado(String valor) {
        return cenario.tokens.buscarPorHash(TokenRenovacao.hashDe(valor)).orElseThrow();
    }

    @Test
    void devolveASenhaGeradaEGuardaSoOHash() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);

        SenhaTemporariaDto resposta = gerar.executar(alvo.getId());

        // O GeradorTokenSequencial do cenário ainda não foi usado: a primeira senha é token-1
        assertThat(resposta.senha()).isEqualTo("token-1");
        Usuario salvo = cenario.salvo(alvo);
        assertThat(salvo.getHashSenha()).isNotEqualTo(resposta.senha());
        assertThat(cenario.codificador.confere(resposta.senha(), salvo.getHashSenha()))
                .isTrue();
    }

    @Test
    void aSenhaAntigaDeixaDeConferir() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);

        gerar.executar(alvo.getId());

        assertThat(cenario.codificador.confere(
                        CenarioAdmin.SENHA, cenario.salvo(alvo).getHashSenha()))
                .isFalse();
    }

    @Test
    void marcaComoTemporariaEIncrementaAVersaoDoToken() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        int versaoAntes = alvo.getVersaoToken();

        gerar.executar(alvo.getId());

        Usuario salvo = cenario.salvo(alvo);
        assertThat(salvo.isSenhaTemporaria()).isTrue();
        assertThat(salvo.getVersaoToken()).isEqualTo(versaoAntes + 1);
    }

    @Test
    void cadaChamadaGeraUmaSenhaDiferente() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);

        String primeira = gerar.executar(alvo.getId()).senha();
        String segunda = gerar.executar(alvo.getId()).senha();

        assertThat(segunda).isNotEqualTo(primeira);
        assertThat(cenario.codificador.confere(primeira, cenario.salvo(alvo).getHashSenha()))
                .isFalse();
    }

    @Test
    void revogaTodosOsRefreshTokensENaoConsegueRenovar() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        String sessao1 = cenario.abridor.abrir(alvo).refreshToken();
        String sessao2 = cenario.abridor.abrir(alvo).refreshToken();

        gerar.executar(alvo.getId());

        assertThat(guardado(sessao1).getRevogadoEm()).isNotNull();
        assertThat(guardado(sessao2).getRevogadoEm()).isNotNull();
        assertThatThrownBy(() -> renovar.executar(sessao1)).isInstanceOf(SessaoInvalidaException.class);
    }

    @Test
    void naoMexeNasSessoesDeOutrosUsuarios() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        Usuario outro = cenario.usuarioEm(Situacao.APROVADO);
        String sessaoDoOutro = cenario.abridor.abrir(outro).refreshToken();

        gerar.executar(alvo.getId());

        assertThat(guardado(sessaoDoOutro).avaliarUso(cenario.relogio)).isEqualTo(ResultadoUsoToken.VALIDO);
        assertThat(cenario.salvo(outro).isSenhaTemporaria()).isFalse();
    }

    @Test
    void adminNaoGeraParaSiMesmoENemPerdeASessao() {
        String sessaoDoAdmin = cenario.abridor.abrir(cenario.admin).refreshToken();
        String hashAntes = cenario.admin.getHashSenha();

        assertThatThrownBy(() -> gerar.executar(cenario.admin.getId()))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O administrador não pode gerar senha temporária para si mesmo.");

        assertThat(cenario.salvo(cenario.admin).getHashSenha()).isEqualTo(hashAntes);
        assertThat(guardado(sessaoDoAdmin).getRevogadoEm()).isNull();
    }

    @Test
    void usuarioComumRecebe404ENadaMuda() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        String sessao = cenario.abridor.abrir(alvo).refreshToken();
        GerarSenhaTemporariaUseCase gerarComoComum = new GerarSenhaTemporariaUseCase(
                cenario.usuarios,
                cenario.tokens,
                cenario.comoUsuarioComum(),
                cenario.codificador,
                cenario.gerador,
                cenario.relogio);

        assertThatThrownBy(() -> gerarComoComum.executar(alvo.getId()))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        Usuario salvo = cenario.salvo(alvo);
        assertThat(salvo.isSenhaTemporaria()).isFalse();
        assertThat(cenario.codificador.confere(CenarioAdmin.SENHA, salvo.getHashSenha()))
                .isTrue();
        assertThat(guardado(sessao).getRevogadoEm()).isNull();
    }

    @Test
    void alvoInexistenteRecebe404() {
        assertThatThrownBy(() -> gerar.executar(UUID.randomUUID())).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
