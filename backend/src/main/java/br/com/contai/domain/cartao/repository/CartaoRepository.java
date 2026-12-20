package br.com.contai.domain.cartao.repository;

import br.com.contai.domain.cartao.model.Cartao;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Toda busca recebe o userId: cartão de outro usuário volta vazio, e o caso de uso responde 404 (ADR 0010). */
public interface CartaoRepository {

    Optional<Cartao> buscarPorId(UUID id, UUID userId);

    /**
     * Como o {@link #buscarPorId}, mas trava a linha até o fim da transação (SELECT ... FOR UPDATE). Toda escrita de
     * compra trava o cartão, e o pagamento da fatura também: sem isso, uma compra poderia entrar na fatura no mesmo
     * instante em que ela é paga, e o total pago não bateria mais. Exige transação aberta.
     */
    Optional<Cartao> buscarPorIdTravando(UUID id, UUID userId);

    /** Cartões não arquivados, em ordem de nome. */
    List<Cartao> listarAtivos(UUID userId);

    /** Cartões arquivados, em ordem de nome. */
    List<Cartao> listarArquivados(UUID userId);

    /** Os cartões do usuário com esses ids, arquivados ou não, numa consulta só. */
    List<Cartao> buscarPorIds(Collection<UUID> ids, UUID userId);

    /** Arquivado ou não: a chave estrangeira impede excluir a conta de qualquer um. */
    boolean existePorConta(UUID contaId, UUID userId);

    void salvar(Cartao cartao);

    void excluir(Cartao cartao);
}
