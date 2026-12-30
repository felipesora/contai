package br.com.contai.domain.painel.model;

import br.com.contai.domain.recorrencia.model.Previsto;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Os compromissos pendentes como movimentos do saldo, para "Posso comprar?" (ADR 0031). Despesa e fatura atrasadas
 * contam hoje, porque o dinheiro ainda vai sair. Receita atrasada não conta, ao contrário do {@link SaldoPrevisto}:
 * contar com um dinheiro que não chegou aprovaria uma compra que não cabe.
 */
public record MovimentosPrevistos(List<Movimento> movimentos, boolean temReceitaAtrasada) {

    public MovimentosPrevistos {
        movimentos = List.copyOf(movimentos);
    }

    /** @param contasDoSaldo as contas que formam o saldo atual, como no {@link SaldoPrevisto} */
    public static MovimentosPrevistos de(Compromissos compromissos, Set<UUID> contasDoSaldo, LocalDate hoje) {
        List<Movimento> movimentos = new ArrayList<>();
        boolean temReceitaAtrasada = false;
        for (Previsto previsto : compromissos.recorrenciasNaConta()) {
            if (!contasDoSaldo.contains(previsto.contaId())) {
                continue;
            }
            boolean receita = previsto.tipo() == TipoMovimento.RECEITA;
            if (receita && previsto.data().isBefore(hoje)) {
                temReceitaAtrasada = true;
                continue;
            }
            movimentos.add(new Movimento(
                    hojeOuDepois(previsto.data(), hoje),
                    previsto.valor(),
                    receita ? Movimento.Tipo.RECEITA : Movimento.Tipo.DESPESA));
        }
        for (FaturaAPagar fatura : compromissos.faturas()) {
            movimentos.add(
                    new Movimento(hojeOuDepois(fatura.vencimento(), hoje), fatura.aPagar(), Movimento.Tipo.FATURA));
        }
        return new MovimentosPrevistos(movimentos, temReceitaAtrasada);
    }

    private static LocalDate hojeOuDepois(LocalDate data, LocalDate hoje) {
        return data.isBefore(hoje) ? hoje : data;
    }
}
