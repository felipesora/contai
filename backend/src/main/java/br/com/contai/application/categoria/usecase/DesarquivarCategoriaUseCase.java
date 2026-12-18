package br.com.contai.application.categoria.usecase;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class DesarquivarCategoriaUseCase {

    private final CategoriasDoUsuario categorias;
    private final CategoriaRepository categoriaRepository;

    public DesarquivarCategoriaUseCase(CategoriasDoUsuario categorias, CategoriaRepository categoriaRepository) {
        this.categorias = categorias;
        this.categoriaRepository = categoriaRepository;
    }

    public void executar(UUID categoriaId) {
        Categoria categoria = categorias.buscar(categoriaId);
        categoria.desarquivar();
        categoriaRepository.salvar(categoria);
    }
}
