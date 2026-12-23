package br.com.contai.application.support;

import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Guarda e devolve cópias, como um banco: alterar uma compra sem chamar salvar não muda o que está guardado. */
public class CompraRepositoryEmMemoria implements CompraRepository {

    private final Map<UUID, Compra> porId = new LinkedHashMap<>();

    @Override
    public Optional<Compra> buscarPorId(UUID id, UUID userId) {
        return Optional.ofNullable(porId.get(id))
                .filter(c -> c.getUserId().equals(userId))
                .map(CompraRepositoryEmMemoria::copiar);
    }

    @Override
    public Optional<UUID> buscarCartaoId(UUID id, UUID userId) {
        return buscarPorId(id, userId).map(Compra::getCartaoId);
    }

    @Override
    public List<Compra> listarPorCartao(UUID cartaoId, UUID userId) {
        return porId.values().stream()
                .filter(c -> c.getUserId().equals(userId) && c.getCartaoId().equals(cartaoId))
                .map(CompraRepositoryEmMemoria::copiar)
                .toList();
    }

    @Override
    public List<Compra> listarPorCartoes(Collection<UUID> cartaoIds, UUID userId) {
        return cartaoIds.stream()
                .flatMap(cartaoId -> listarPorCartao(cartaoId, userId).stream())
                .toList();
    }

    @Override
    public List<Compra> listarPorPeriodo(LocalDate inicio, LocalDate fim, UUID userId) {
        return porId.values().stream()
                .filter(c -> c.getUserId().equals(userId))
                .filter(c -> !c.getData().isBefore(inicio) && !c.getData().isAfter(fim))
                .map(CompraRepositoryEmMemoria::copiar)
                .toList();
    }

    @Override
    public boolean existePorCartao(UUID cartaoId, UUID userId) {
        return !listarPorCartao(cartaoId, userId).isEmpty();
    }

    @Override
    public boolean existePorCategoria(UUID categoriaId, UUID userId) {
        return porId.values().stream()
                .anyMatch(c -> c.getUserId().equals(userId) && categoriaId.equals(c.getCategoriaId()));
    }

    @Override
    public void salvar(Compra compra) {
        porId.put(compra.getId(), copiar(compra));
    }

    @Override
    public void excluir(Compra compra) {
        porId.remove(compra.getId());
    }

    /** O que está guardado, sem filtro de usuário: só para as verificações dos testes. */
    public Optional<Compra> guardada(UUID id) {
        return Optional.ofNullable(porId.get(id)).map(CompraRepositoryEmMemoria::copiar);
    }

    private static Compra copiar(Compra c) {
        return Compra.reconstituir(
                c.getId(),
                c.getUserId(),
                c.getCartaoId(),
                c.getTipo(),
                c.getValor(),
                c.getParcelas(),
                c.getParcelasAnteriores(),
                c.getData(),
                c.getDescricao(),
                c.getCategoriaId(),
                c.getPrimeiraFatura(),
                c.isFaturaEscolhida(),
                c.getCriadoEm());
    }
}
