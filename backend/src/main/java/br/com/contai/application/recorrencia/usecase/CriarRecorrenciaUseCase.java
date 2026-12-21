package br.com.contai.application.recorrencia.usecase;

import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.recorrencia.dto.RecorrenciaDto;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CriarRecorrenciaUseCase {

    private final RecorrenciasDoUsuario recorrencias;
    private final DestinosDoUsuario destinos;
    private final CategoriasDoUsuario categorias;
    private final RecorrenciaRepository recorrenciaRepository;
    private final Clock clock;

    public CriarRecorrenciaUseCase(
            RecorrenciasDoUsuario recorrencias,
            DestinosDoUsuario destinos,
            CategoriasDoUsuario categorias,
            RecorrenciaRepository recorrenciaRepository,
            Clock clock) {
        this.recorrencias = recorrencias;
        this.destinos = destinos;
        this.categorias = categorias;
        this.recorrenciaRepository = recorrenciaRepository;
        this.clock = clock;
    }

    /**
     * {@code contaId} ou {@code cartaoId}, nunca os dois. {@code categoriaId} e {@code fim} são opcionais; {@code
     * mesDoAno} só na anual.
     */
    public RecorrenciaDto executar(
            String nome,
            TipoMovimento tipo,
            BigDecimal valor,
            UUID contaId,
            UUID cartaoId,
            UUID categoriaId,
            Frequencia frequencia,
            Integer mesDoAno,
            RegraDeData regra,
            YearMonth inicio,
            YearMonth fim) {
        // Busca antes de validar: conta, cartão ou categoria de outro usuário é 404, e não um erro de regra
        Destino destino = destinos.buscar(contaId, cartaoId);
        Categoria categoria = categorias.buscarOpcional(categoriaId);
        YearMonth mesAtual = recorrencias.mesAtual();
        Recorrencia recorrencia = Recorrencia.criar(
                recorrencias.userId(),
                nome,
                tipo,
                valor,
                destino.conta(),
                destino.cartao(),
                categoria,
                frequencia,
                mesDoAno,
                regra,
                inicio,
                fim,
                mesAtual,
                clock);

        recorrenciaRepository.salvar(recorrencia);
        return RecorrenciaDto.de(recorrencia, destino.conta(), destino.cartao(), categoria, mesAtual);
    }
}
