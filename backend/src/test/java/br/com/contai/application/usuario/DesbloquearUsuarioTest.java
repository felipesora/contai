package br.com.contai.application.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.RegraDeNegocioException;
import br.com.contai.domain.usuario.Situacao;
import br.com.contai.domain.usuario.Usuario;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Testes unitários do DesbloquearUsuario: desbloquear não pula a aprovação. */
class DesbloquearUsuarioTest {

    private final CenarioAdmin cenario = new CenarioAdmin();
    private final DesbloquearUsuario desbloquear = new DesbloquearUsuario(cenario.usuarios, cenario.comoAdmin());

    @Test
    void quemJaFoiAprovadoVoltaAAprovado() {
        Usuario alvo = cenario.aprovadoEBloqueado();

        UsuarioView view = desbloquear.executar(alvo.getId());

        assertThat(view.situacao()).isEqualTo(Situacao.APROVADO);
        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(Situacao.APROVADO);
    }

    @Test
    void quemFoiBloqueadoAntesDeSerAprovadoVoltaAPendente() {
        Usuario alvo = cenario.usuarioEm(Situacao.BLOQUEADO); // bloqueado ainda pendente

        UsuarioView view = desbloquear.executar(alvo.getId());

        assertThat(view.situacao()).isEqualTo(Situacao.PENDENTE);
        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(Situacao.PENDENTE);
    }

    @Test
    void naoAlteraQuemNemQuandoAprovou() {
        Usuario alvo = cenario.aprovadoEBloqueado();
        Instant aprovadoEm = alvo.getAprovadoEm();
        cenario.relogio.avancar(Duration.ofDays(1));

        desbloquear.executar(alvo.getId());

        Usuario salvo = cenario.salvo(alvo);
        assertThat(salvo.getAprovadoEm()).isEqualTo(aprovadoEm);
        assertThat(salvo.getAprovadoPor()).isEqualTo(cenario.admin.getId());
    }

    @Test
    void asSessoesRevogadasNoBloqueioNaoVoltam() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        String sessao = cenario.abridor.abrir(alvo).refreshToken();
        new BloquearUsuario(cenario.usuarios, cenario.tokens, cenario.comoAdmin(), cenario.relogio)
                .executar(alvo.getId());

        desbloquear.executar(alvo.getId());

        RenovarSessao renovar =
                new RenovarSessao(cenario.tokens, cenario.usuarios, cenario.gerador, cenario.emissor, cenario.relogio);
        assertThatThrownBy(() -> renovar.executar(sessao)).isInstanceOf(SessaoInvalidaException.class);
    }

    @ParameterizedTest
    @EnumSource(
            value = Situacao.class,
            names = {"PENDENTE", "APROVADO", "RECUSADO"})
    void quemNaoEstaBloqueadoRecebe422ENadaMuda(Situacao situacao) {
        Usuario alvo = cenario.usuarioEm(situacao);

        assertThatThrownBy(() -> desbloquear.executar(alvo.getId())).isInstanceOf(RegraDeNegocioException.class);

        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(situacao);
    }

    @Test
    void usuarioComumRecebe404ENadaMuda() {
        Usuario alvo = cenario.aprovadoEBloqueado();
        DesbloquearUsuario desbloquearComoComum = new DesbloquearUsuario(cenario.usuarios, cenario.comoUsuarioComum());

        assertThatThrownBy(() -> desbloquearComoComum.executar(alvo.getId()))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(Situacao.BLOQUEADO);
    }

    @Test
    void alvoInexistenteRecebe404() {
        assertThatThrownBy(() -> desbloquear.executar(UUID.randomUUID()))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
