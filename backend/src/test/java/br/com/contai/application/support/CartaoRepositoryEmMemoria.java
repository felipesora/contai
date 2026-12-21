package br.com.contai.application.support;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Guarda e devolve cópias, como um banco: alterar um cartão sem chamar salvar não muda o que está guardado. */
public class CartaoRepositoryEmMemoria implements CartaoRepository {

    private final Map<UUID, Cartao> porId = new LinkedHashMap<>();

    @Override
    public Optional<Cartao> buscarPorId(UUID id, UUID userId) {
        return Optional.ofNullable(porId.get(id))
                .filter(c -> c.getUserId().equals(userId))
                .map(CartaoRepositoryEmMemoria::copiar);
    }

    /** Aqui não há concorrência: trava nenhuma, só a mesma busca. */
    @Override
    public Optional<Cartao> buscarPorIdTravando(UUID id, UUID userId) {
        return buscarPorId(id, userId);
    }

    @Override
    public List<Cartao> listarAtivos(UUID userId) {
        return listar(userId, false);
    }

    @Override
    public List<Cartao> listarArquivados(UUID userId) {
        return listar(userId, true);
    }

    private List<Cartao> listar(UUID userId, boolean arquivados) {
        return porId.values().stream()
                .filter(c -> c.getUserId().equals(userId) && c.isArquivado() == arquivados)
                .sorted(Comparator.comparing(Cartao::getNome))
                .map(CartaoRepositoryEmMemoria::copiar)
                .toList();
    }

    @Override
    public List<Cartao> buscarPorIds(Collection<UUID> ids, UUID userId) {
        return porId.values().stream()
                .filter(c -> ids.contains(c.getId()) && c.getUserId().equals(userId))
                .map(CartaoRepositoryEmMemoria::copiar)
                .toList();
    }

    @Override
    public boolean existePorConta(UUID contaId, UUID userId) {
        return porId.values().stream()
                .anyMatch(c -> c.getUserId().equals(userId) && c.getContaId().equals(contaId));
    }

    @Override
    public void salvar(Cartao cartao) {
        porId.put(cartao.getId(), copiar(cartao));
    }

    @Override
    public void excluir(Cartao cartao) {
        porId.remove(cartao.getId());
    }

    /** O que está guardado, sem filtro de usuário: só para as verificações dos testes. */
    public Optional<Cartao> guardado(UUID id) {
        return Optional.ofNullable(porId.get(id)).map(CartaoRepositoryEmMemoria::copiar);
    }

    private static Cartao copiar(Cartao c) {
        return Cartao.reconstituir(
                c.getId(),
                c.getUserId(),
                c.getNome(),
                c.getContaId(),
                c.getLimite(),
                c.getRegras(),
                c.getPrimeiraFatura(),
                c.isArquivado(),
                c.getCriadoEm());
    }
}
