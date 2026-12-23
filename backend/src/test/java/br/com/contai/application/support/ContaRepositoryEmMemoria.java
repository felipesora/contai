package br.com.contai.application.support;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Guarda e devolve cópias, como um banco: alterar uma conta sem chamar salvar não muda o que está guardado. */
public class ContaRepositoryEmMemoria implements ContaRepository {

    private final Map<UUID, Conta> porId = new LinkedHashMap<>();

    @Override
    public Optional<Conta> buscarPorId(UUID id, UUID userId) {
        return Optional.ofNullable(porId.get(id))
                .filter(c -> c.getUserId().equals(userId))
                .map(ContaRepositoryEmMemoria::copiar);
    }

    @Override
    public Optional<Conta> buscarInvestimentoTravando(UUID id, UUID userId) {
        return buscarPorId(id, userId).filter(c -> c.getTipo() == TipoConta.INVESTIMENTO);
    }

    @Override
    public List<Conta> listarAtivas(UUID userId) {
        return listar(userId, false);
    }

    @Override
    public List<Conta> listarArquivadas(UUID userId) {
        return listar(userId, true);
    }

    private List<Conta> listar(UUID userId, boolean arquivadas) {
        return porId.values().stream()
                .filter(c -> c.getUserId().equals(userId) && c.isArquivada() == arquivadas)
                .sorted(Comparator.comparing(Conta::getNome))
                .map(ContaRepositoryEmMemoria::copiar)
                .toList();
    }

    @Override
    public List<Conta> buscarPorIds(Collection<UUID> ids, UUID userId) {
        return porId.values().stream()
                .filter(c -> ids.contains(c.getId()) && c.getUserId().equals(userId))
                .map(ContaRepositoryEmMemoria::copiar)
                .toList();
    }

    @Override
    public void salvar(Conta conta) {
        porId.put(conta.getId(), copiar(conta));
    }

    @Override
    public void excluir(Conta conta) {
        porId.remove(conta.getId());
    }

    /** O que está guardado, sem filtro de usuário: só para as verificações dos testes. */
    public Optional<Conta> guardada(UUID id) {
        return Optional.ofNullable(porId.get(id)).map(ContaRepositoryEmMemoria::copiar);
    }

    private static Conta copiar(Conta c) {
        return Conta.reconstituir(
                c.getId(),
                c.getUserId(),
                c.getNome(),
                c.getTipo(),
                c.getInstituicao(),
                c.getProduto(),
                c.getSaldoInformado(),
                c.getDataReferencia(),
                c.isArquivada(),
                c.getCriadoEm());
    }
}
