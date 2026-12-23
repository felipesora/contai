package br.com.contai.application.support;

import br.com.contai.domain.investimento.model.ValorInformado;
import br.com.contai.domain.investimento.repository.ValorInformadoRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public class ValorInformadoRepositoryEmMemoria implements ValorInformadoRepository {

    private final List<ValorInformado> valores = new ArrayList<>();

    @Override
    public List<ValorInformado> listarPorContas(Collection<UUID> contaIds, UUID userId) {
        return valores.stream()
                .filter(v -> v.userId().equals(userId) && contaIds.contains(v.contaId()))
                .toList();
    }

    @Override
    public void salvar(ValorInformado valor) {
        excluir(valor);
        valores.add(valor);
    }

    @Override
    public void excluir(ValorInformado valor) {
        valores.removeIf(v -> v.id().equals(valor.id()));
    }
}
