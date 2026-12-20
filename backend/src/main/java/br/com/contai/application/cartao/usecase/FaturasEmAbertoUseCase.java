package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.FaturaEmAbertoDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.DatasDaFatura;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Ajuda do formulário de criação: as faturas em aberto de um cartão ainda não criado, para a pessoa dizer quanto já tem
 * em cada uma. Não grava nada e não usa dados do usuário.
 */
@Service
public class FaturasEmAbertoUseCase {

    private final Calendario calendario;

    public FaturasEmAbertoUseCase(Calendario calendario) {
        this.calendario = calendario;
    }

    public List<FaturaEmAbertoDto> executar(RegrasDoCartao regras) {
        LocalDate hoje = calendario.hoje();
        CicloDoCartao ciclo = CicloDoCartao.semAjustes(regras);
        YearMonth aberta = ciclo.faturaDe(hoje);
        return ciclo.faturasAVencer(hoje).stream()
                .map(mes -> dto(mes, ciclo.datasDe(mes), mes.equals(aberta)))
                .toList();
    }

    /** Só pelas datas, e não por Fatura: sem compras, ela diria que a fechada não tem cobrança. */
    private static FaturaEmAbertoDto dto(YearMonth mes, DatasDaFatura datas, boolean aberta) {
        SituacaoFatura situacao = aberta ? SituacaoFatura.ABERTA : SituacaoFatura.FECHADA;
        return new FaturaEmAbertoDto(mes, datas.fechamento(), datas.vencimento(), situacao);
    }
}
