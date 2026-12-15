package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Testes unitários do AprovarUsuarioUseCase. */
class AprovarUsuarioUseCaseTest {

    private final CenarioAdmin cenario = new CenarioAdmin();
    private final AprovarUsuarioUseCase aprovar =
            new AprovarUsuarioUseCase(cenario.usuarios, cenario.comoAdmin(), cenario.relogio);

    @Test
    void pendenteViraAprovadoRegistrandoQuemEQuando() {
        Usuario alvo = cenario.usuarioEm(Situacao.PENDENTE);

        UsuarioDto view = aprovar.executar(alvo.getId());

        assertThat(view.situacao()).isEqualTo(Situacao.APROVADO);
        Usuario salvo = cenario.salvo(alvo);
        assertThat(salvo.getSituacao()).isEqualTo(Situacao.APROVADO);
        assertThat(salvo.getAprovadoPor()).isEqualTo(cenario.admin.getId());
        assertThat(salvo.getAprovadoEm()).isEqualTo(Instant.now(cenario.relogio));
    }

    @ParameterizedTest
    @EnumSource(
            value = Situacao.class,
            names = {"APROVADO", "RECUSADO", "BLOQUEADO"})
    void foraDePendenteRecebe422ENadaMuda(Situacao situacao) {
        Usuario alvo = cenario.usuarioEm(situacao);

        assertThatThrownBy(() -> aprovar.executar(alvo.getId())).isInstanceOf(RegraDeNegocioException.class);

        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(situacao);
    }

    @Test
    void usuarioComumRecebe404ENadaMuda() {
        Usuario alvo = cenario.usuarioEm(Situacao.PENDENTE);
        AprovarUsuarioUseCase aprovarComoComum =
                new AprovarUsuarioUseCase(cenario.usuarios, cenario.comoUsuarioComum(), cenario.relogio);

        assertThatThrownBy(() -> aprovarComoComum.executar(alvo.getId()))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(Situacao.PENDENTE);
    }

    @Test
    void alvoInexistenteRecebe404() {
        assertThatThrownBy(() -> aprovar.executar(UUID.randomUUID())).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
