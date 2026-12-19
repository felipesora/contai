package br.com.contai.application.recorrencia.dto;

import java.util.List;

public record PrevistosDto(List<PrevistoDto> atrasados, List<PrevistoDto> doMes) {}
