package br.com.contai.infra.categoria.persistence;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class CategoriaRepositoryAdapter implements CategoriaRepository {

    private final CategoriaJpaRepository jpa;

    CategoriaRepositoryAdapter(CategoriaJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Categoria> buscarPorId(UUID id, UUID userId) {
        return jpa.findByIdAndUserId(id, userId).map(CategoriaEntity::paraDominio);
    }

    @Override
    public Optional<Categoria> buscarPorNome(UUID userId, TipoCategoria tipo, String nome) {
        return jpa.buscarPorNome(userId, tipo, nome).map(CategoriaEntity::paraDominio);
    }

    @Override
    public List<Categoria> listarAtivas(UUID userId) {
        return jpa.findByUserIdAndArquivadaFalseOrderByTipoAscNomeAsc(userId).stream()
                .map(CategoriaEntity::paraDominio)
                .toList();
    }

    @Override
    public List<Categoria> listarArquivadas(UUID userId) {
        return jpa.findByUserIdAndArquivadaTrueOrderByTipoAscNomeAsc(userId).stream()
                .map(CategoriaEntity::paraDominio)
                .toList();
    }

    @Override
    public List<Categoria> buscarPorIds(Collection<UUID> ids, UUID userId) {
        if (ids.isEmpty()) {
            return List.of(); // "in ()" vazio não é SQL válido
        }
        return jpa.findByIdInAndUserId(ids, userId).stream()
                .map(CategoriaEntity::paraDominio)
                .toList();
    }

    @Override
    public void salvar(Categoria categoria) {
        jpa.save(CategoriaEntity.de(categoria));
    }

    @Override
    public void excluir(Categoria categoria) {
        jpa.deleteById(categoria.getId());
    }
}
