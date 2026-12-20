package br.com.contai.application.recorrencia.usecase;

import static br.com.contai.application.support.CenarioContas.MES_ATUAL;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.application.recorrencia.dto.RecorrenciaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ListarRecorrenciasUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final ListarRecorrenciasUseCase listar = new ListarRecorrenciasUseCase(
            cenario.recorrenciasDoUsuario,
            cenario.recorrencias,
            cenario.contas,
            cenario.cartoes,
            cenario.categorias,
            cenario.usuarioLogado);

    @Test
    void naoEncerradasEmOrdemDeNomeComContaECategoria() {
        UUID nubank = cenario.conta("Nubank", "100.00");
        UUID salario = cenario.categoria("Salário", TipoCategoria.RECEITA);
        guardar("Salário", nubank, salario, null);
        guardar("Aluguel", nubank, null, null);
        guardar("Internet", nubank, null, MES_ATUAL);

        List<RecorrenciaDto> lista = listar.executar(false);

        assertThat(lista).extracting(RecorrenciaDto::nome).containsExactly("Aluguel", "Internet", "Salário");
        RecorrenciaDto doSalario = lista.get(2);
        assertThat(doSalario.conta()).isEqualTo(new RecorrenciaDto.Conta(nubank, "Nubank", false));
        assertThat(doSalario.categoria()).isEqualTo(new RecorrenciaDto.Categoria(salario, "Salário"));
        assertThat(lista.get(0).categoria()).isNull();
        assertThat(lista).allMatch(r -> !r.encerrada());
    }

    @Test
    void encerradasSaoSoAsComFimAntesDoMesAtual() {
        UUID nubank = cenario.conta("Nubank", "100.00");
        guardar("Academia", nubank, null, MES_ATUAL.minusMonths(1));
        guardar("Internet", nubank, null, MES_ATUAL);

        List<RecorrenciaDto> encerradas = listar.executar(true);

        assertThat(encerradas).extracting(RecorrenciaDto::nome).containsExactly("Academia");
        assertThat(encerradas.getFirst().encerrada()).isTrue();
        assertThat(listar.executar(false)).extracting(RecorrenciaDto::nome).containsExactly("Internet");
    }

    @Test
    void contaArquivadaVemMarcada() {
        UUID nubank = cenario.conta("Nubank", "100.00");
        guardar("Aluguel", nubank, null, null);
        var conta = cenario.contas.guardada(nubank).orElseThrow();
        conta.arquivar();
        cenario.contas.salvar(conta);

        assertThat(listar.executar(false).getFirst().conta().arquivada()).isTrue();
    }

    @Test
    void naoMostraRecorrenciaDeOutroUsuario() {
        cenario.entrarComo(cenario.bia);
        guardar("Salário da Bia", cenario.conta("Inter", "10.00"), null, null);
        cenario.entrarComo(cenario.ana);

        assertThat(listar.executar(false)).isEmpty();
    }

    /** Direto no repositório: o caso de uso de criar não aceita início no passado, que uma encerrada precisa. */
    private void guardar(String nome, UUID contaId, UUID categoriaId, YearMonth fim) {
        UUID dono = cenario.usuarioLogado.id();
        cenario.recorrencias.salvar(Recorrencia.reconstituir(
                UUID.randomUUID(),
                dono,
                contaId,
                null,
                categoriaId,
                nome,
                TipoMovimento.RECEITA,
                new BigDecimal("100.00"),
                Frequencia.MENSAL,
                null,
                RegraDeData.diaFixo(5),
                YearMonth.of(2026, 1),
                fim,
                Instant.parse("2026-01-01T12:00:00Z")));
    }
}
