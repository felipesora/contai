package br.com.contai.application.categoria.usecase;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A categoria arquivada sai das opções, mas continua nos lançamentos que já a usam. */
@Service
@Transactional
public class ArquivarCategoriaUseCase {

    private final CategoriasDoUsuario categorias;
    private final CategoriaRepository categoriaRepository;

    public ArquivarCategoriaUseCase(CategoriasDoUsuario categorias, CategoriaRepository categoriaRepository) {
        this.categorias = categorias;
        this.categoriaRepository = categoriaRepository;
    }

    public void executar(UUID categoriaId) {
        Categoria categoria = categorias.buscar(categoriaId);
        categoria.arquivar();
        categoriaRepository.salvar(categoria);
    }
}
