package br.com.contai.domain.investimento.model;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Quando uma movimentação ou um valor informado pode ter acontecido (ADR 0030). */
public final class DataNoProduto {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private DataNoProduto() {}

    public static void validar(Conta produto, LocalDate data, LocalDate hoje) {
        if (data.isAfter(hoje)) {
            throw new RegraDeNegocioException("A data não pode ser depois de hoje.");
        }
        if (data.isBefore(produto.getDataReferencia())) {
            throw new RegraDeNegocioException("Este produto foi cadastrado com a data de "
                    + formatar(produto.getDataReferencia())
                    + ". Use essa data ou uma depois dela: o que veio antes já está no valor aplicado.");
        }
    }

    /** Um registro de antes da data de referência pode ser corrigido, desde que a data fique como está. */
    public static void validarEdicao(Conta produto, LocalDate atual, LocalDate nova, LocalDate hoje) {
        if (!nova.isEqual(atual)) {
            validar(produto, nova, hoje);
        }
    }

    public static String formatar(LocalDate data) {
        return DIA.format(data);
    }
}
