package br.com.contai.application.conta.usecase;

import br.com.contai.application.conta.dto.ContaDto;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Contas comuns, ativas ou arquivadas: os investimentos têm a lista deles (ADR 0030). Vêm com o saldo de cada uma calculado numa consulta só para todas. */
@Service
@Transactional(readOnly = true)
public class ListarContasUseCase {

    private final ContaRepository contaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final CurrentUser currentUser;

    public ListarContasUseCase(
            ContaRepository contaRepository, LancamentoRepository lancamentoRepository, CurrentUser currentUser) {
        this.contaRepository = contaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.currentUser = currentUser;
    }

    public List<ContaDto> executar(boolean arquivadas) {
        UUID userId = currentUser.id();
        List<Conta> todas =
                arquivadas ? contaRepository.listarArquivadas(userId) : contaRepository.listarAtivas(userId);
        List<Conta> contas = todas.stream()
                .filter(conta -> conta.getTipo() != TipoConta.INVESTIMENTO)
                .toList();
        Map<UUID, BigDecimal> saldos = lancamentoRepository.calcularSaldos(
                contas.stream().map(Conta::getId).toList(), userId);
        return contas.stream()
                .map(conta -> ContaDto.de(conta, saldos.getOrDefault(conta.getId(), BigDecimal.ZERO)))
                .toList();
    }
}
