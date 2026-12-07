package br.com.contai.api.shared;

import java.util.List;

public record ErroResponse(int status, String erro, String mensagem, List<CampoErro> campos) {}
