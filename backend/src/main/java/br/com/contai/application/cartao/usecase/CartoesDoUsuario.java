package br.com.contai.application.cartao.usecase;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Parte comum dos casos de uso de cartão. Cartão de outro usuário é 404 (ADR 0010). */
@Component
public class CartoesDoUsuario {

    private final CartaoRepository cartaoRepository;
    private final CurrentUser currentUser;

    public CartoesDoUsuario(CartaoRepository cartaoRepository, CurrentUser currentUser) {
        this.cartaoRepository = cartaoRepository;
        this.currentUser = currentUser;
    }

    public Cartao buscar(UUID cartaoId) {
        return cartaoRepository
                .buscarPorId(cartaoId, currentUser.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cartão não encontrado."));
    }

    /** Cartão arquivado fica só para consulta: não recebe compras. */
    public Cartao buscarAtivo(UUID cartaoId) {
        Cartao cartao = buscar(cartaoId);
        if (cartao.isArquivado()) {
            throw new RegraDeNegocioException("O cartão está arquivado.");
        }
        return cartao;
    }
}
