package br.com.contai.application.fatura.usecase;

import br.com.contai.application.cartao.usecase.CartoesDoUsuario;
import br.com.contai.application.cartao.usecase.ComprasDoUsuario;
import br.com.contai.application.fatura.dto.FaturaDto;
import br.com.contai.domain.cartao.model.AjusteDeDatas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import br.com.contai.domain.fatura.repository.FaturaRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Muda o fechamento e o vencimento só naquele mês; as compras que o app colocou passam para a fatura certa. */
@Service
@Transactional
public class AjustarDatasDaFaturaUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final CompraRepository compraRepository;
    private final FaturaRepository faturaRepository;
    private final MontadorDeFatura montador;
    private final Clock clock;

    public AjustarDatasDaFaturaUseCase(
            CartoesDoUsuario cartoes,
            ComprasDoUsuario compras,
            CompraRepository compraRepository,
            FaturaRepository faturaRepository,
            MontadorDeFatura montador,
            Clock clock) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.compraRepository = compraRepository;
        this.faturaRepository = faturaRepository;
        this.montador = montador;
        this.clock = clock;
    }

    /** Data nula volta para a da regra. */
    public FaturaDto executar(UUID cartaoId, YearMonth mes, LocalDate fechamento, LocalDate vencimento) {
        Cartao cartao = cartoes.buscarAtivoTravando(cartaoId);
        AjusteDeDatas ajuste = new AjusteDeDatas(fechamento, vencimento);
        FaturasDoCartao atuais = compras.faturasCom(cartao, mes);
        List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
        FaturasDoCartao faturas = atuais.comAjuste(mes, ajuste, doCartao);

        FaturaGravada gravada = faturaRepository
                .buscar(cartao.getId(), mes, cartao.getUserId())
                .orElseGet(() -> FaturaGravada.nova(cartao, mes, clock));
        faturaRepository.salvar(gravada.comAjuste(ajuste));
        faturas.recalcular(doCartao).forEach(compraRepository::salvar);
        return montador.montar(cartao, faturas, mes);
    }
}
