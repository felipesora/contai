package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Testes unitários do SolicitarAcessoNovamenteUseCase, com o repositório simulado em memória. */
class SolicitarAcessoNovamenteUseCaseTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC);
    private final UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
    private final UUID idAdmin = UUID.randomUUID();

    private final Usuario usuario = Usuario.cadastrar("Ana", "ana@email.com", "hash", clock);
    private final SolicitarAcessoNovamenteUseCase solicitar =
            new SolicitarAcessoNovamenteUseCase(usuarios, () -> usuario.getId());

    /** Leva o usuário até a situação pedida pelas transições válidas e salva. */
    private void salvarEm(Situacao situacao) {
        switch (situacao) {
            case PENDENTE -> {}
            case APROVADO -> usuario.aprovar(idAdmin, clock);
            case RECUSADO -> usuario.recusar(idAdmin);
            case BLOQUEADO -> usuario.bloquear(idAdmin);
        }
        usuarios.salvar(usuario);
    }

    private Usuario salvo() {
        return usuarios.buscarPorId(usuario.getId()).orElseThrow();
    }

    @Test
    void recusadoVoltaAPendenteESalva() {
        salvarEm(Situacao.RECUSADO);

        UsuarioDto view = solicitar.executar();

        assertThat(view.situacao()).isEqualTo(Situacao.PENDENTE);
        assertThat(salvo().getSituacao()).isEqualTo(Situacao.PENDENTE);
    }

    @ParameterizedTest
    @EnumSource(
            value = Situacao.class,
            names = {"PENDENTE", "APROVADO", "BLOQUEADO"})
    void foraDeRecusadoDa422ENadaMuda(Situacao situacao) {
        salvarEm(situacao);

        assertThatThrownBy(solicitar::executar).isInstanceOf(RegraDeNegocioException.class);

        assertThat(salvo().getSituacao()).isEqualTo(situacao);
    }

    @Test
    void cliqueDuploDa422NoSegundo() {
        salvarEm(Situacao.RECUSADO);
        solicitar.executar();

        assertThatThrownBy(solicitar::executar).isInstanceOf(RegraDeNegocioException.class);

        assertThat(salvo().getSituacao()).isEqualTo(Situacao.PENDENTE);
    }

    @Test
    void cicloRecusarSolicitarEAprovar() {
        salvarEm(Situacao.RECUSADO);

        solicitar.executar();
        Usuario peloAdmin = salvo();
        peloAdmin.aprovar(idAdmin, clock);
        usuarios.salvar(peloAdmin);

        assertThat(salvo().getSituacao()).isEqualTo(Situacao.APROVADO);
    }

    @Test
    void usuarioInexistenteDa404() {
        SolicitarAcessoNovamenteUseCase solicitarInexistente =
                new SolicitarAcessoNovamenteUseCase(usuarios, UUID::randomUUID);

        assertThatThrownBy(solicitarInexistente::executar).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
