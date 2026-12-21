package br.com.contai.application.recorrencia.usecase;

import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.recorrencia.dto.RecorrenciaDto;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import br.com.contai.domain.shared.model.RegraDeData;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Muda só nome, valor, conta ou cartão, categoria e regra. Como o previsto é calculado (ADR 0026), a mudança vale para
 * todos os previstos ainda não confirmados, inclusive os atrasados.
 */
@Service
@Transactional
public class EditarRecorrenciaUseCase {

    private final RecorrenciasDoUsuario recorrencias;
    private final DestinosDoUsuario destinos;
    private final CategoriasDoUsuario categorias;
    private final RecorrenciaRepository recorrenciaRepository;

    public EditarRecorrenciaUseCase(
            RecorrenciasDoUsuario recorrencias,
            DestinosDoUsuario destinos,
            CategoriasDoUsuario categorias,
            RecorrenciaRepository recorrenciaRepository) {
        this.recorrencias = recorrencias;
        this.destinos = destinos;
        this.categorias = categorias;
        this.recorrenciaRepository = recorrenciaRepository;
    }

    /** {@code categoriaId} nulo tira a categoria. */
    public RecorrenciaDto executar(
            UUID recorrenciaId,
            String nome,
            BigDecimal valor,
            UUID contaId,
            UUID cartaoId,
            UUID categoriaId,
            RegraDeData regra) {
        Recorrencia recorrencia = recorrencias.buscar(recorrenciaId);
        Destino destino = destinos.buscar(contaId, cartaoId);
        Categoria categoria = categorias.buscarOpcional(categoriaId);
        YearMonth mesAtual = recorrencias.mesAtual();
        recorrencia.editar(nome, valor, destino.conta(), destino.cartao(), categoria, regra, mesAtual);

        recorrenciaRepository.salvar(recorrencia);
        return RecorrenciaDto.de(recorrencia, destino.conta(), destino.cartao(), categoria, mesAtual);
    }
}
