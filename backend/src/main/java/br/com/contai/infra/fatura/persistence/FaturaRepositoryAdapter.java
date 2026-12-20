package br.com.contai.infra.fatura.persistence;

import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.fatura.repository.FaturaRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class FaturaRepositoryAdapter implements FaturaRepository {

    private final FaturaJpaRepository jpa;

    FaturaRepositoryAdapter(FaturaJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<FaturaGravada> listarPorCartao(UUID cartaoId, UUID userId) {
        return jpa.findByCartaoIdAndUserId(cartaoId, userId).stream()
                .map(FaturaEntity::paraDominio)
                .toList();
    }

    @Override
    public List<FaturaGravada> listarPorCartoes(Collection<UUID> cartaoIds, UUID userId) {
        if (cartaoIds.isEmpty()) {
            return List.of(); // "in ()" vazio não é SQL válido
        }
        return jpa.findByCartaoIdInAndUserId(cartaoIds, userId).stream()
                .map(FaturaEntity::paraDominio)
                .toList();
    }

    @Override
    public Optional<FaturaGravada> buscar(UUID cartaoId, YearMonth mesReferencia, UUID userId) {
        LocalDate dia1 = mesReferencia.atDay(1);
        Optional<FaturaEntity> linha = jpa.findByCartaoIdAndMesReferenciaAndUserId(cartaoId, dia1, userId);
        return linha.map(FaturaEntity::paraDominio);
    }

    @Override
    public List<FaturaGravada> listarPorPagamentos(Collection<UUID> lancamentoIds, UUID userId) {
        if (lancamentoIds.isEmpty()) {
            return List.of(); // "in ()" vazio não é SQL válido
        }
        return jpa.findByLancamentoIdInAndUserId(lancamentoIds, userId).stream()
                .map(FaturaEntity::paraDominio)
                .toList();
    }

    @Override
    public void salvar(FaturaGravada fatura) {
        jpa.save(FaturaEntity.de(fatura));
    }
}
