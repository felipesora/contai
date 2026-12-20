package br.com.contai.application.fatura.usecase;

import br.com.contai.application.cartao.dto.FaturaResumidaDto;
import br.com.contai.application.cartao.usecase.CartoesDoUsuario;
import br.com.contai.application.cartao.usecase.ComprasDoUsuario;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Da primeira fatura do cartão até a última com parcelas, e pelo menos até a aberta; sem os itens. */
@Service
@Transactional(readOnly = true)
public class ListarFaturasUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final CompraRepository compraRepository;
    private final Calendario calendario;

    public ListarFaturasUseCase(
            CartoesDoUsuario cartoes,
            ComprasDoUsuario compras,
            CompraRepository compraRepository,
            Calendario calendario) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.compraRepository = compraRepository;
        this.calendario = calendario;
    }

    public List<FaturaResumidaDto> executar(UUID cartaoId) {
        Cartao cartao = cartoes.buscar(cartaoId);
        List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
        return compras.faturas(cartao).calcular(doCartao, calendario.hoje()).stream()
                .map(FaturaResumidaDto::de)
                .toList();
    }
}
