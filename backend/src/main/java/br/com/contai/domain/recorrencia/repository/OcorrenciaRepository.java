package br.com.contai.domain.recorrencia.repository;

import br.com.contai.domain.recorrencia.model.Ocorrencia;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Toda busca recebe o userId: ocorrência de outro usuário volta vazia (ADR 0010). */
public interface OcorrenciaRepository {

    Optional<Ocorrencia> buscar(UUID recorrenciaId, YearMonth mesReferencia, UUID userId);

    /** Todas as linhas do usuário, de qualquer recorrência e mês: os atrasados podem ser de qualquer mês. */
    List<Ocorrencia> listarPorUsuario(UUID userId);

    /** O mês de referência confirmado mais recente da recorrência, se houver. */
    Optional<YearMonth> ultimoMesConfirmado(UUID recorrenciaId, UUID userId);

    void salvar(Ocorrencia ocorrencia);
}
