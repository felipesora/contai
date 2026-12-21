package br.com.contai.application.cartao.usecase;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Só exclui cartão sem compras e que nenhuma recorrência usa; nos outros casos, ele é arquivado. */
@Service
@Transactional
public class ExcluirCartaoUseCase {

    private final CartoesDoUsuario cartoes;
    private final CartaoRepository cartaoRepository;
    private final CompraRepository compraRepository;
    private final RecorrenciaRepository recorrenciaRepository;

    public ExcluirCartaoUseCase(
            CartoesDoUsuario cartoes,
            CartaoRepository cartaoRepository,
            CompraRepository compraRepository,
            RecorrenciaRepository recorrenciaRepository) {
        this.cartoes = cartoes;
        this.cartaoRepository = cartaoRepository;
        this.compraRepository = compraRepository;
        this.recorrenciaRepository = recorrenciaRepository;
    }

    public void executar(UUID cartaoId) {
        Cartao cartao = cartoes.buscarTravando(cartaoId);
        // Sem estas verificações, as chaves estrangeiras recusariam a exclusão com um erro 500
        if (recorrenciaRepository.existePorCartao(cartao.getId(), cartao.getUserId())) {
            throw new RegraDeNegocioException(
                    "O cartão é usado por uma recorrência e não pode ser excluído: arquive o cartão.");
        }
        if (compraRepository.existePorCartao(cartao.getId(), cartao.getUserId())) {
            throw new RegraDeNegocioException("O cartão tem compras e não pode ser excluído: arquive o cartão.");
        }
        cartaoRepository.excluir(cartao);
    }
}
