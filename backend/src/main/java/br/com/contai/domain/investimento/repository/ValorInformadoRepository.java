package br.com.contai.domain.investimento.repository;

import br.com.contai.domain.investimento.model.ValorInformado;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Toda busca recebe o userId (ADR 0010). */
public interface ValorInformadoRepository {

    /** De vários produtos numa consulta só, sem ordem garantida. */
    List<ValorInformado> listarPorContas(Collection<UUID> contaIds, UUID userId);

    void salvar(ValorInformado valor);

    void excluir(ValorInformado valor);
}
