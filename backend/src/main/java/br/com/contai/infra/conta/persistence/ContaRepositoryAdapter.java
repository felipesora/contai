package br.com.contai.infra.conta.persistence;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class ContaRepositoryAdapter implements ContaRepository {

    private final ContaJpaRepository jpa;

    ContaRepositoryAdapter(ContaJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Conta> buscarPorId(UUID id, UUID userId) {
        return jpa.findByIdAndUserId(id, userId).map(ContaEntity::paraDominio);
    }

    // Fora de uma transação, a trava seria solta logo depois do SELECT
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Conta> buscarInvestimentoTravando(UUID id, UUID userId) {
        return jpa.buscarInvestimentoTravando(id, userId).map(ContaEntity::paraDominio);
    }

    @Override
    public List<Conta> listarAtivas(UUID userId) {
        return jpa.findByUserIdAndArquivadaFalseOrderByNomeAsc(userId).stream()
                .map(ContaEntity::paraDominio)
                .toList();
    }

    @Override
    public List<Conta> listarArquivadas(UUID userId) {
        return jpa.findByUserIdAndArquivadaTrueOrderByNomeAsc(userId).stream()
                .map(ContaEntity::paraDominio)
                .toList();
    }

    @Override
    public List<Conta> buscarPorIds(Collection<UUID> ids, UUID userId) {
        if (ids.isEmpty()) {
            return List.of(); // "in ()" vazio não é SQL válido
        }
        return jpa.findByIdInAndUserId(ids, userId).stream()
                .map(ContaEntity::paraDominio)
                .toList();
    }

    @Override
    public void salvar(Conta conta) {
        jpa.save(ContaEntity.de(conta));
    }

    @Override
    public void excluir(Conta conta) {
        jpa.deleteById(conta.getId());
    }
}
