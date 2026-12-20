package br.com.contai.api.painel.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.painel.dto.GastoDaCategoriaDto;
import java.util.UUID;

/** Gasto em valor positivo, como em {@link MesResponse}. {@code categoria} nula é o "Sem categoria". */
public record GastoDaCategoriaResponse(Categoria categoria, String pago, String previsto) {

    public record Categoria(UUID id, String nome) {}

    public static GastoDaCategoriaResponse de(GastoDaCategoriaDto gasto) {
        Categoria categoria = gasto.categoria() == null
                ? null
                : new Categoria(gasto.categoria().id(), gasto.categoria().nome());
        return new GastoDaCategoriaResponse(
                categoria, ValorMonetario.escrever(gasto.pago()), ValorMonetario.escrever(gasto.previsto()));
    }
}
