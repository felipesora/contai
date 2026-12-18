package br.com.contai.application.recorrencia.usecase;

import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.recorrencia.dto.RecorrenciaDto;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Grava o último mês. Os previstos depois dele somem do cálculo, e o histórico (confirmados e linhas de ocorrência)
 * fica como está.
 */
@Service
@Transactional
public class EncerrarRecorrenciaUseCase {

    private final RecorrenciasDoUsuario recorrencias;
    private final ContasDoUsuario contas;
    private final CategoriasDoUsuario categorias;
    private final RecorrenciaRepository recorrenciaRepository;
    private final OcorrenciaRepository ocorrenciaRepository;

    public EncerrarRecorrenciaUseCase(
            RecorrenciasDoUsuario recorrencias,
            ContasDoUsuario contas,
            CategoriasDoUsuario categorias,
            RecorrenciaRepository recorrenciaRepository,
            OcorrenciaRepository ocorrenciaRepository) {
        this.recorrencias = recorrencias;
        this.contas = contas;
        this.categorias = categorias;
        this.recorrenciaRepository = recorrenciaRepository;
        this.ocorrenciaRepository = ocorrenciaRepository;
    }

    public RecorrenciaDto executar(UUID recorrenciaId, YearMonth ultimoMes) {
        // Travada: uma confirmação ao mesmo tempo não grava um mês depois do novo fim
        Recorrencia recorrencia = recorrencias.buscarTravando(recorrenciaId);
        YearMonth ultimoConfirmado = ocorrenciaRepository
                .ultimoMesConfirmado(recorrencia.getId(), recorrencia.getUserId())
                .orElse(null);
        YearMonth mesAtual = recorrencias.mesAtual();
        recorrencia.encerrar(ultimoMes, ultimoConfirmado, mesAtual);

        recorrenciaRepository.salvar(recorrencia);
        return RecorrenciaDto.de(
                recorrencia,
                contas.buscar(recorrencia.getContaId()),
                categorias.buscarOpcional(recorrencia.getCategoriaId()),
                mesAtual);
    }
}
