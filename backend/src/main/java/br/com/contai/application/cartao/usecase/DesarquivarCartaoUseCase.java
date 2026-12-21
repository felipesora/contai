package br.com.contai.application.cartao.usecase;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** O cartão volta para a lista e pode receber compras de novo. */
@Service
@Transactional
public class DesarquivarCartaoUseCase {

    private final CartoesDoUsuario cartoes;
    private final CartaoRepository cartaoRepository;

    public DesarquivarCartaoUseCase(CartoesDoUsuario cartoes, CartaoRepository cartaoRepository) {
        this.cartoes = cartoes;
        this.cartaoRepository = cartaoRepository;
    }

    public void executar(UUID cartaoId) {
        Cartao cartao = cartoes.buscarTravando(cartaoId);
        cartao.desarquivar();
        cartaoRepository.salvar(cartao);
    }
}
