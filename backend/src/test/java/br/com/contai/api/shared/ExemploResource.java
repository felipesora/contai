package br.com.contai.api.shared;

import br.com.contai.domain.shared.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.RegraDeNegocioException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;

@Path("/exemplo")
public class ExemploResource {

    public record Entrada(@NotBlank String nome) {}

    @POST
    @Path("/validacao")
    public void validacao(@NotNull @Valid Entrada entrada) {}

    @GET
    @Path("/nao-encontrado")
    public String naoEncontrado() {
        throw new RecursoNaoEncontradoException("Conta não encontrada.");
    }

    @GET
    @Path("/regra")
    public String regra() {
        throw new RegraDeNegocioException("Saldo insuficiente.");
    }

    @GET
    @Path("/inesperado")
    public String inesperado() {
        throw new IllegalStateException("detalhe interno");
    }
}
