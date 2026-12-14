package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Testes unitários do BuscarUsuarioAtualUseCase, com o repositório simulado em memória. */
class BuscarUsuarioAtualUseCaseTest {

    private static final Instant AGORA = Instant.parse("2026-12-10T12:00:00Z");

    private final Clock clock = Clock.fixed(AGORA, ZoneOffset.UTC);
    private final UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
    private final UUID idAdmin = UUID.randomUUID();

    private final Usuario usuario = Usuario.cadastrar("Ana", "ana@email.com", "hash", clock);
    // O "usuário logado" é sempre a Ana; uma lambda basta como CurrentUser.
    private final BuscarUsuarioAtualUseCase buscar = new BuscarUsuarioAtualUseCase(usuarios, () -> usuario.getId());

    @Test
    void devolveOsDadosDoUsuarioLogado() {
        usuarios.salvar(usuario);

        UsuarioDto view = buscar.executar();

        assertThat(view.id()).isEqualTo(usuario.getId());
        assertThat(view.nome()).isEqualTo("Ana");
        assertThat(view.email()).isEqualTo("ana@email.com");
        assertThat(view.papel()).isEqualTo(Papel.USUARIO);
        assertThat(view.criadoEm()).isEqualTo(AGORA);
    }

    @ParameterizedTest
    @EnumSource(
            value = Situacao.class,
            names = {"PENDENTE", "APROVADO", "RECUSADO"})
    void funcionaEmQualquerSituacaoQueAbreSessao(Situacao situacao) {
        switch (situacao) {
            case APROVADO -> usuario.aprovar(idAdmin, clock);
            case RECUSADO -> usuario.recusar(idAdmin);
            default -> {}
        }
        usuarios.salvar(usuario);

        assertThat(buscar.executar().situacao()).isEqualTo(situacao);
    }

    @Test
    void mostraSenhaTemporaria() {
        usuario.aprovar(idAdmin, clock);
        usuario.definirSenhaTemporaria("hash-temporario", idAdmin);
        usuarios.salvar(usuario);

        assertThat(buscar.executar().senhaTemporaria()).isTrue();
    }

    @Test
    void refleteNaHoraUmaMudancaFeitaPeloAdmin() {
        usuarios.salvar(usuario);
        assertThat(buscar.executar().situacao()).isEqualTo(Situacao.PENDENTE);

        // O ADMIN aprova em outra requisição: carrega, aprova e salva.
        Usuario peloAdmin = usuarios.buscarPorId(usuario.getId()).orElseThrow();
        peloAdmin.aprovar(idAdmin, clock);
        usuarios.salvar(peloAdmin);

        assertThat(buscar.executar().situacao()).isEqualTo(Situacao.APROVADO);
    }

    @Test
    void usuarioInexistenteDa404() {
        BuscarUsuarioAtualUseCase buscarInexistente = new BuscarUsuarioAtualUseCase(usuarios, UUID::randomUUID);

        assertThatThrownBy(buscarInexistente::executar).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
