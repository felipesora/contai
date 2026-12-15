package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Testes unitários do RecusarUsuarioUseCase. */
class RecusarUsuarioUseCaseTest {

    private final CenarioAdmin cenario = new CenarioAdmin();
    private final RecusarUsuarioUseCase recusar = new RecusarUsuarioUseCase(cenario.usuarios, cenario.comoAdmin());

    @Test
    void pendenteViraRecusado() {
        Usuario alvo = cenario.usuarioEm(Situacao.PENDENTE);

        UsuarioDto view = recusar.executar(alvo.getId());

        assertThat(view.situacao()).isEqualTo(Situacao.RECUSADO);
        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(Situacao.RECUSADO);
    }

    @ParameterizedTest
    @EnumSource(
            value = Situacao.class,
            names = {"APROVADO", "RECUSADO", "BLOQUEADO"})
    void foraDePendenteRecebe422ENadaMuda(Situacao situacao) {
        Usuario alvo = cenario.usuarioEm(situacao);

        assertThatThrownBy(() -> recusar.executar(alvo.getId())).isInstanceOf(RegraDeNegocioException.class);

        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(situacao);
    }

    @Test
    void adminNaoRecusaASiMesmo() {
        assertThatThrownBy(() -> recusar.executar(cenario.admin.getId())).isInstanceOf(RegraDeNegocioException.class);

        assertThat(cenario.salvo(cenario.admin).getSituacao()).isEqualTo(Situacao.APROVADO);
    }

    @Test
    void usuarioComumRecebe404ENadaMuda() {
        Usuario alvo = cenario.usuarioEm(Situacao.PENDENTE);
        RecusarUsuarioUseCase recusarComoComum =
                new RecusarUsuarioUseCase(cenario.usuarios, cenario.comoUsuarioComum());

        assertThatThrownBy(() -> recusarComoComum.executar(alvo.getId()))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(Situacao.PENDENTE);
    }

    @Test
    void alvoInexistenteRecebe404() {
        assertThatThrownBy(() -> recusar.executar(UUID.randomUUID())).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
