package br.com.contai.domain.conta.repository;

import br.com.contai.domain.conta.model.Conta;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Toda busca recebe o userId: conta de outro usuário volta vazia, e o caso de uso responde 404 (ADR 0010). */
public interface ContaRepository {

    Optional<Conta> buscarPorId(UUID id, UUID userId);

    /** Contas não arquivadas, em ordem de nome. */
    List<Conta> listarAtivas(UUID userId);

    /** Contas arquivadas, em ordem de nome. */
    List<Conta> listarArquivadas(UUID userId);

    /** Contas com esses ids, arquivadas ou não. Id de outro usuário fica de fora. */
    List<Conta> listarPorIds(Collection<UUID> ids, UUID userId);

    void salvar(Conta conta);

    void excluir(Conta conta);
}
