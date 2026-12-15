package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.dto.UsuarioAdminDto;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Testes unitários do ListarUsuariosUseCase. */
class ListarUsuariosUseCaseTest {

    private final CenarioAdmin cenario = new CenarioAdmin();
    private final ListarUsuariosUseCase listar =
            new ListarUsuariosUseCase(cenario.usuarios, cenario.comoAdmin(), cenario.relogio);

    /** Erra a senha 5 vezes seguidas, como no login: trava por 15 minutos a partir de agora. */
    private void travarLogin(Usuario usuario) {
        for (int i = 0; i < 5; i++) {
            usuario.registrarFalhaLogin(cenario.relogio);
        }
        cenario.usuarios.salvar(usuario);
    }

    private UsuarioAdminDto naLista(Usuario usuario) {
        return listar.executar(null).stream()
                .filter(u -> u.id().equals(usuario.getId()))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void semFiltroListaTodosDoMaisAntigoParaOMaisRecente() {
        cenario.relogio.avancar(Duration.ofMinutes(1));
        Usuario primeiro = cenario.usuarioEm(Situacao.PENDENTE);
        cenario.relogio.avancar(Duration.ofMinutes(1));
        Usuario segundo = cenario.usuarioEm(Situacao.APROVADO);

        List<UsuarioAdminDto> lista = listar.executar(null);

        assertThat(lista)
                .extracting(UsuarioAdminDto::id)
                .containsExactly(cenario.admin.getId(), primeiro.getId(), segundo.getId());
    }

    @Test
    void filtraPorSituacao() {
        Usuario pendente = cenario.usuarioEm(Situacao.PENDENTE);
        cenario.usuarioEm(Situacao.APROVADO);
        cenario.usuarioEm(Situacao.RECUSADO);

        List<UsuarioAdminDto> lista = listar.executar(Situacao.PENDENTE);

        assertThat(lista).extracting(UsuarioAdminDto::id).containsExactly(pendente.getId());
    }

    @Test
    void filtroSemResultadoDevolveListaVazia() {
        cenario.usuarioEm(Situacao.PENDENTE);

        assertThat(listar.executar(Situacao.BLOQUEADO)).isEmpty();
    }

    @Test
    void usuarioComumRecebe404() {
        ListarUsuariosUseCase listarComoComum =
                new ListarUsuariosUseCase(cenario.usuarios, cenario.comoUsuarioComum(), cenario.relogio);

        assertThatThrownBy(() -> listarComoComum.executar(null)).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void nuncaTravadoApareceComoDestravado() {
        Usuario usuario = cenario.usuarioEm(Situacao.APROVADO);

        assertThat(naLista(usuario).loginTravado()).isFalse();
    }

    @Test
    void quatroErrosAindaNaoTravam() {
        Usuario usuario = cenario.usuarioEm(Situacao.APROVADO);
        for (int i = 0; i < 4; i++) {
            usuario.registrarFalhaLogin(cenario.relogio);
        }
        cenario.usuarios.salvar(usuario);

        assertThat(naLista(usuario).loginTravado()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(Situacao.class)
    void travadoApareceComoTravadoEmQualquerSituacao(Situacao situacao) {
        Usuario usuario = cenario.usuarioEm(situacao);
        travarLogin(usuario);

        assertThat(naLista(usuario).loginTravado()).isTrue();
    }

    @Test
    void travaVencidaApareceComoDestravada() {
        Usuario usuario = cenario.usuarioEm(Situacao.APROVADO);
        travarLogin(usuario);

        cenario.relogio.avancar(Duration.ofMinutes(14).plusSeconds(59));
        assertThat(naLista(usuario).loginTravado()).isTrue();

        cenario.relogio.avancar(Duration.ofSeconds(1));
        assertThat(naLista(usuario).loginTravado()).isFalse();
    }

    @Test
    void depoisDeLiberarApareceComoDestravado() {
        Usuario usuario = cenario.usuarioEm(Situacao.APROVADO);
        travarLogin(usuario);

        usuario.liberarLogin();
        cenario.usuarios.salvar(usuario);

        assertThat(naLista(usuario).loginTravado()).isFalse();
    }
}
