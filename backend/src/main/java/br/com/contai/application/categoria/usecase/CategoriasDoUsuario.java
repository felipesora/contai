package br.com.contai.application.categoria.usecase;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Parte comum dos casos de uso de categoria. Categoria de outro usuário é 404 (ADR 0010). */
@Component
public class CategoriasDoUsuario {

    private final CategoriaRepository categoriaRepository;
    private final CurrentUser currentUser;

    public CategoriasDoUsuario(CategoriaRepository categoriaRepository, CurrentUser currentUser) {
        this.categoriaRepository = categoriaRepository;
        this.currentUser = currentUser;
    }

    public Categoria buscar(UUID categoriaId) {
        return categoriaRepository
                .buscarPorId(categoriaId, currentUser.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Categoria não encontrada."));
    }

    /** Para um campo opcional: id nulo devolve nulo; id que não é do usuário continua sendo 404. */
    public Categoria buscarOpcional(UUID categoriaId) {
        return categoriaId == null ? null : buscar(categoriaId);
    }

    /** Categoria arquivada não aparece nas opções e não é escolhida em lançamento novo. */
    public Categoria buscarAtiva(UUID categoriaId) {
        Categoria categoria = buscar(categoriaId);
        if (categoria.isArquivada()) {
            throw new RegraDeNegocioException("A categoria está arquivada.");
        }
        return categoria;
    }

    /**
     * Confere antes de gravar que nenhuma outra categoria do mesmo tipo tem esse nome, sem diferenciar
     * maiúsculas e contando as arquivadas. O índice único da V4 é a última defesa: sozinho, viraria um erro 500.
     * A própria categoria é ignorada, para renomear "mercado" para "Mercado" funcionar.
     */
    public void exigirNomeLivre(Categoria categoria) {
        categoriaRepository
                .buscarPorNome(categoria.getUserId(), categoria.getTipo(), categoria.getNome())
                .filter(outra -> !outra.getId().equals(categoria.getId()))
                .ifPresent(outra -> {
                    String tipo = categoria.getTipo().name().toLowerCase(Locale.ROOT);
                    // Sem o aviso, a pessoa não acha a repetida na lista de ativas e não entende o erro
                    if (outra.isArquivada()) {
                        throw new RegraDeNegocioException("Já existe uma categoria de " + tipo
                                + " arquivada com esse nome. Desarquive-a para usar de novo.");
                    }
                    throw new RegraDeNegocioException("Já existe uma categoria de " + tipo + " com esse nome.");
                });
    }
}
