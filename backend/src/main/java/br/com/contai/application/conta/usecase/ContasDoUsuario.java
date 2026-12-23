package br.com.contai.application.conta.usecase;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Parte comum dos casos de uso de conta e de lançamento. Conta de outro usuário é 404 (ADR 0010). */
@Component
public class ContasDoUsuario {

    private final ContaRepository contaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final CurrentUser currentUser;

    public ContasDoUsuario(
            ContaRepository contaRepository, LancamentoRepository lancamentoRepository, CurrentUser currentUser) {
        this.contaRepository = contaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.currentUser = currentUser;
    }

    public Conta buscar(UUID contaId) {
        return contaRepository
                .buscarPorId(contaId, currentUser.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada."));
    }

    /** Conta arquivada fica só para consulta: não recebe nem perde lançamentos. */
    public Conta buscarAtiva(UUID contaId) {
        Conta conta = buscar(contaId);
        if (conta.isArquivada()) {
            throw new RegraDeNegocioException("A conta está arquivada.");
        }
        return conta;
    }

    /** Para receita e despesa: numa conta de investimento, o dinheiro só entra ou sai por transferência (ADR 0030). */
    public Conta buscarAtivaComum(UUID contaId) {
        Conta conta = buscarAtiva(contaId);
        if (conta.getTipo() == TipoConta.INVESTIMENTO) {
            throw new RegraDeNegocioException(
                    "Conta de investimento não recebe receita nem despesa. Use aplicação ou resgate.");
        }
        return conta;
    }

    public BigDecimal saldo(Conta conta) {
        return lancamentoRepository
                .calcularSaldos(List.of(conta.getId()), conta.getUserId())
                .getOrDefault(conta.getId(), BigDecimal.ZERO);
    }
}
