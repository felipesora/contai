package br.com.contai.application.support;

import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.fatura.repository.FaturaRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** FaturaGravada é imutável, então não precisa de cópias como os outros repositórios em memória. */
public class FaturaRepositoryEmMemoria implements FaturaRepository {

    private final Map<UUID, FaturaGravada> porId = new LinkedHashMap<>();

    @Override
    public List<FaturaGravada> listarPorCartao(UUID cartaoId, UUID userId) {
        return porId.values().stream()
                .filter(f -> f.userId().equals(userId) && f.cartaoId().equals(cartaoId))
                .toList();
    }

    @Override
    public void salvar(FaturaGravada fatura) {
        porId.put(fatura.id(), fatura);
    }
}
