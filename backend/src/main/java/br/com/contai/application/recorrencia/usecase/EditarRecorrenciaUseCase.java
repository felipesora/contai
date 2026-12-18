package br.com.contai.application.recorrencia.usecase;

import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.recorrencia.dto.RecorrenciaDto;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import br.com.contai.domain.shared.model.RegraDeData;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Muda só nome, valor, conta, categoria e regra. Como o previsto é calculado (ADR 0026), a mudança vale para todos
 * os previstos ainda não confirmados, inclusive os atrasados.
 */
@Service
@Transactional
public class EditarRecorrenciaUseCase {

    private final RecorrenciasDoUsuario recorrencias;
    private final ContasDoUsuario contas;
    private final CategoriasDoUsuario categorias;
    private final RecorrenciaRepository recorrenciaRepository;

    public EditarRecorrenciaUseCase(
            RecorrenciasDoUsuario recorrencias,
            ContasDoUsuario contas,
            CategoriasDoUsuario categorias,
            RecorrenciaRepository recorrenciaRepository) {
        this.recorrencias = recorrencias;
        this.contas = contas;
        this.categorias = categorias;
        this.recorrenciaRepository = recorrenciaRepository;
    }

    /** {@code categoriaId} nulo tira a categoria. */
    public RecorrenciaDto executar(
            UUID recorrenciaId, String nome, BigDecimal valor, UUID contaId, UUID categoriaId, RegraDeData regra) {
        Recorrencia recorrencia = recorrencias.buscar(recorrenciaId);
        Conta conta = contas.buscar(contaId);
        Categoria categoria = categorias.buscarOpcional(categoriaId);
        YearMonth mesAtual = recorrencias.mesAtual();
        recorrencia.editar(nome, valor, conta, categoria, regra, mesAtual);

        recorrenciaRepository.salvar(recorrencia);
        return RecorrenciaDto.de(recorrencia, conta, categoria, mesAtual);
    }
}
