package br.com.contai.application.categoria.usecase;

import br.com.contai.application.categoria.dto.CategoriaDto;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CriarCategoriaUseCase {

    private final CategoriasDoUsuario categorias;
    private final CategoriaRepository categoriaRepository;
    private final CurrentUser currentUser;
    private final Clock clock;

    public CriarCategoriaUseCase(
            CategoriasDoUsuario categorias,
            CategoriaRepository categoriaRepository,
            CurrentUser currentUser,
            Clock clock) {
        this.categorias = categorias;
        this.categoriaRepository = categoriaRepository;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    public CategoriaDto executar(String nome, TipoCategoria tipo) {
        Categoria categoria = Categoria.criar(currentUser.id(), nome, tipo, clock);
        categorias.exigirNomeLivre(categoria);
        categoriaRepository.salvar(categoria);
        return CategoriaDto.de(categoria);
    }
}
