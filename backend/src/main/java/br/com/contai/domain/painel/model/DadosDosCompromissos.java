package br.com.contai.domain.painel.model;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Tudo o que os compromissos pendentes precisam, já buscado do banco. Permite calcular várias vezes, inclusive com uma
 * compra que não existe, sem buscar de novo.
 *
 * @param recorrencias todas as do usuário, inclusive as encerradas
 * @param cartoes todos os do usuário, arquivados também
 * @param compras todas as desses cartões
 * @param gravadas as faturas gravadas desses cartões
 */
public record DadosDosCompromissos(
        List<Recorrencia> recorrencias,
        List<Ocorrencia> ocorrencias,
        List<Cartao> cartoes,
        List<Compra> compras,
        List<FaturaGravada> gravadas) {

    public Compromissos ate(LocalDate limite, LocalDate hoje) {
        return CalculadoraDeCompromissos.ate(recorrencias, ocorrencias, cartoes, compras, gravadas, limite, hoje);
    }

    /** Os mesmos dados com uma compra a mais, só na memória. */
    public DadosDosCompromissos comCompra(Compra hipotetica) {
        List<Compra> todas = new ArrayList<>(compras);
        todas.add(hipotetica);
        return new DadosDosCompromissos(recorrencias, ocorrencias, cartoes, todas, gravadas);
    }

    public List<Compra> comprasDe(UUID cartaoId) {
        return compras.stream().filter(c -> c.getCartaoId().equals(cartaoId)).toList();
    }

    public FaturasDoCartao faturasDe(Cartao cartao) {
        return FaturasDoCartao.de(
                cartao,
                gravadas.stream()
                        .filter(f -> f.cartaoId().equals(cartao.getId()))
                        .toList());
    }
}
