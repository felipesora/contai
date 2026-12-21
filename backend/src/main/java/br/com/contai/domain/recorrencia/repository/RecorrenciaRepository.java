package br.com.contai.domain.recorrencia.repository;

import br.com.contai.domain.recorrencia.model.Recorrencia;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Toda busca recebe o userId: recorrência de outro usuário volta vazia, e o caso de uso responde 404 (ADR 0010). */
public interface RecorrenciaRepository {

    Optional<Recorrencia> buscarPorId(UUID id, UUID userId);

    /** Sem fim, ou com fim no mês atual ou depois, em ordem de nome. */
    List<Recorrencia> listarNaoEncerradas(UUID userId, YearMonth mesAtual);

    /** Com fim antes do mês atual, em ordem de nome. */
    List<Recorrencia> listarEncerradas(UUID userId, YearMonth mesAtual);

    /** Todas, encerradas também: uma encerrada ainda pode ter atrasados e confirmados. */
    List<Recorrencia> listarTodas(UUID userId);

    /** Encerrada ou não: a chave estrangeira impede excluir a conta de qualquer uma. */
    boolean existePorConta(UUID contaId, UUID userId);

    /** Encerrada ou não: a chave estrangeira impede excluir o cartão de qualquer uma. */
    boolean existePorCartao(UUID cartaoId, UUID userId);

    /** Encerrada ou não: a chave estrangeira impede excluir a categoria de qualquer uma. */
    boolean existePorCategoria(UUID categoriaId, UUID userId);

    /**
     * Como o {@link #buscarPorId}, mas trava a linha até o fim da transação (SELECT ... FOR UPDATE). Quem confirma,
     * encerra ou exclui espera quem chegou antes: dois toques em "Recebi" não criam dois lançamentos. Exige
     * transação aberta.
     */
    Optional<Recorrencia> buscarPorIdTravando(UUID id, UUID userId);

    void salvar(Recorrencia recorrencia);

    void excluir(Recorrencia recorrencia);
}
