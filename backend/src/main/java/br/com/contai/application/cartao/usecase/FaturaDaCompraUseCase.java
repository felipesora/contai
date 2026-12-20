package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.FaturaDaCompraDto;
import br.com.contai.application.cartao.dto.ResumoDaFaturaDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.DatasDaFatura;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.fatura.model.Fatura;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Ajuda do formulário de compra: em que fatura ela cai pela data, e quais a pessoa pode escolher. */
@Service
@Transactional(readOnly = true)
public class FaturaDaCompraUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final CompraRepository compraRepository;
    private final Calendario calendario;

    public FaturaDaCompraUseCase(
            CartoesDoUsuario cartoes,
            ComprasDoUsuario compras,
            CompraRepository compraRepository,
            Calendario calendario) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.compraRepository = compraRepository;
        this.calendario = calendario;
    }

    public FaturaDaCompraDto executar(UUID cartaoId, LocalDate data) {
        Cartao cartao = cartoes.buscar(cartaoId);
        LocalDate hoje = calendario.hoje();
        Compra.exigirDataAteHoje(data, hoje);
        FaturasDoCartao faturas = compras.faturas(cartao);
        List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
        List<ResumoDaFaturaDto> opcoes = faturas.opcoes(data).stream()
                .map(mes -> resumo(faturas, mes, doCartao, hoje))
                .toList();
        YearMonth sugerida = faturas.ciclo().faturaDe(data);
        return new FaturaDaCompraDto(resumo(faturas, sugerida, doCartao, hoje), opcoes);
    }

    private static ResumoDaFaturaDto resumo(
            FaturasDoCartao faturas, YearMonth mes, List<Compra> compras, LocalDate hoje) {
        boolean paga = faturas.pagas().contains(mes);
        Fatura fatura = Fatura.calcular(faturas.ciclo(), mes, compras, paga, hoje);
        DatasDaFatura datas = fatura.datas();
        return new ResumoDaFaturaDto(mes, datas.fechamento(), datas.vencimento(), fatura.situacao());
    }
}
