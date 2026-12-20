package br.com.contai.infra.fatura.persistence;

import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.fatura.repository.FaturaRepository;
import java.util.List;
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
    public void salvar(FaturaGravada fatura) {
        jpa.save(FaturaEntity.de(fatura));
    }
}
