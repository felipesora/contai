package br.com.contai.application.categoria.usecase;

import br.com.contai.application.categoria.dto.CategoriaDto;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class RenomearCategoriaUseCase {

    private final CategoriasDoUsuario categorias;
    private final CategoriaRepository categoriaRepository;

    public RenomearCategoriaUseCase(CategoriasDoUsuario categorias, CategoriaRepository categoriaRepository) {
        this.categorias = categorias;
        this.categoriaRepository = categoriaRepository;
    }

    public CategoriaDto executar(UUID categoriaId, String nome) {
        Categoria categoria = categorias.buscar(categoriaId);
        categoria.renomear(nome);
        categorias.exigirNomeLivre(categoria);
        categoriaRepository.salvar(categoria);
        return CategoriaDto.de(categoria);
    }
}
