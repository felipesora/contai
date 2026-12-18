package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.ResultadoUsoToken;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Testes unitários do PromoverAAdminUseCase: a conta pessoal assume e o ADMIN inicial é descartado. */
class PromoverAAdminUseCaseTest {

    private final CenarioAdmin cenario = new CenarioAdmin();
    private final PromoverAAdminUseCase promover = new PromoverAAdminUseCase(cenario.usuarios, cenario.comoAdmin());

    private TokenRenovacao guardado(String valor) {
        return cenario.tokens.buscarPorHash(TokenRenovacao.hashDe(valor)).orElseThrow();
    }

    /** O usuário passado é quem está logado: usado para agir como o recém-promovido. */
    private AcessoAdmin logadoComo(Usuario usuario) {
        return new AcessoAdmin(cenario.usuarios, usuario::getId);
    }

    @Test
    void aprovadoViraAdmin() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);

        UsuarioDto view = promover.executar(alvo.getId());

        assertThat(view.papel()).isEqualTo(Papel.ADMIN);
        assertThat(cenario.salvo(alvo).getPapel()).isEqualTo(Papel.ADMIN);
        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(Situacao.APROVADO);
    }

    /** O papel vem do banco a cada requisição: a sessão aberta continua valendo, já como ADMIN. */
    @Test
    void naoDerrubaASessaoDoPromovido() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        String sessao = cenario.abridor.abrir(alvo).refreshToken();
        int versaoAntes = alvo.getVersaoToken();

        promover.executar(alvo.getId());

        assertThat(cenario.salvo(alvo).getVersaoToken()).isEqualTo(versaoAntes);
        assertThat(guardado(sessao).avaliarUso(cenario.relogio)).isEqualTo(ResultadoUsoToken.VALIDO);
    }

    @ParameterizedTest
    @EnumSource(value = Situacao.class, names = "APROVADO", mode = EnumSource.Mode.EXCLUDE)
    void foraDeAprovadoRecebe422(Situacao situacao) {
        Usuario alvo = cenario.usuarioEm(situacao);

        assertThatThrownBy(() -> promover.executar(alvo.getId())).isInstanceOf(RegraDeNegocioException.class);

        assertThat(cenario.salvo(alvo).getPapel()).isEqualTo(Papel.USUARIO);
    }

    @Test
    void aprovadoEDepoisBloqueadoRecebe422() {
        Usuario alvo = cenario.aprovadoEBloqueado();

        assertThatThrownBy(() -> promover.executar(alvo.getId())).isInstanceOf(RegraDeNegocioException.class);

        assertThat(cenario.salvo(alvo).getPapel()).isEqualTo(Papel.USUARIO);
    }

    @Test
    void quemJaEhAdminRecebe422() {
        assertThatThrownBy(() -> promover.executar(cenario.admin.getId()))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Usuário já é administrador.");
    }

    @Test
    void usuarioComumRecebe404ENadaMuda() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        PromoverAAdminUseCase promoverComoComum =
                new PromoverAAdminUseCase(cenario.usuarios, cenario.comoUsuarioComum());

        assertThatThrownBy(() -> promoverComoComum.executar(alvo.getId()))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        assertThat(cenario.salvo(alvo).getPapel()).isEqualTo(Papel.USUARIO);
    }

    @Test
    void usuarioComumNaoPromoveASiMesmo() {
        Usuario comum = cenario.usuarioEm(Situacao.APROVADO);
        PromoverAAdminUseCase promoverComoEle = new PromoverAAdminUseCase(cenario.usuarios, logadoComo(comum));

        assertThatThrownBy(() -> promoverComoEle.executar(comum.getId()))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        assertThat(cenario.salvo(comum).getPapel()).isEqualTo(Papel.USUARIO);
    }

    /** Um ADMIN bloqueado perde os poderes: não promove ninguém. */
    @Test
    void adminBloqueadoRecebe404() {
        Usuario outroAdmin = cenario.usuarioEm(Situacao.APROVADO);
        promover.executar(outroAdmin.getId());
        Usuario bloqueado = cenario.salvo(outroAdmin);
        bloqueado.bloquear(cenario.admin.getId());
        cenario.usuarios.salvar(bloqueado);
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        PromoverAAdminUseCase promoverComoBloqueado =
                new PromoverAAdminUseCase(cenario.usuarios, logadoComo(bloqueado));

        assertThatThrownBy(() -> promoverComoBloqueado.executar(alvo.getId()))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void alvoInexistenteRecebe404() {
        assertThatThrownBy(() -> promover.executar(UUID.randomUUID()))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    /**
     * O roteiro da produção: o ADMIN inicial promove a conta pessoal, a conta pessoal bloqueia o
     * ADMIN inicial, e na próxima subida a aplicação não cria outro, porque o bloqueado continua ADMIN.
     */
    @Test
    void promovidoBloqueiaOAdminInicialEAInicializacaoNaoCriaOutro() {
        Usuario pessoal = cenario.usuarioEm(Situacao.APROVADO);
        promover.executar(pessoal.getId());

        BloquearUsuarioUseCase bloquearComoPessoal =
                new BloquearUsuarioUseCase(cenario.usuarios, cenario.tokens, logadoComo(pessoal), cenario.relogio);
        bloquearComoPessoal.executar(cenario.admin.getId());

        CriarAdminInicialUseCase criarAdminInicial = new CriarAdminInicialUseCase(
                cenario.usuarios, cenario.codificador, cenario.criadorCategorias, cenario.relogio);
        criarAdminInicial.executar("novo-admin@contai.com", CenarioAdmin.SENHA);

        assertThat(cenario.salvo(cenario.admin).getSituacao()).isEqualTo(Situacao.BLOQUEADO);
        assertThat(cenario.salvo(cenario.admin).getPapel()).isEqualTo(Papel.ADMIN);
        assertThat(cenario.usuarios.buscarPorEmail("novo-admin@contai.com")).isEmpty();
        assertThat(cenario.usuarios.listarTodos())
                .filteredOn(u -> u.getPapel() == Papel.ADMIN)
                .extracting(Usuario::getId)
                .containsExactlyInAnyOrder(cenario.admin.getId(), pessoal.getId());
    }
}
