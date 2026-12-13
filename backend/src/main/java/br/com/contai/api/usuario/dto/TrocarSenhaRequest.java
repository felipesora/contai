package br.com.contai.api.usuario.dto;

import jakarta.validation.constraints.NotBlank;

public record TrocarSenhaRequest(
        @NotBlank String senhaAtual, @NotBlank String novaSenha) {
    @Override
    public String toString() {
        return "TrocarSenhaRequest[***]";
    }
}
