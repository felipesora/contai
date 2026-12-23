package br.com.contai.application.investimento.usecase;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.investimento.model.ValorInformado;
import br.com.contai.domain.investimento.repository.ValorInformadoRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

/** Grava um valor informado, no lugar do que já houver naquele dia. */
@Component
public class ValoresDoProduto {

    private final ValorInformadoRepository valorRepository;
    private final Clock clock;

    public ValoresDoProduto(ValorInformadoRepository valorRepository, Clock clock) {
        this.valorRepository = valorRepository;
        this.clock = clock;
    }

    /** @param calculo do produto, lido depois da trava */
    public void informar(Conta produto, CalculoDoProduto calculo, BigDecimal valor, LocalDate data) {
        ValorInformado informado = calculo.valorDoDia(data)
                .map(existente -> existente.informarDeNovo(valor, clock))
                .orElseGet(() -> ValorInformado.novo(produto.getUserId(), produto.getId(), valor, data, clock));
        valorRepository.salvar(informado);
    }
}
