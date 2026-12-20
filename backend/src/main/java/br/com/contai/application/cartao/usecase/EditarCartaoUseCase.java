package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.CartaoDto;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.conta.model.Conta;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Quando as datas mudam, as compras que o app colocou passam para a fatura certa (ADR 0027). */
@Service
@Transactional
public class EditarCartaoUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final ContasDoUsuario contas;
    private final CartaoRepository cartaoRepository;
    private final CompraRepository compraRepository;

    public EditarCartaoUseCase(
            CartoesDoUsuario cartoes,
            ComprasDoUsuario compras,
            ContasDoUsuario contas,
            CartaoRepository cartaoRepository,
            CompraRepository compraRepository) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.contas = contas;
        this.cartaoRepository = cartaoRepository;
        this.compraRepository = compraRepository;
    }

    public CartaoDto executar(UUID cartaoId, String nome, RegrasDoCartao regras, UUID contaId, BigDecimal limite) {
        Cartao cartao = cartoes.buscarTravando(cartaoId);
        Conta conta = contas.buscar(contaId);
        boolean mudouAsDatas = !cartao.getRegras().equals(regras);
        cartao.editar(nome, regras, conta, limite);

        cartaoRepository.salvar(cartao);
        if (mudouAsDatas) {
            List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
            compras.faturas(cartao).recalcular(doCartao).forEach(compraRepository::salvar);
        }
        return CartaoDto.de(cartao, conta);
    }
}
