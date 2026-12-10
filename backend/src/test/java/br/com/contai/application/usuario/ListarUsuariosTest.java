package br.com.contai.application.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.RecursoNaoEncontradoException;
import br.com.contai.domain.usuario.Situacao;
import br.com.contai.domain.usuario.Usuario;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Testes unitários do ListarUsuarios. */
class ListarUsuariosTest {

    private final CenarioAdmin cenario = new CenarioAdmin();
    private final ListarUsuarios listar = new ListarUsuarios(cenario.usuarios, cenario.comoAdmin());

    @Test
    void semFiltroListaTodosDoMaisAntigoParaOMaisRecente() {
        cenario.relogio.avancar(Duration.ofMinutes(1));
        Usuario primeiro = cenario.usuarioEm(Situacao.PENDENTE);
        cenario.relogio.avancar(Duration.ofMinutes(1));
        Usuario segundo = cenario.usuarioEm(Situacao.APROVADO);

        List<UsuarioView> lista = listar.executar(null);

        assertThat(lista)
                .extracting(UsuarioView::id)
                .containsExactly(cenario.admin.getId(), primeiro.getId(), segundo.getId());
    }

    @Test
    void filtraPorSituacao() {
        Usuario pendente = cenario.usuarioEm(Situacao.PENDENTE);
        cenario.usuarioEm(Situacao.APROVADO);
        cenario.usuarioEm(Situacao.RECUSADO);

        List<UsuarioView> lista = listar.executar(Situacao.PENDENTE);

        assertThat(lista).extracting(UsuarioView::id).containsExactly(pendente.getId());
    }

    @Test
    void filtroSemResultadoDevolveListaVazia() {
        cenario.usuarioEm(Situacao.PENDENTE);

        assertThat(listar.executar(Situacao.BLOQUEADO)).isEmpty();
    }

    @Test
    void usuarioComumRecebe404() {
        ListarUsuarios listarComoComum = new ListarUsuarios(cenario.usuarios, cenario.comoUsuarioComum());

        assertThatThrownBy(() -> listarComoComum.executar(null)).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
