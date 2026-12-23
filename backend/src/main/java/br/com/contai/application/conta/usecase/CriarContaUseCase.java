package br.com.contai.application.conta.usecase;

import br.com.contai.application.conta.dto.ContaDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cria a conta com o saldo de hoje e o lançamento SALDO_INICIAL dela (ADR 0022). */
@Service
@Transactional
public class CriarContaUseCase {

    private final ContaRepository contaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final CurrentUser currentUser;
    private final Calendario calendario;
    private final Clock clock;

    public CriarContaUseCase(
            ContaRepository contaRepository,
            LancamentoRepository lancamentoRepository,
            CurrentUser currentUser,
            Calendario calendario,
            Clock clock) {
        this.contaRepository = contaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.currentUser = currentUser;
        this.calendario = calendario;
        this.clock = clock;
    }

    public ContaDto executar(String nome, TipoConta tipo, String instituicao, BigDecimal saldoDeHoje) {
        if (tipo == TipoConta.INVESTIMENTO) {
            throw new RegraDeNegocioException("Cadastre investimentos na tela Investimentos.");
        }
        UUID userId = currentUser.id();
        LocalDate hoje = calendario.hoje();
        Conta conta = Conta.criar(userId, nome, tipo, instituicao, null, saldoDeHoje, hoje, clock);
        Lancamento saldoInicial =
                Lancamento.criarSaldoInicial(userId, conta.getId(), conta.calcularSaldoInicial(List.of()), hoje, clock);

        contaRepository.salvar(conta);
        lancamentoRepository.salvar(saldoInicial);
        return ContaDto.de(conta, saldoInicial.getValor());
    }
}
