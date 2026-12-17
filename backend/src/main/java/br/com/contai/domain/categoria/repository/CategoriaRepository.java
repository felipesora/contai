package br.com.contai.domain.categoria.repository;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Toda busca recebe o userId: categoria de outro usuário volta vazia, e o caso de uso responde 404 (ADR 0010). */
public interface CategoriaRepository {

    Optional<Categoria> buscarPorId(UUID id, UUID userId);

    /** Categoria do usuário com esse nome e tipo, sem diferenciar maiúsculas, arquivada ou não. */
    Optional<Categoria> buscarPorNome(UUID userId, TipoCategoria tipo, String nome);

    /** Categorias não arquivadas, em ordem de tipo e nome. */
    List<Categoria> listarAtivas(UUID userId);

    /** Categorias arquivadas, em ordem de tipo e nome. */
    List<Categoria> listarArquivadas(UUID userId);

    void salvar(Categoria categoria);
}
