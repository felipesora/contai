package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Testes unitários do ListarUsuariosUseCase. */
class ListarUsuariosUseCaseTest {

    private final CenarioAdmin cenario = new CenarioAdmin();
    private final ListarUsuariosUseCase listar = new ListarUsuariosUseCase(cenario.usuarios, cenario.comoAdmin());

    @Test
    void semFiltroListaTodosDoMaisAntigoParaOMaisRecente() {
        cenario.relogio.avancar(Duration.ofMinutes(1));
        Usuario primeiro = cenario.usuarioEm(Situacao.PENDENTE);
        cenario.relogio.avancar(Duration.ofMinutes(1));
        Usuario segundo = cenario.usuarioEm(Situacao.APROVADO);

        List<UsuarioDto> lista = listar.executar(null);

        assertThat(lista)
                .extracting(UsuarioDto::id)
                .containsExactly(cenario.admin.getId(), primeiro.getId(), segundo.getId());
    }

    @Test
    void filtraPorSituacao() {
        Usuario pendente = cenario.usuarioEm(Situacao.PENDENTE);
        cenario.usuarioEm(Situacao.APROVADO);
        cenario.usuarioEm(Situacao.RECUSADO);

        List<UsuarioDto> lista = listar.executar(Situacao.PENDENTE);

        assertThat(lista).extracting(UsuarioDto::id).containsExactly(pendente.getId());
    }

    @Test
    void filtroSemResultadoDevolveListaVazia() {
        cenario.usuarioEm(Situacao.PENDENTE);

        assertThat(listar.executar(Situacao.BLOQUEADO)).isEmpty();
    }

    @Test
    void usuarioComumRecebe404() {
        ListarUsuariosUseCase listarComoComum = new ListarUsuariosUseCase(cenario.usuarios, cenario.comoUsuarioComum());

        assertThatThrownBy(() -> listarComoComum.executar(null)).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
