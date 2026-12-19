package br.com.contai.application.categoria.usecase;

import br.com.contai.application.categoria.dto.CategoriaDto;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Categorias ativas ou só as arquivadas, em ordem de tipo e nome. */
@Service
@Transactional(readOnly = true)
public class ListarCategoriasUseCase {

    private final CategoriaRepository categoriaRepository;
    private final CurrentUser currentUser;

    public ListarCategoriasUseCase(CategoriaRepository categoriaRepository, CurrentUser currentUser) {
        this.categoriaRepository = categoriaRepository;
        this.currentUser = currentUser;
    }

    public List<CategoriaDto> executar(boolean arquivadas) {
        UUID userId = currentUser.id();
        List<Categoria> categorias =
                arquivadas ? categoriaRepository.listarArquivadas(userId) : categoriaRepository.listarAtivas(userId);
        return categorias.stream().map(CategoriaDto::de).toList();
    }
}
