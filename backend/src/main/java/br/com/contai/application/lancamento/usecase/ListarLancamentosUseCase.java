package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.lancamento.dto.OutraContaDto;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Extrato de uma conta no mês. Conta arquivada também lista: o histórico continua. Cada transferência vem com a
 * outra conta, que só aparece na outra linha.
 */
@Service
@Transactional(readOnly = true)
public class ListarLancamentosUseCase {

    private final ContasDoUsuario contas;
    private final ContaRepository contaRepository;
    private final LancamentoRepository lancamentoRepository;

    public ListarLancamentosUseCase(
            ContasDoUsuario contas, ContaRepository contaRepository, LancamentoRepository lancamentoRepository) {
        this.contas = contas;
        this.contaRepository = contaRepository;
        this.lancamentoRepository = lancamentoRepository;
    }

    public List<LancamentoDto> executar(UUID contaId, YearMonth mes) {
        Conta conta = contas.buscar(contaId);
        List<Lancamento> linhas = lancamentoRepository.listarPorContaEPeriodo(
                conta.getId(), mes.atDay(1), mes.atEndOfMonth(), conta.getUserId());
        Map<UUID, OutraContaDto> outraContaPorTransferencia = outrasContas(conta, linhas);
        return linhas.stream()
                .map(l -> LancamentoDto.de(
                        l,
                        l.getTransferenciaId() == null ? null : outraContaPorTransferencia.get(l.getTransferenciaId())))
                .toList();
    }

    /**
     * Duas consultas para o mês inteiro, e não uma por linha: as outras linhas das transferências e, depois, as
     * contas delas, inclusive arquivadas.
     */
    private Map<UUID, OutraContaDto> outrasContas(Conta conta, List<Lancamento> linhas) {
        Set<UUID> transferenciaIds = linhas.stream()
                .filter(l -> l.getTipo() == TipoLancamento.TRANSFERENCIA)
                .map(Lancamento::getTransferenciaId)
                .collect(Collectors.toSet());
        if (transferenciaIds.isEmpty()) {
            return Map.of();
        }

        Map<UUID, UUID> outraContaIdPorTransferencia = new HashMap<>();
        for (Lancamento linha : lancamentoRepository.listarPorTransferencias(transferenciaIds, conta.getUserId())) {
            if (!linha.getContaId().equals(conta.getId())) {
                outraContaIdPorTransferencia.put(linha.getTransferenciaId(), linha.getContaId());
            }
        }
        Map<UUID, OutraContaDto> contasPorId =
                contaRepository
                        .listarPorIds(Set.copyOf(outraContaIdPorTransferencia.values()), conta.getUserId())
                        .stream()
                        .collect(Collectors.toMap(Conta::getId, OutraContaDto::de));

        Map<UUID, OutraContaDto> resultado = new HashMap<>();
        outraContaIdPorTransferencia.forEach((transferenciaId, outraContaId) -> {
            OutraContaDto outra = contasPorId.get(outraContaId);
            if (outra != null) {
                resultado.put(transferenciaId, outra);
            }
        });
        return resultado;
    }
}
