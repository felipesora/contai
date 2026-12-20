package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.CartaoDto;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.conta.model.Conta;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EditarCartaoUseCase {

    private final CartoesDoUsuario cartoes;
    private final ContasDoUsuario contas;
    private final CartaoRepository cartaoRepository;

    public EditarCartaoUseCase(CartoesDoUsuario cartoes, ContasDoUsuario contas, CartaoRepository cartaoRepository) {
        this.cartoes = cartoes;
        this.contas = contas;
        this.cartaoRepository = cartaoRepository;
    }

    public CartaoDto executar(UUID cartaoId, String nome, RegrasDoCartao regras, UUID contaId, BigDecimal limite) {
        Cartao cartao = cartoes.buscar(cartaoId);
        Conta conta = contas.buscar(contaId);
        cartao.editar(nome, regras, conta, limite);

        cartaoRepository.salvar(cartao);
        return CartaoDto.de(cartao, conta);
    }
}
