package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.CartaoDto;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Duas consultas por chamada, qualquer que seja o tamanho da lista: cartões e contas. */
@Service
@Transactional(readOnly = true)
public class ListarCartoesUseCase {

    private final CartaoRepository cartaoRepository;
    private final ContaRepository contaRepository;
    private final CurrentUser currentUser;

    public ListarCartoesUseCase(
            CartaoRepository cartaoRepository, ContaRepository contaRepository, CurrentUser currentUser) {
        this.cartaoRepository = cartaoRepository;
        this.contaRepository = contaRepository;
        this.currentUser = currentUser;
    }

    /** Os ativos, ou só os arquivados; em ordem de nome. */
    public List<CartaoDto> executar(boolean arquivados) {
        UUID userId = currentUser.id();
        List<Cartao> cartoes =
                arquivados ? cartaoRepository.listarArquivados(userId) : cartaoRepository.listarAtivos(userId);
        Set<UUID> idsDeContas = cartoes.stream().map(Cartao::getContaId).collect(Collectors.toSet());
        Map<UUID, Conta> contas = contaRepository.buscarPorIds(idsDeContas, userId).stream()
                .collect(Collectors.toMap(Conta::getId, Function.identity()));
        return cartoes.stream()
                .map(cartao -> CartaoDto.de(cartao, contas.get(cartao.getContaId())))
                .toList();
    }
}
