package br.com.contai.application.cartao.usecase;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** O cartão arquivado some da lista e não recebe compras, mas o histórico continua. */
@Service
@Transactional
public class ArquivarCartaoUseCase {

    private final CartoesDoUsuario cartoes;
    private final CartaoRepository cartaoRepository;

    public ArquivarCartaoUseCase(CartoesDoUsuario cartoes, CartaoRepository cartaoRepository) {
        this.cartoes = cartoes;
        this.cartaoRepository = cartaoRepository;
    }

    public void executar(UUID cartaoId) {
        Cartao cartao = cartoes.buscarTravando(cartaoId);
        cartao.arquivar();
        cartaoRepository.salvar(cartao);
    }
}
