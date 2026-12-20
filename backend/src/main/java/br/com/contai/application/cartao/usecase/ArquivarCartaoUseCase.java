package br.com.contai.application.cartao.usecase;

import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.fatura.model.Fatura;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** O cartão arquivado some da lista e não recebe compras, mas o histórico continua. */
@Service
@Transactional
public class ArquivarCartaoUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final CartaoRepository cartaoRepository;
    private final CompraRepository compraRepository;
    private final Calendario calendario;

    public ArquivarCartaoUseCase(
            CartoesDoUsuario cartoes,
            ComprasDoUsuario compras,
            CartaoRepository cartaoRepository,
            CompraRepository compraRepository,
            Calendario calendario) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.cartaoRepository = cartaoRepository;
        this.compraRepository = compraRepository;
        this.calendario = calendario;
    }

    public void executar(UUID cartaoId) {
        Cartao cartao = cartoes.buscarTravando(cartaoId);
        cartao.arquivar();
        exigirNadaPorPagar(cartao);
        cartaoRepository.salvar(cartao);
    }

    /** Só o que a pessoa deve: uma fatura com crédito nunca é paga, e impediria arquivar para sempre. */
    private void exigirNadaPorPagar(Cartao cartao) {
        List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
        for (Fatura fatura : compras.faturas(cartao).calcular(doCartao, calendario.hoje())) {
            if (fatura.isPendente() && fatura.total().signum() < 0) {
                throw new RegraDeNegocioException(
                        "O cartão tem faturas por pagar, contando as parcelas futuras. Pague-as antes de arquivar.");
            }
        }
    }
}
