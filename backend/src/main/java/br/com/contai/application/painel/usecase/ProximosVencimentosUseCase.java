package br.com.contai.application.painel.usecase;

import br.com.contai.application.painel.dto.VencimentoDto;
import br.com.contai.application.painel.dto.VencimentoDto.CartaoDoVencimento;
import br.com.contai.application.painel.dto.VencimentoDto.CategoriaDoVencimento;
import br.com.contai.application.painel.dto.VencimentoDto.ContaDoVencimento;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.painel.model.Compromissos;
import br.com.contai.domain.painel.model.FaturaAPagar;
import br.com.contai.domain.painel.model.ProximosVencimentos;
import br.com.contai.domain.painel.model.Vencimento;
import br.com.contai.domain.recorrencia.model.Previsto;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Os próximos vencimentos do painel (issue #186, ADR 0028): recorrências e faturas atrasadas ou que vencem nos
 * próximos {@value ProximosVencimentos#DIAS} dias, contados de hoje. Os pendentes vêm de {@link CompromissosPendentes},
 * o mesmo serviço dos cards, e depois são só três consultas para os nomes.
 */
@Service
@Transactional(readOnly = true)
public class ProximosVencimentosUseCase {

    private final CompromissosPendentes compromissos;
    private final ContaRepository contaRepository;
    private final CartaoRepository cartaoRepository;
    private final CategoriaRepository categoriaRepository;
    private final CurrentUser currentUser;
    private final Calendario calendario;

    public ProximosVencimentosUseCase(
            CompromissosPendentes compromissos,
            ContaRepository contaRepository,
            CartaoRepository cartaoRepository,
            CategoriaRepository categoriaRepository,
            CurrentUser currentUser,
            Calendario calendario) {
        this.compromissos = compromissos;
        this.contaRepository = contaRepository;
        this.cartaoRepository = cartaoRepository;
        this.categoriaRepository = categoriaRepository;
        this.currentUser = currentUser;
        this.calendario = calendario;
    }

    public List<VencimentoDto> executar() {
        LocalDate hoje = calendario.hoje();
        UUID userId = currentUser.id();
        Compromissos pendentes = compromissos.ate(ProximosVencimentos.limite(hoje), hoje);

        Set<UUID> idsDeCartao = new HashSet<>();
        pendentes.faturas().stream().map(FaturaAPagar::cartaoId).forEach(idsDeCartao::add);
        pendentes.recorrenciasNoCartao().stream().map(Previsto::cartaoId).forEach(idsDeCartao::add);
        Map<UUID, Cartao> cartoes =
                porId(idsDeCartao, ids -> cartaoRepository.buscarPorIds(ids, userId), Cartao::getId);

        List<Vencimento> vencimentos = ProximosVencimentos.de(pendentes, cartoes, hoje);

        Map<UUID, Conta> contas = porId(
                idsDe(vencimentos, Vencimento::contaId),
                ids -> contaRepository.buscarPorIds(ids, userId),
                Conta::getId);
        Map<UUID, Categoria> categorias = porId(
                idsDe(vencimentos, Vencimento::categoriaId),
                ids -> categoriaRepository.buscarPorIds(ids, userId),
                Categoria::getId);

        return vencimentos.stream()
                .map(v -> new VencimentoDto(
                        v,
                        ContaDoVencimento.de(buscar(contas, v.contaId())),
                        CartaoDoVencimento.de(buscar(cartoes, v.cartaoId())),
                        CategoriaDoVencimento.de(buscar(categorias, v.categoriaId()))))
                .toList();
    }

    private static Set<UUID> idsDe(List<Vencimento> vencimentos, Function<Vencimento, UUID> id) {
        return vencimentos.stream().map(id).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** Sem ids, sem consulta. */
    private static <T> Map<UUID, T> porId(
            Set<UUID> ids, Function<Collection<UUID>, List<T>> buscar, Function<T, UUID> id) {
        return ids.isEmpty() ? Map.of() : buscar.apply(ids).stream().collect(Collectors.toMap(id, Function.identity()));
    }

    private static <T> T buscar(Map<UUID, T> porId, UUID id) {
        return id == null ? null : porId.get(id);
    }
}
