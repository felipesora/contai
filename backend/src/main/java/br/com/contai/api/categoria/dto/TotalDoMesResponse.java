package br.com.contai.api.categoria.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.categoria.dto.TotalDoMesDto;
import br.com.contai.domain.categoria.model.TipoCategoria;
import java.util.UUID;

/** {@code total} é texto com sinal, como o valor do lançamento; {@code categoria} null é o "Sem categoria". */
public record TotalDoMesResponse(Categoria categoria, TipoCategoria tipo, String total) {

    public record Categoria(UUID id, String nome, boolean arquivada) {}

    public static TotalDoMesResponse de(TotalDoMesDto total) {
        return new TotalDoMesResponse(
                total.categoria() == null
                        ? null
                        : new Categoria(
                                total.categoria().id(),
                                total.categoria().nome(),
                                total.categoria().arquivada()),
                total.tipo(),
                ValorMonetario.escrever(total.total()));
    }
}
