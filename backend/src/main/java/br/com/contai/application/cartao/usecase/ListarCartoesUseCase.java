package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.CartaoDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import br.com.contai.domain.fatura.repository.FaturaRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Quatro consultas por chamada, qualquer que seja o tamanho da lista: cartões, contas, compras e faturas gravadas. */
@Service
@Transactional(readOnly = true)
public class ListarCartoesUseCase {

    private final CartaoRepository cartaoRepository;
    private final ContaRepository contaRepository;
    private final CompraRepository compraRepository;
    private final FaturaRepository faturaRepository;
    private final CurrentUser currentUser;
    private final Calendario calendario;

    public ListarCartoesUseCase(
            CartaoRepository cartaoRepository,
            ContaRepository contaRepository,
            CompraRepository compraRepository,
            FaturaRepository faturaRepository,
            CurrentUser currentUser,
            Calendario calendario) {
        this.cartaoRepository = cartaoRepository;
        this.contaRepository = contaRepository;
        this.compraRepository = compraRepository;
        this.faturaRepository = faturaRepository;
        this.currentUser = currentUser;
        this.calendario = calendario;
    }

    /** Os ativos, ou só os arquivados; em ordem de nome. */
    public List<CartaoDto> executar(boolean arquivados) {
        UUID userId = currentUser.id();
        LocalDate hoje = calendario.hoje();
        List<Cartao> cartoes =
                arquivados ? cartaoRepository.listarArquivados(userId) : cartaoRepository.listarAtivos(userId);
        List<UUID> ids = cartoes.stream().map(Cartao::getId).toList();
        Set<UUID> idsDeContas = cartoes.stream().map(Cartao::getContaId).collect(Collectors.toSet());
        Map<UUID, Conta> contas = contaRepository.buscarPorIds(idsDeContas, userId).stream()
                .collect(Collectors.toMap(Conta::getId, Function.identity()));
        List<Compra> todas = compraRepository.listarPorCartoes(ids, userId);
        Map<UUID, List<Compra>> compras = todas.stream().collect(Collectors.groupingBy(Compra::getCartaoId));
        List<FaturaGravada> linhas = faturaRepository.listarPorCartoes(ids, userId);
        Map<UUID, List<FaturaGravada>> gravadas =
                linhas.stream().collect(Collectors.groupingBy(FaturaGravada::cartaoId));

        List<CartaoDto> dtos = new ArrayList<>();
        for (Cartao cartao : cartoes) {
            Conta conta = contas.get(cartao.getContaId());
            List<Compra> doCartao = compras.getOrDefault(cartao.getId(), List.of());
            List<FaturaGravada> dele = gravadas.getOrDefault(cartao.getId(), List.of());
            dtos.add(CartaoDto.de(cartao, conta, FaturasDoCartao.de(cartao, dele), doCartao, hoje));
        }
        return dtos;
    }
}
