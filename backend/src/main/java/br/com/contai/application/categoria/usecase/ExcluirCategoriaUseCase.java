package br.com.contai.application.categoria.usecase;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Só categoria que nenhum lançamento nem recorrência usa; senão, a resposta é 422 e o caminho é arquivar.
 */
@Service
@Transactional
public class ExcluirCategoriaUseCase {

    private final CategoriasDoUsuario categorias;
    private final CategoriaRepository categoriaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final RecorrenciaRepository recorrenciaRepository;

    public ExcluirCategoriaUseCase(
            CategoriasDoUsuario categorias,
            CategoriaRepository categoriaRepository,
            LancamentoRepository lancamentoRepository,
            RecorrenciaRepository recorrenciaRepository) {
        this.categorias = categorias;
        this.categoriaRepository = categoriaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.recorrenciaRepository = recorrenciaRepository;
    }

    public void executar(UUID categoriaId) {
        Categoria categoria = categorias.buscar(categoriaId);
        if (lancamentoRepository.existePorCategoria(categoria.getId(), categoria.getUserId())) {
            throw new RegraDeNegocioException("A categoria tem lançamentos. Arquive-a para tirar das opções.");
        }
        // Sem esta verificação, a chave estrangeira de recorrencia recusaria a exclusão com um erro 500
        if (recorrenciaRepository.existePorCategoria(categoria.getId(), categoria.getUserId())) {
            throw new RegraDeNegocioException(
                    "A categoria é usada por uma recorrência. Arquive-a para tirar das opções.");
        }
        categoriaRepository.excluir(categoria);
    }
}
