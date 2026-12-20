package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.CartaoDto;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.AjusteDeDatas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.fatura.repository.FaturaRepository;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quando as datas mudam, as compras que o app colocou passam para a fatura certa (ADR 0027). Os ajustes de datas que
 * não servem mais com as datas novas são descartados, e aqueles meses voltam para a regra.
 */
@Service
@Transactional
public class EditarCartaoUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final ContasDoUsuario contas;
    private final CartaoRepository cartaoRepository;
    private final CompraRepository compraRepository;
    private final FaturaRepository faturaRepository;
    private final Calendario calendario;

    public EditarCartaoUseCase(
            CartoesDoUsuario cartoes,
            ComprasDoUsuario compras,
            ContasDoUsuario contas,
            CartaoRepository cartaoRepository,
            CompraRepository compraRepository,
            FaturaRepository faturaRepository,
            Calendario calendario) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.contas = contas;
        this.cartaoRepository = cartaoRepository;
        this.compraRepository = compraRepository;
        this.faturaRepository = faturaRepository;
        this.calendario = calendario;
    }

    public CartaoDto executar(UUID cartaoId, String nome, RegrasDoCartao regras, UUID contaId, BigDecimal limite) {
        Cartao cartao = cartoes.buscarTravando(cartaoId);
        Conta conta = contas.buscar(contaId);
        boolean mudouAsDatas = !cartao.getRegras().equals(regras);
        cartao.editar(nome, regras, conta, limite);

        cartaoRepository.salvar(cartao);
        List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
        if (mudouAsDatas) {
            descartarAjustesQueNaoCabem(cartao);
            compras.faturas(cartao).recalcular(doCartao).forEach(compraRepository::salvar);
        }
        return CartaoDto.de(cartao, conta, compras.faturas(cartao), doCartao, calendario.hoje());
    }

    private void descartarAjustesQueNaoCabem(Cartao cartao) {
        Set<YearMonth> naoCabem = compras.faturas(cartao).ajustesQueNaoCabem();
        for (FaturaGravada gravada : faturaRepository.listarPorCartao(cartao.getId(), cartao.getUserId())) {
            if (naoCabem.contains(gravada.mesReferencia())) {
                faturaRepository.salvar(gravada.comAjuste(AjusteDeDatas.NENHUM));
            }
        }
    }
}
