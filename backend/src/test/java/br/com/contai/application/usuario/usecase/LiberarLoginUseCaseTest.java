package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.application.usuario.exception.CredenciaisInvalidasException;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Testes unitários do LiberarLoginUseCase: zera o travamento por senha, sem mexer na situação. */
class LiberarLoginUseCaseTest {

    private final CenarioAdmin cenario = new CenarioAdmin();
    private final LiberarLoginUseCase liberar = new LiberarLoginUseCase(cenario.usuarios, cenario.comoAdmin());
    private final EntrarUseCase entrar =
            new EntrarUseCase(cenario.usuarios, cenario.codificador, cenario.abridor, cenario.relogio);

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

        UsuarioDto view = liberar.executar(alvo.getId());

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
        LiberarLoginUseCase liberarComoComum = new LiberarLoginUseCase(cenario.usuarios, cenario.comoUsuarioComum());

        assertThatThrownBy(() -> liberarComoComum.executar(alvo.getId()))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        assertThat(cenario.salvo(alvo).estaTravado(cenario.relogio)).isTrue();
    }

    @Test
    void alvoInexistenteRecebe404() {
        assertThatThrownBy(() -> liberar.executar(UUID.randomUUID())).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
