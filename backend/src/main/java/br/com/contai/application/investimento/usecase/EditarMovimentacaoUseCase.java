package br.com.contai.application.investimento.usecase;

import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto;
import br.com.contai.application.investimento.usecase.MovimentacoesDoProduto.Envolvido;
import br.com.contai.application.investimento.usecase.MovimentacoesDoProduto.Movimentacao;
import br.com.contai.application.lancamento.usecase.EditarTransferenciaUseCase;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.investimento.model.DataNoProduto;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Corrige uma aplicação ou um resgate. As contas não mudam, nem o valor informado de um resgate total. */
@Service
@Transactional
public class EditarMovimentacaoUseCase {

    private final MovimentacoesDoProduto movimentacoes;
    private final EditarTransferenciaUseCase editarTransferencia;
    private final ConferenciaDoValor conferencia;
    private final DetalharInvestimentoUseCase detalhar;
    private final Calendario calendario;

    public EditarMovimentacaoUseCase(
            MovimentacoesDoProduto movimentacoes,
            EditarTransferenciaUseCase editarTransferencia,
            ConferenciaDoValor conferencia,
            DetalharInvestimentoUseCase detalhar,
            Calendario calendario) {
        this.movimentacoes = movimentacoes;
        this.editarTransferencia = editarTransferencia;
        this.conferencia = conferencia;
        this.detalhar = detalhar;
        this.calendario = calendario;
    }

    /** @param incluidoNoSaldoDaConta nulo mantém o que está gravado */
    public DetalheDoInvestimentoDto executar(
            UUID produtoId,
            UUID transferenciaId,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            Boolean incluidoNoSaldoDaConta) {
        Movimentacao movimentacao = movimentacoes.travar(produtoId, transferenciaId);
        LocalDate dataAtual = movimentacao.linha(transferenciaId).getData();
        for (Envolvido envolvido : movimentacao.envolvidos()) {
            DataNoProduto.validarEdicao(envolvido.produto(), dataAtual, data, calendario.hoje());
        }
        // Do lado do produto vai nulo, e não false: numa movimentação antiga, trocar a resposta mudaria o aplicado
        Boolean daConta = movimentacao.outro() == null ? incluidoNoSaldoDaConta : null;
        boolean aplicacao = movimentacao.aplicacao(transferenciaId);
        editarTransferencia.executar(
                transferenciaId, valor, data, descricao, aplicacao ? daConta : null, aplicacao ? null : daConta);
        for (Envolvido envolvido : movimentacao.envolvidos()) {
            conferencia.conferirEdicao(envolvido.produto(), envolvido.antes(), transferenciaId);
        }
        return detalhar.executar(produtoId);
    }
}
