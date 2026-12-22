package br.com.contai.application.recorrencia.usecase;

import br.com.contai.application.cartao.dto.CompraDto;
import br.com.contai.application.cartao.usecase.CartoesDoUsuario;
import br.com.contai.application.cartao.usecase.ComprasDoUsuario;
import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transforma o previsto de um mês numa compra do cartão, à vista e na fatura da data. O saldo só muda quando a fatura é
 * paga (ADR 0027). Valor, data e cartão podem ser corrigidos sem mudar o cadastro; a descrição é o nome da recorrência
 * e a categoria é a dela. Na conta, quem confirma é o {@link ConfirmarPrevistoUseCase}.
 */
@Service
@Transactional
public class ConfirmarPrevistoNoCartaoUseCase {

    private final OcorrenciasDoUsuario ocorrencias;
    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final CategoriasDoUsuario categorias;
    private final CompraRepository compraRepository;
    private final OcorrenciaRepository ocorrenciaRepository;
    private final Calendario calendario;
    private final Clock clock;

    public ConfirmarPrevistoNoCartaoUseCase(
            OcorrenciasDoUsuario ocorrencias,
            CartoesDoUsuario cartoes,
            ComprasDoUsuario compras,
            CategoriasDoUsuario categorias,
            CompraRepository compraRepository,
            OcorrenciaRepository ocorrenciaRepository,
            Calendario calendario,
            Clock clock) {
        this.ocorrencias = ocorrencias;
        this.cartoes = cartoes;
        this.compras = compras;
        this.categorias = categorias;
        this.compraRepository = compraRepository;
        this.ocorrenciaRepository = ocorrenciaRepository;
        this.calendario = calendario;
        this.clock = clock;
    }

    public CompraDto executar(
            UUID recorrenciaId, YearMonth mesReferencia, BigDecimal valor, LocalDate data, UUID cartaoId) {
        // Sempre a recorrência e depois o cartão: na ordem contrária, duas operações poderiam esperar uma pela outra
        Recorrencia recorrencia = ocorrencias.travarComOMes(recorrenciaId, mesReferencia);
        Cartao cartao = cartoes.buscarAtivoTravando(cartaoId);
        if (recorrencia.getTipo() != TipoMovimento.DESPESA) {
            throw new RegraDeNegocioException("No cartão, a recorrência é sempre uma despesa.");
        }
        Ocorrencia ocorrencia = ocorrencias.buscarOuCriar(recorrencia, mesReferencia);
        Categoria categoria = categorias.buscarOpcional(recorrencia.getCategoriaId());
        LocalDate hoje = calendario.hoje();
        Compra.exigirDataAteHoje(data, hoje);

        FaturasDoCartao faturas = compras.faturas(cartao);
        YearMonth fatura = faturas.ciclo().faturaDe(data);
        String nome = recorrencia.getNome();
        Compra compra = Compra.criarPelaRecorrencia(cartao, valor, data, nome, categoria, fatura, hoje, clock);
        List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
        faturas.exigirQueAceita(compra, doCartao);
        ocorrencia.confirmarComCompra(compra.getId());

        // A compra antes: a ocorrência aponta para ela pela chave estrangeira
        compraRepository.salvar(compra);
        ocorrenciaRepository.salvar(ocorrencia);
        return CompraDto.de(compra, categoria);
    }
}
