package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Só a aprovação cria a lista inicial de categorias (ADR 0024). Cadastro não, porque qualquer pessoa se cadastra
 * e um cadastro recusado deixaria categorias sem uso; desbloquear não, porque não é aprovar de novo.
 */
class CategoriasNaAprovacaoTest {

    private final CenarioAdmin cenario = new CenarioAdmin();
    private final CadastrarUseCase cadastrar =
            new CadastrarUseCase(cenario.usuarios, cenario.codificador, cenario.relogio);
    private final AprovarUsuarioUseCase aprovar = new AprovarUsuarioUseCase(
            cenario.usuarios, cenario.comoAdmin(), cenario.criadorCategorias, cenario.relogio);
    private final RecusarUsuarioUseCase recusar = new RecusarUsuarioUseCase(cenario.usuarios, cenario.comoAdmin());
    private final BloquearUsuarioUseCase bloquear =
            new BloquearUsuarioUseCase(cenario.usuarios, cenario.tokens, cenario.comoAdmin(), cenario.relogio);
    private final DesbloquearUsuarioUseCase desbloquear =
            new DesbloquearUsuarioUseCase(cenario.usuarios, cenario.comoAdmin());

    private UUID cadastrado() {
        return cadastrar
                .executar("Pessoa", "pessoa-" + UUID.randomUUID() + "@email.com", CenarioAdmin.SENHA)
                .id();
    }

    @Test
    void cadastrarNaoCriaCategorias() {
        cadastrado();

        assertThat(cenario.categorias.guardadas()).isEmpty();
    }

    @Test
    void recusarNaoCriaCategorias() {
        recusar.executar(cadastrado());

        assertThat(cenario.categorias.guardadas()).isEmpty();
    }

    @Test
    void bloquearEDesbloquearQuemNuncaFoiAprovadoNaoCriaCategorias() {
        UUID pessoa = cadastrado();

        bloquear.executar(pessoa);
        desbloquear.executar(pessoa);

        assertThat(cenario.salvo(pessoa).getSituacao()).isEqualTo(Situacao.PENDENTE);
        assertThat(cenario.categorias.guardadas()).isEmpty();
    }

    @Test
    void desbloquearQuemJaFoiAprovadoNaoRepeteNemRefazAsCategorias() {
        UUID pessoa = cadastrado();
        aprovar.executar(pessoa);
        Categoria mercado = cenario.categorias
                .buscarPorNome(pessoa, TipoCategoria.DESPESA, "Mercado")
                .orElseThrow();
        mercado.renomear("Supermercado");
        cenario.categorias.salvar(mercado);

        bloquear.executar(pessoa);
        desbloquear.executar(pessoa);

        Usuario desbloqueado = cenario.salvo(pessoa);
        assertThat(desbloqueado.getSituacao()).isEqualTo(Situacao.APROVADO);
        assertThat(cenario.categorias.listarAtivas(pessoa))
                .hasSize(14)
                .extracting(Categoria::getNome)
                .contains("Supermercado")
                .doesNotContain("Mercado");
    }
}
