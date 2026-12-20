package br.com.contai.domain.fatura.repository;

import br.com.contai.domain.fatura.model.FaturaGravada;
import java.util.List;
import java.util.UUID;

/** Toda busca recebe o userId (ADR 0010). */
public interface FaturaRepository {

    /** Só as que a pessoa pagou ou ajustou; as outras não têm linha. */
    List<FaturaGravada> listarPorCartao(UUID cartaoId, UUID userId);

    void salvar(FaturaGravada fatura);
}
