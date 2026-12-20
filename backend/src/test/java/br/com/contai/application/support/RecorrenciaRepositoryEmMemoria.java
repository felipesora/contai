package br.com.contai.application.support;

import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Guarda e devolve cópias, como um banco: alterar uma recorrência sem chamar salvar não muda o que está guardado. */
public class RecorrenciaRepositoryEmMemoria implements RecorrenciaRepository {

    private final Map<UUID, Recorrencia> porId = new LinkedHashMap<>();
    /** Cartões em uso: a Recorrencia do domínio só ganha o cartão na issue #178. */
    public final Set<UUID> cartoesEmUso = new HashSet<>();

    @Override
    public Optional<Recorrencia> buscarPorId(UUID id, UUID userId) {
        return Optional.ofNullable(porId.get(id))
                .filter(r -> r.getUserId().equals(userId))
                .map(RecorrenciaRepositoryEmMemoria::copiar);
    }

    /** Aqui não há concorrência: trava nenhuma, só a mesma busca. */
    @Override
    public Optional<Recorrencia> buscarPorIdTravando(UUID id, UUID userId) {
        return buscarPorId(id, userId);
    }

    @Override
    public List<Recorrencia> listarNaoEncerradas(UUID userId, YearMonth mesAtual) {
        return listar(userId, mesAtual, false);
    }

    @Override
    public List<Recorrencia> listarEncerradas(UUID userId, YearMonth mesAtual) {
        return listar(userId, mesAtual, true);
    }

    private List<Recorrencia> listar(UUID userId, YearMonth mesAtual, boolean encerradas) {
        return porId.values().stream()
                .filter(r -> r.getUserId().equals(userId) && r.isEncerrada(mesAtual) == encerradas)
                .sorted(Comparator.comparing(Recorrencia::getNome))
                .map(RecorrenciaRepositoryEmMemoria::copiar)
                .toList();
    }

    @Override
    public List<Recorrencia> listarTodas(UUID userId) {
        return porId.values().stream()
                .filter(r -> r.getUserId().equals(userId))
                .map(RecorrenciaRepositoryEmMemoria::copiar)
                .toList();
    }

    @Override
    public boolean existePorConta(UUID contaId, UUID userId) {
        return porId.values().stream()
                .anyMatch(r -> r.getUserId().equals(userId) && r.getContaId().equals(contaId));
    }

    @Override
    public boolean existePorCartao(UUID cartaoId, UUID userId) {
        return cartoesEmUso.contains(cartaoId);
    }

    @Override
    public boolean existePorCategoria(UUID categoriaId, UUID userId) {
        return porId.values().stream()
                .anyMatch(r -> r.getUserId().equals(userId) && categoriaId.equals(r.getCategoriaId()));
    }

    @Override
    public void salvar(Recorrencia recorrencia) {
        porId.put(recorrencia.getId(), copiar(recorrencia));
    }

    /** Não apaga as ocorrências: o ON DELETE CASCADE do banco é conferido nos testes de integração. */
    @Override
    public void excluir(Recorrencia recorrencia) {
        porId.remove(recorrencia.getId());
    }

    /** O que está guardado, sem filtro de usuário: só para as verificações dos testes. */
    public Optional<Recorrencia> guardada(UUID id) {
        return Optional.ofNullable(porId.get(id)).map(RecorrenciaRepositoryEmMemoria::copiar);
    }

    private static Recorrencia copiar(Recorrencia r) {
        return Recorrencia.reconstituir(
                r.getId(),
                r.getUserId(),
                r.getContaId(),
                r.getCategoriaId(),
                r.getNome(),
                r.getTipo(),
                r.getValor(),
                r.getFrequencia(),
                r.getMesDoAno(),
                r.getRegra(),
                r.getInicio(),
                r.getFim(),
                r.getCriadoEm());
    }
}
