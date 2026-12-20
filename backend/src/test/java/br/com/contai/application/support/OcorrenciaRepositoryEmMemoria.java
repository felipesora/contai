package br.com.contai.application.support;

import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Guarda e devolve cópias, como um banco: alterar uma ocorrência sem chamar salvar não muda o que está guardado. */
public class OcorrenciaRepositoryEmMemoria implements OcorrenciaRepository {

    private final Map<UUID, Ocorrencia> porId = new LinkedHashMap<>();

    @Override
    public Optional<Ocorrencia> buscar(UUID recorrenciaId, YearMonth mesReferencia, UUID userId) {
        return porId.values().stream()
                .filter(o -> o.getUserId().equals(userId)
                        && o.getRecorrenciaId().equals(recorrenciaId)
                        && o.getMesReferencia().equals(mesReferencia))
                .findFirst()
                .map(OcorrenciaRepositoryEmMemoria::copiar);
    }

    @Override
    public List<Ocorrencia> listarPorUsuario(UUID userId) {
        return porId.values().stream()
                .filter(o -> o.getUserId().equals(userId))
                .map(OcorrenciaRepositoryEmMemoria::copiar)
                .toList();
    }

    @Override
    public Optional<YearMonth> ultimoMesConfirmado(UUID recorrenciaId, UUID userId) {
        return porId.values().stream()
                .filter(o ->
                        o.getUserId().equals(userId) && o.getRecorrenciaId().equals(recorrenciaId) && o.isConfirmada())
                .map(Ocorrencia::getMesReferencia)
                .max(Comparator.naturalOrder());
    }

    @Override
    public void salvar(Ocorrencia ocorrencia) {
        porId.put(ocorrencia.getId(), copiar(ocorrencia));
    }

    /** Todas as linhas, sem filtro de usuário: só para as verificações dos testes. */
    public List<Ocorrencia> todas() {
        return porId.values().stream()
                .map(OcorrenciaRepositoryEmMemoria::copiar)
                .toList();
    }

    private static Ocorrencia copiar(Ocorrencia o) {
        return Ocorrencia.reconstituir(
                o.getId(),
                o.getUserId(),
                o.getRecorrenciaId(),
                o.getMesReferencia(),
                o.getLancamentoId(),
                o.getCompraId(),
                o.isPulada(),
                o.getDataAjustada(),
                o.getCriadoEm());
    }
}
