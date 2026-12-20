package br.com.contai.domain.cartao.repository;

import br.com.contai.domain.cartao.model.Compra;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Toda busca recebe o userId: compra de outro usuário volta vazia, e o caso de uso responde 404 (ADR 0010). */
public interface CompraRepository {

    Optional<Compra> buscarPorId(UUID id, UUID userId);

    /**
     * Só o cartão da compra, sem carregá-la: quem vai mudar a compra trava o cartão primeiro e só depois lê a compra.
     * Se a lesse antes, continuaria vendo os valores velhos depois de esperar a trava.
     */
    Optional<UUID> buscarCartaoId(UUID id, UUID userId);

    /** Todas as do cartão, de qualquer fatura. */
    List<Compra> listarPorCartao(UUID cartaoId, UUID userId);

    /** Como o {@link #listarPorCartao}, de vários cartões numa consulta só. */
    List<Compra> listarPorCartoes(Collection<UUID> cartaoIds, UUID userId);

    /** De todos os cartões do usuário, arquivados também, com data entre as duas, inclusive. */
    List<Compra> listarPorPeriodo(LocalDate inicio, LocalDate fim, UUID userId);

    /** A chave estrangeira impede excluir um cartão com compras. */
    boolean existePorCartao(UUID cartaoId, UUID userId);

    /** A chave estrangeira impede excluir uma categoria usada por uma compra. */
    boolean existePorCategoria(UUID categoriaId, UUID userId);

    void salvar(Compra compra);

    void excluir(Compra compra);
}
