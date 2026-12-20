package br.com.contai.application.cartao.usecase;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import br.com.contai.domain.fatura.repository.FaturaRepository;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Parte comum dos casos de uso de compra. Compra de outro usuário é 404 (ADR 0010). */
@Component
public class ComprasDoUsuario {

    private final CompraRepository compraRepository;
    private final FaturaRepository faturaRepository;
    private final CurrentUser currentUser;

    public ComprasDoUsuario(
            CompraRepository compraRepository, FaturaRepository faturaRepository, CurrentUser currentUser) {
        this.compraRepository = compraRepository;
        this.faturaRepository = faturaRepository;
        this.currentUser = currentUser;
    }

    /** Para travar o cartão antes de ler a compra com {@link #buscar}: ver o CompraRepository. */
    public UUID cartaoDe(UUID compraId) {
        return compraRepository
                .buscarCartaoId(compraId, currentUser.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Compra não encontrada."));
    }

    public Compra buscar(UUID compraId) {
        return compraRepository
                .buscarPorId(compraId, currentUser.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Compra não encontrada."));
    }

    /** Numa escrita, só depois de travar o cartão: antes, uma fatura ainda poderia ser paga. */
    public FaturasDoCartao faturas(Cartao cartao) {
        return FaturasDoCartao.de(cartao, faturaRepository.listarPorCartao(cartao.getId(), cartao.getUserId()));
    }

    /** Como o {@link #faturas}, para quem vai usar a de um mês: antes da primeira do cartão, ela não existe (404). */
    public FaturasDoCartao faturasCom(Cartao cartao, YearMonth mes) {
        if (mes.isBefore(cartao.getPrimeiraFatura())) {
            throw new RecursoNaoEncontradoException("Fatura não encontrada.");
        }
        return faturas(cartao);
    }
}
