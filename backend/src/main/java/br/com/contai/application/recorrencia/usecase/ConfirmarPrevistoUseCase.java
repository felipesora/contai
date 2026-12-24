package br.com.contai.application.recorrencia.usecase;

import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.lancamento.dto.CategoriaDoLancamentoDto;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transforma o previsto de um mês numa receita ou despesa de verdade. Valor, data e conta podem ser corrigidos sem
 * mudar o cadastro; a descrição é o nome da recorrência e a categoria é a dela. Lançamento e ocorrência são
 * gravados na mesma transação: um sem o outro deixaria o previsto pendente com o dinheiro já lançado.
 */
@Service
@Transactional
public class ConfirmarPrevistoUseCase {

    private final OcorrenciasDoUsuario ocorrencias;
    private final ContasDoUsuario contas;
    private final CategoriasDoUsuario categorias;
    private final LancamentoRepository lancamentoRepository;
    private final OcorrenciaRepository ocorrenciaRepository;
    private final RecalculadorSaldoInicial recalculador;
    private final Calendario calendario;
    private final Clock clock;

    public ConfirmarPrevistoUseCase(
            OcorrenciasDoUsuario ocorrencias,
            ContasDoUsuario contas,
            CategoriasDoUsuario categorias,
            LancamentoRepository lancamentoRepository,
            OcorrenciaRepository ocorrenciaRepository,
            RecalculadorSaldoInicial recalculador,
            Calendario calendario,
            Clock clock) {
        this.ocorrencias = ocorrencias;
        this.contas = contas;
        this.categorias = categorias;
        this.lancamentoRepository = lancamentoRepository;
        this.ocorrenciaRepository = ocorrenciaRepository;
        this.recalculador = recalculador;
        this.calendario = calendario;
        this.clock = clock;
    }

    public LancamentoDto executar(
            UUID recorrenciaId,
            YearMonth mesReferencia,
            BigDecimal valor,
            LocalDate data,
            UUID contaId,
            boolean incluidoNoSaldoInicial) {
        // A trava vem antes de ler a ocorrência: a segunda confirmação do mesmo mês espera a primeira terminar e
        // já a encontra confirmada (422), em vez de esbarrar na UNIQUE do banco (500)
        Recorrencia recorrencia = ocorrencias.travarComOMes(recorrenciaId, mesReferencia);
        Conta conta = contas.buscarAtivaComum(contaId);
        Ocorrencia ocorrencia = ocorrencias.buscarOuCriar(recorrencia, mesReferencia);
        Categoria categoria = categorias.buscarOpcional(recorrencia.getCategoriaId());

        Lancamento lancamento = Lancamento.criarPelaRecorrencia(
                conta.getUserId(),
                conta.getId(),
                TipoLancamento.valueOf(recorrencia.getTipo().name()),
                valor,
                data,
                recorrencia.getNome(),
                categoria,
                incluidoNoSaldoInicial,
                calendario.hoje(),
                clock);
        ocorrencia.confirmar(lancamento.getId());

        // O lançamento antes: a ocorrência aponta para ele pela chave estrangeira
        lancamentoRepository.salvar(lancamento);
        ocorrenciaRepository.salvar(ocorrencia);
        recalculador.recalcular(conta);
        return LancamentoDto.de(lancamento, CategoriaDoLancamentoDto.de(categoria));
    }
}
