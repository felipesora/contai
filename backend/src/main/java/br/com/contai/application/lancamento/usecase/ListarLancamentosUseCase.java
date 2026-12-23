package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.lancamento.dto.CategoriaDoLancamentoDto;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.lancamento.dto.OutraContaDto;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository.OutraConta;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Extrato de uma conta no mês. Conta arquivada também lista: o histórico continua. Cada transferência vem com a
 * outra conta, que só aparece na outra linha, e cada receita ou despesa com a categoria, se tiver.
 */
@Service
@Transactional(readOnly = true)
public class ListarLancamentosUseCase {

    private final ContasDoUsuario contas;
    private final LancamentoRepository lancamentoRepository;
    private final CategoriaRepository categoriaRepository;

    public ListarLancamentosUseCase(
            ContasDoUsuario contas,
            LancamentoRepository lancamentoRepository,
            CategoriaRepository categoriaRepository) {
        this.contas = contas;
        this.lancamentoRepository = lancamentoRepository;
        this.categoriaRepository = categoriaRepository;
    }

    public List<LancamentoDto> executar(UUID contaId, YearMonth mes) {
        Conta conta = contas.buscar(contaId);
        List<Lancamento> linhas = lancamentoRepository.listarPorContaEPeriodo(
                conta.getId(), mes.atDay(1), mes.atEndOfMonth(), conta.getUserId());
        Map<UUID, OutraContaDto> outraContaPorTransferencia = outrasContas(conta, linhas);
        Map<UUID, CategoriaDoLancamentoDto> categoriaPorId = categorias(conta, linhas);
        return linhas.stream()
                .map(l -> l.getTipo() == TipoLancamento.TRANSFERENCIA
                        ? LancamentoDto.de(l, conta.getTipo(), outraContaPorTransferencia.get(l.getTransferenciaId()))
                        : LancamentoDto.de(
                                l, l.getCategoriaId() == null ? null : categoriaPorId.get(l.getCategoriaId())))
                .toList();
    }

    /**
     * Também uma consulta só para o mês inteiro. Traz as arquivadas: sem elas, um lançamento antigo apareceria
     * como "Sem categoria".
     */
    private Map<UUID, CategoriaDoLancamentoDto> categorias(Conta conta, List<Lancamento> linhas) {
        Set<UUID> categoriaIds = linhas.stream()
                .map(Lancamento::getCategoriaId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        if (categoriaIds.isEmpty()) {
            return Map.of();
        }
        return categoriaRepository.buscarPorIds(categoriaIds, conta.getUserId()).stream()
                .collect(Collectors.toMap(Categoria::getId, CategoriaDoLancamentoDto::de));
    }

    /** Uma consulta só para o mês inteiro, e não uma por linha; a outra conta pode estar arquivada. */
    private Map<UUID, OutraContaDto> outrasContas(Conta conta, List<Lancamento> linhas) {
        Set<UUID> transferenciaIds = linhas.stream()
                .filter(l -> l.getTipo() == TipoLancamento.TRANSFERENCIA)
                .map(Lancamento::getTransferenciaId)
                .collect(Collectors.toSet());
        if (transferenciaIds.isEmpty()) {
            return Map.of();
        }
        return lancamentoRepository.buscarOutrasContas(transferenciaIds, conta.getId(), conta.getUserId()).stream()
                .collect(Collectors.toMap(
                        OutraConta::transferenciaId, o -> new OutraContaDto(o.contaId(), o.nome(), o.tipo())));
    }
}
