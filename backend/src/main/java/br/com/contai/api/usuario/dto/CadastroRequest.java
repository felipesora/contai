package br.com.contai.api.usuario.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CadastroRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotBlank @Email String email,
        @NotBlank String senha) {
    @Override
    public String toString() {
        return "CadastroRequest[email=" + email + "]";
    }
}
