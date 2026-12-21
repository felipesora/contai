package br.com.contai.application.fatura.usecase;

import br.com.contai.application.cartao.usecase.CartoesDoUsuario;
import br.com.contai.application.cartao.usecase.ComprasDoUsuario;
import br.com.contai.application.fatura.dto.FaturaDto;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Também de cartão arquivado: o histórico continua. */
@Service
@Transactional(readOnly = true)
public class BuscarFaturaUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final MontadorDeFatura montador;

    public BuscarFaturaUseCase(CartoesDoUsuario cartoes, ComprasDoUsuario compras, MontadorDeFatura montador) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.montador = montador;
    }

    public FaturaDto executar(UUID cartaoId, YearMonth mes) {
        Cartao cartao = cartoes.buscar(cartaoId);
        FaturasDoCartao faturas = compras.faturasCom(cartao, mes);
        return montador.montar(cartao, faturas, mes);
    }
}
