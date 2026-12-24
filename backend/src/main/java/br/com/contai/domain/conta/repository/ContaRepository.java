package br.com.contai.domain.conta.repository;

import br.com.contai.domain.conta.model.Conta;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Toda busca recebe o userId: conta de outro usuário volta vazia, e o caso de uso responde 404 (ADR 0010). */
public interface ContaRepository {

    Optional<Conta> buscarPorId(UUID id, UUID userId);

    /**
     * Só conta do tipo INVESTIMENTO, com a linha travada até o fim da transação de quem chamou. Chame antes de
     * qualquer outra leitura da conta na mesma transação, ou o que se lê pode ser de antes da trava.
     */
    Optional<Conta> buscarInvestimentoTravando(UUID id, UUID userId);

    /** Contas não arquivadas, em ordem de nome. */
    List<Conta> listarAtivas(UUID userId);

    /** Contas arquivadas, em ordem de nome. */
    List<Conta> listarArquivadas(UUID userId);

    /**
     * As contas do usuário com esses ids, arquivadas ou não, numa consulta só: os lançamentos do mês precisam do
     * nome de contas arquivadas, para o histórico continuar igual.
     */
    List<Conta> buscarPorIds(Collection<UUID> ids, UUID userId);

    void salvar(Conta conta);

    void excluir(Conta conta);
}
