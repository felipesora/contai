package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.lancamento.dto.CategoriaDoLancamentoDto;
import br.com.contai.application.lancamento.dto.LancamentoDoMesDto;
import br.com.contai.application.lancamento.dto.ProdutoDaTransferenciaDto;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.NaturezaDaTransferencia;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.model.Transferencia;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Receitas, despesas e transferências do mês, de todas as contas, arquivadas também, do mais novo para o mais
 * antigo. Sem filtro: a tela filtra no navegador. Três consultas para o mês inteiro: lançamentos, contas e
 * categorias.
 */
@Service
@Transactional(readOnly = true)
public class LancamentosDoMesUseCase {

    private final LancamentoRepository lancamentoRepository;
    private final ContaRepository contaRepository;
    private final CategoriaRepository categoriaRepository;
    private final CurrentUser currentUser;

    public LancamentosDoMesUseCase(
            LancamentoRepository lancamentoRepository,
            ContaRepository contaRepository,
            CategoriaRepository categoriaRepository,
            CurrentUser currentUser) {
        this.lancamentoRepository = lancamentoRepository;
        this.contaRepository = contaRepository;
        this.categoriaRepository = categoriaRepository;
        this.currentUser = currentUser;
    }

    public List<LancamentoDoMesDto> executar(YearMonth mes) {
        UUID userId = currentUser.id();
        List<Lancamento> linhas = lancamentoRepository.listarPorPeriodo(mes.atDay(1), mes.atEndOfMonth(), userId);
        Map<UUID, Conta> contaPorId =
                contaRepository
                        .buscarPorIds(
                                linhas.stream().map(Lancamento::getContaId).collect(Collectors.toSet()), userId)
                        .stream()
                        .collect(Collectors.toMap(Conta::getId, Function.identity()));
        Map<UUID, CategoriaDoLancamentoDto> categoriaPorId = categoriaRepository
                .buscarPorIds(
                        linhas.stream()
                                .map(Lancamento::getCategoriaId)
                                .filter(Objects::nonNull)
                                .collect(Collectors.toSet()),
                        userId)
                .stream()
                .collect(Collectors.toMap(Categoria::getId, CategoriaDoLancamentoDto::de));
        // As duas linhas de uma transferência têm a mesma data, então vêm juntas na busca do mês
        Map<UUID, List<Lancamento>> linhasPorTransferencia = linhas.stream()
                .filter(l -> l.getTipo() == TipoLancamento.TRANSFERENCIA)
                .collect(Collectors.groupingBy(Lancamento::getTransferenciaId));

        // A lista já vem na ordem final; a transferência entra na posição da linha de saída, e a entrada é pulada
        List<LancamentoDoMesDto> itens = new ArrayList<>();
        for (Lancamento linha : linhas) {
            if (linha.getTipo() != TipoLancamento.TRANSFERENCIA) {
                itens.add(receitaOuDespesa(linha, contaPorId, categoriaPorId));
            } else if (linha.getValor().signum() < 0) {
                Transferencia transferencia =
                        Transferencia.deLinhas(linhasPorTransferencia.get(linha.getTransferenciaId()));
                itens.add(transferencia(transferencia, contaPorId));
            }
        }
        return itens;
    }

    private static LancamentoDoMesDto receitaOuDespesa(
            Lancamento linha, Map<UUID, Conta> contaPorId, Map<UUID, CategoriaDoLancamentoDto> categoriaPorId) {
        Conta conta = conta(contaPorId, linha);
        return new LancamentoDoMesDto(
                linha.getId(),
                null,
                linha.getTipo(),
                null,
                conta.getTipo() == TipoConta.INVESTIMENTO ? conta.getId() : null,
                null,
                linha.getValor(),
                linha.getData(),
                linha.getDescricao(),
                LancamentoDoMesDto.Conta.de(conta),
                null,
                linha.getCategoriaId() == null ? null : categoriaPorId.get(linha.getCategoriaId()));
    }

    private static LancamentoDoMesDto transferencia(Transferencia transferencia, Map<UUID, Conta> contaPorId) {
        Lancamento saida = transferencia.saida();
        Conta origem = conta(contaPorId, saida);
        Conta destino = conta(contaPorId, transferencia.entrada());
        ProdutoDaTransferenciaDto produto =
                ProdutoDaTransferenciaDto.entre(origem.getId(), origem.getTipo(), destino.getId(), destino.getTipo());
        return new LancamentoDoMesDto(
                saida.getId(),
                transferencia.transferenciaId(),
                TipoLancamento.TRANSFERENCIA,
                produto.natureza(),
                produto.produtoId(),
                incluidoNoSaldoDaConta(transferencia, produto.natureza()),
                transferencia.entrada().getValor(),
                saida.getData(),
                saida.getDescricao(),
                LancamentoDoMesDto.Conta.de(origem),
                LancamentoDoMesDto.Conta.de(destino),
                null);
    }

    /** A conta comum é a origem no investimento e o destino no resgate. */
    private static Boolean incluidoNoSaldoDaConta(Transferencia transferencia, NaturezaDaTransferencia natureza) {
        return switch (natureza) {
            case null -> null;
            case INVESTIMENTO -> transferencia.saida().isIncluidoNoSaldoInicial();
            case RESGATE -> transferencia.entrada().isIncluidoNoSaldoInicial();
        };
    }

    private static Conta conta(Map<UUID, Conta> contaPorId, Lancamento linha) {
        Conta conta = contaPorId.get(linha.getContaId());
        if (conta == null) {
            throw new IllegalStateException(
                    "A conta " + linha.getContaId() + " do lançamento " + linha.getId() + " não foi encontrada.");
        }
        return conta;
    }
}
