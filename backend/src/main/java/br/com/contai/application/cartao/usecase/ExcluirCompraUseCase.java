package br.com.contai.application.cartao.usecase;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Exclui a compra com todas as parcelas, se nenhuma está em fatura que não muda mais. */
@Service
@Transactional
public class ExcluirCompraUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final CompraRepository compraRepository;

    public ExcluirCompraUseCase(CartoesDoUsuario cartoes, ComprasDoUsuario compras, CompraRepository compraRepository) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.compraRepository = compraRepository;
    }

    public void executar(UUID compraId) {
        Cartao cartao = cartoes.buscarAtivoTravando(compras.cartaoDe(compraId));
        Compra compra = compras.buscar(compraId);
        List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
        compras.faturas(cartao).exigirQuePodeExcluir(compra, doCartao);
        compraRepository.excluir(compra);
    }
}
