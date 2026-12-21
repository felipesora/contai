package br.com.contai.infra.cartao.persistence;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class CartaoRepositoryAdapter implements CartaoRepository {

    private final CartaoJpaRepository jpa;

    CartaoRepositoryAdapter(CartaoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Cartao> buscarPorId(UUID id, UUID userId) {
        return jpa.findByIdAndUserId(id, userId).map(CartaoEntity::paraDominio);
    }

    /** MANDATORY: fora de transação, a trava seria solta logo depois do SELECT e não protegeria nada. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Cartao> buscarPorIdTravando(UUID id, UUID userId) {
        return jpa.buscarPorIdTravando(id, userId).map(CartaoEntity::paraDominio);
    }

    @Override
    public List<Cartao> listarAtivos(UUID userId) {
        return jpa.findByUserIdAndArquivadoFalseOrderByNomeAsc(userId).stream()
                .map(CartaoEntity::paraDominio)
                .toList();
    }

    @Override
    public List<Cartao> listarArquivados(UUID userId) {
        return jpa.findByUserIdAndArquivadoTrueOrderByNomeAsc(userId).stream()
                .map(CartaoEntity::paraDominio)
                .toList();
    }

    @Override
    public List<Cartao> buscarPorIds(Collection<UUID> ids, UUID userId) {
        if (ids.isEmpty()) {
            return List.of(); // "in ()" vazio não é SQL válido
        }
        return jpa.findByIdInAndUserId(ids, userId).stream()
                .map(CartaoEntity::paraDominio)
                .toList();
    }

    @Override
    public boolean existePorConta(UUID contaId, UUID userId) {
        return jpa.existsByContaIdAndUserId(contaId, userId);
    }

    @Override
    public void salvar(Cartao cartao) {
        jpa.save(CartaoEntity.de(cartao));
    }

    /** As linhas de fatura saem junto, pelo ON DELETE CASCADE da V6. */
    @Override
    public void excluir(Cartao cartao) {
        jpa.deleteById(cartao.getId());
    }
}
