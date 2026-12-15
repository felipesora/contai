package br.com.contai.infra.usuario.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Mapeamento Usuario ↔ UsuarioEntity, sem banco. Se as colunas batem com a tabela, quem confere é o teste
 * de integração do repositório (ddl-auto=validate).
 *
 * <p>Cada campo tem um valor diferente dos outros do mesmo tipo: assim, trocar email por nome, ou
 * aprovadoEm por criadoEm, faz o teste falhar.
 */
class UsuarioEntityTest {

    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID ID_ADMIN = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final Instant BLOQUEADO_ATE = Instant.parse("2026-03-01T10:15:00Z");
    private static final Instant APROVADO_EM = Instant.parse("2026-02-01T09:00:00Z");
    private static final Instant CRIADO_EM = Instant.parse("2026-01-01T08:00:00Z");

    private static Usuario usuarioCompleto() {
        return Usuario.reconstituir(
                ID,
                "ana@exemplo.com",
                "Ana Souza",
                "{bcrypt}$2a$10$hash",
                true,
                3,
                BLOQUEADO_ATE,
                Papel.ADMIN,
                Situacao.BLOQUEADO,
                7,
                APROVADO_EM,
                ID_ADMIN,
                CRIADO_EM);
    }

    /** Recém-cadastrado: os campos opcionais ficam nulos e os contadores zerados. */
    private static Usuario usuarioSemOpcionais() {
        return Usuario.reconstituir(
                ID,
                "bia@exemplo.com",
                "Bia Lima",
                "{bcrypt}$2a$10$outro",
                false,
                0,
                null,
                Papel.USUARIO,
                Situacao.PENDENTE,
                0,
                null,
                null,
                CRIADO_EM);
    }

    @Test
    void deCopiaCadaCampoParaACampoCertoDaEntidade() {
        // Lê os campos privados por reflexão: a ida e volta sozinha não pega dois campos trocados
        // nos dois sentidos (o valor iria para a coluna errada e voltaria para o campo certo).
        UsuarioEntity entidade = UsuarioEntity.de(usuarioCompleto());

        assertThat(entidade)
                .hasFieldOrPropertyWithValue("id", ID)
                .hasFieldOrPropertyWithValue("email", "ana@exemplo.com")
                .hasFieldOrPropertyWithValue("nome", "Ana Souza")
                .hasFieldOrPropertyWithValue("hashSenha", "{bcrypt}$2a$10$hash")
                .hasFieldOrPropertyWithValue("senhaTemporaria", true)
                .hasFieldOrPropertyWithValue("tentativasFalhas", 3)
                .hasFieldOrPropertyWithValue("bloqueadoAte", BLOQUEADO_ATE)
                .hasFieldOrPropertyWithValue("papel", Papel.ADMIN)
                .hasFieldOrPropertyWithValue("situacao", Situacao.BLOQUEADO)
                .hasFieldOrPropertyWithValue("versaoToken", 7)
                .hasFieldOrPropertyWithValue("aprovadoEm", APROVADO_EM)
                .hasFieldOrPropertyWithValue("aprovadoPor", ID_ADMIN)
                .hasFieldOrPropertyWithValue("criadoEm", CRIADO_EM);
    }

    @Test
    void idaEVoltaPreservaTodosOsCampos() {
        Usuario original = usuarioCompleto();

        Usuario devolvido = UsuarioEntity.de(original).paraDominio();

        assertThat(devolvido).usingRecursiveComparison().isEqualTo(original);
    }

    @Test
    void idaEVoltaPreservaOsCamposOpcionaisNulos() {
        Usuario original = usuarioSemOpcionais();

        Usuario devolvido = UsuarioEntity.de(original).paraDominio();

        assertThat(devolvido).usingRecursiveComparison().isEqualTo(original);
        assertThat(devolvido.getBloqueadoAte()).isNull();
        assertThat(devolvido.getAprovadoEm()).isNull();
        assertThat(devolvido.getAprovadoPor()).isNull();
    }

    @Test
    void paraDominioDevolveUmObjetoNovoACadaChamada() {
        // O adaptador devolve uma cópia: mexer no Usuario não altera a entidade gerenciada pelo Hibernate
        UsuarioEntity entidade = UsuarioEntity.de(usuarioCompleto());

        assertThat(entidade.paraDominio()).isNotSameAs(entidade.paraDominio());
    }

    @Test
    void oDevolvidoContinuaObedecendoAsRegrasDoDominio() {
        // Bloqueado e já aprovado antes: desbloquear volta para APROVADO, como no domínio
        Usuario devolvido = UsuarioEntity.de(usuarioCompleto()).paraDominio();

        devolvido.desbloquear();

        assertThat(devolvido.getSituacao()).isEqualTo(Situacao.APROVADO);
    }
}
