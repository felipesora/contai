package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.CartaoDto;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.conta.model.Conta;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CriarCartaoUseCase {

    private final ContasDoUsuario contas;
    private final CartaoRepository cartaoRepository;
    private final Calendario calendario;
    private final Clock clock;

    public CriarCartaoUseCase(
            ContasDoUsuario contas, CartaoRepository cartaoRepository, Calendario calendario, Clock clock) {
        this.contas = contas;
        this.cartaoRepository = cartaoRepository;
        this.calendario = calendario;
        this.clock = clock;
    }

    /** {@code limite} é opcional. */
    public CartaoDto executar(String nome, RegrasDoCartao regras, UUID contaId, BigDecimal limite) {
        // Busca antes de validar: conta de outro usuário é 404, e não um erro de regra
        Conta conta = contas.buscar(contaId);
        Cartao cartao = Cartao.criar(conta.getUserId(), nome, regras, conta, limite, calendario.hoje(), clock);

        cartaoRepository.salvar(cartao);
        return CartaoDto.de(cartao, conta);
    }
}
