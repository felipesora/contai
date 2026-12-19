package br.com.contai.application.recorrencia.usecase;

import br.com.contai.application.recorrencia.dto.RecorrenciaDto;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Três consultas por chamada, qualquer que seja o tamanho da lista: recorrências, contas e categorias. */
@Service
@Transactional(readOnly = true)
public class ListarRecorrenciasUseCase {

    private final RecorrenciasDoUsuario recorrencias;
    private final RecorrenciaRepository recorrenciaRepository;
    private final ContaRepository contaRepository;
    private final CategoriaRepository categoriaRepository;
    private final CurrentUser currentUser;

    public ListarRecorrenciasUseCase(
            RecorrenciasDoUsuario recorrencias,
            RecorrenciaRepository recorrenciaRepository,
            ContaRepository contaRepository,
            CategoriaRepository categoriaRepository,
            CurrentUser currentUser) {
        this.recorrencias = recorrencias;
        this.recorrenciaRepository = recorrenciaRepository;
        this.contaRepository = contaRepository;
        this.categoriaRepository = categoriaRepository;
        this.currentUser = currentUser;
    }

    /** As não encerradas, ou só as encerradas; em ordem de nome. */
    public List<RecorrenciaDto> executar(boolean encerradas) {
        UUID userId = currentUser.id();
        YearMonth mesAtual = recorrencias.mesAtual();
        List<Recorrencia> lista = encerradas
                ? recorrenciaRepository.listarEncerradas(userId, mesAtual)
                : recorrenciaRepository.listarNaoEncerradas(userId, mesAtual);

        List<UUID> idsDeContas =
                lista.stream().map(Recorrencia::getContaId).distinct().toList();
        List<UUID> idsDeCategorias = lista.stream()
                .map(Recorrencia::getCategoriaId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<UUID, Conta> contas = contaRepository.buscarPorIds(idsDeContas, userId).stream()
                .collect(Collectors.toMap(Conta::getId, Function.identity()));
        Map<UUID, Categoria> categorias = categoriaRepository.buscarPorIds(idsDeCategorias, userId).stream()
                .collect(Collectors.toMap(Categoria::getId, Function.identity()));

        return lista.stream()
                .map(r -> RecorrenciaDto.de(
                        r,
                        contas.get(r.getContaId()),
                        categorias.get(r.getCategoriaId()), // id nulo dá null: "Sem categoria"
                        mesAtual))
                .toList();
    }
}
