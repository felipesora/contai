package br.com.contai.application.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.RecursoNaoEncontradoException;
import br.com.contai.domain.usuario.Situacao;
import br.com.contai.domain.usuario.Usuario;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Testes unitários do LiberarLogin: zera o travamento por senha, sem mexer na situação. */
class LiberarLoginTest {

    private final CenarioAdmin cenario = new CenarioAdmin();
    private final LiberarLogin liberar = new LiberarLogin(cenario.usuarios, cenario.comoAdmin());
    private final Entrar entrar = new Entrar(cenario.usuarios, cenario.codificador, cenario.abridor, cenario.relogio);

    /** Erra a senha 5 vezes pelo login de verdade. */
    private void travar(Usuario u) {
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> entrar.executar(u.getEmail(), "senha-errada-456"))
                    .isInstanceOf(CredenciaisInvalidasException.class);
        }
        assertThat(cenario.salvo(u).estaTravado(cenario.relogio)).isTrue();
    }

    @Test
    void depoisDeLiberarOLoginFuncionaAntesDos15Minutos() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        travar(alvo);

        liberar.executar(alvo.getId());

        Usuario salvo = cenario.salvo(alvo);
        assertThat(salvo.estaTravado(cenario.relogio)).isFalse();
        assertThat(salvo.getTentativasFalhas()).isZero();
        assertThat(entrar.executar(alvo.getEmail(), CenarioAdmin.SENHA)).isNotNull();
    }

    /** Não confundir com desbloquear: um BLOQUEADO continua BLOQUEADO. */
    @ParameterizedTest
    @EnumSource(
            value = Situacao.class,
            names = {"PENDENTE", "APROVADO", "BLOQUEADO"})
    void naoMudaASituacao(Situacao situacao) {
        Usuario alvo = cenario.usuarioEm(situacao);
        travar(alvo);

        UsuarioView view = liberar.executar(alvo.getId());

        assertThat(view.situacao()).isEqualTo(situacao);
        assertThat(cenario.salvo(alvo).getSituacao()).isEqualTo(situacao);
    }

    @Test
    void liberarQuemNaoEstaTravadoNaoEhErro() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);

        assertThatCode(() -> liberar.executar(alvo.getId())).doesNotThrowAnyException();
    }

    @Test
    void usuarioComumRecebe404EOLoginContinuaTravado() {
        Usuario alvo = cenario.usuarioEm(Situacao.APROVADO);
        travar(alvo);
        LiberarLogin liberarComoComum = new LiberarLogin(cenario.usuarios, cenario.comoUsuarioComum());

        assertThatThrownBy(() -> liberarComoComum.executar(alvo.getId()))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        assertThat(cenario.salvo(alvo).estaTravado(cenario.relogio)).isTrue();
    }

    @Test
    void alvoInexistenteRecebe404() {
        assertThatThrownBy(() -> liberar.executar(UUID.randomUUID())).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
