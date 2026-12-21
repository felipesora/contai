package br.com.contai.infra.cartao.persistence;

import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class CompraRepositoryAdapter implements CompraRepository {

    private final CompraJpaRepository jpa;

    CompraRepositoryAdapter(CompraJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Compra> buscarPorId(UUID id, UUID userId) {
        return jpa.findByIdAndUserId(id, userId).map(CompraEntity::paraDominio);
    }

    @Override
    public Optional<UUID> buscarCartaoId(UUID id, UUID userId) {
        return jpa.buscarCartaoId(id, userId);
    }

    @Override
    public List<Compra> listarPorCartao(UUID cartaoId, UUID userId) {
        return jpa.findByCartaoIdAndUserId(cartaoId, userId).stream()
                .map(CompraEntity::paraDominio)
                .toList();
    }

    @Override
    public List<Compra> listarPorCartoes(Collection<UUID> cartaoIds, UUID userId) {
        if (cartaoIds.isEmpty()) {
            return List.of(); // "in ()" vazio não é SQL válido
        }
        return jpa.findByCartaoIdInAndUserId(cartaoIds, userId).stream()
                .map(CompraEntity::paraDominio)
                .toList();
    }

    @Override
    public List<Compra> listarPorPeriodo(LocalDate inicio, LocalDate fim, UUID userId) {
        return jpa.findByUserIdAndDataBetween(userId, inicio, fim).stream()
                .map(CompraEntity::paraDominio)
                .toList();
    }

    @Override
    public boolean existePorCartao(UUID cartaoId, UUID userId) {
        return jpa.existsByCartaoIdAndUserId(cartaoId, userId);
    }

    @Override
    public boolean existePorCategoria(UUID categoriaId, UUID userId) {
        return jpa.existsByCategoriaIdAndUserId(categoriaId, userId);
    }

    @Override
    public void salvar(Compra compra) {
        jpa.save(CompraEntity.de(compra));
    }

    @Override
    public void excluir(Compra compra) {
        jpa.deleteById(compra.getId());
    }
}
