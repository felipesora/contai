package br.com.contai.application.recorrencia.usecase;

import br.com.contai.application.cartao.usecase.CartoesDoUsuario;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.conta.model.Conta;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Busca a conta ou o cartão de uma recorrência. De outro usuário é 404 (ADR 0010). */
@Component
public class DestinosDoUsuario {

    private final ContasDoUsuario contas;
    private final CartoesDoUsuario cartoes;

    public DestinosDoUsuario(ContasDoUsuario contas, CartoesDoUsuario cartoes) {
        this.contas = contas;
        this.cartoes = cartoes;
    }

    /** Id nulo devolve nulo. */
    public Destino buscar(UUID contaId, UUID cartaoId) {
        Conta conta = contaId == null ? null : contas.buscar(contaId);
        Cartao cartao = cartaoId == null ? null : cartoes.buscar(cartaoId);
        return new Destino(conta, cartao);
    }
}
