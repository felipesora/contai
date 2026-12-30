package br.com.contai.application.painel.usecase;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.fatura.repository.FaturaRepository;
import br.com.contai.domain.painel.model.CalculadoraDeCompromissos;
import br.com.contai.domain.painel.model.Compromissos;
import br.com.contai.domain.painel.model.DadosDosCompromissos;
import br.com.contai.domain.painel.model.FaturaAPagar;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Os compromissos pendentes do usuário logado (ADR 0028), para o que olha o que ainda vai entrar ou sair. Até uma data
 * são seis consultas, para qualquer número de contas, cartões ou meses: recorrências, ocorrências, cartões ativos e
 * arquivados, compras e faturas gravadas.
 */
@Component
public class CompromissosPendentes {

    private final RecorrenciaRepository recorrenciaRepository;
    private final OcorrenciaRepository ocorrenciaRepository;
    private final CartaoRepository cartaoRepository;
    private final CompraRepository compraRepository;
    private final FaturaRepository faturaRepository;
    private final CurrentUser currentUser;

    public CompromissosPendentes(
            RecorrenciaRepository recorrenciaRepository,
            OcorrenciaRepository ocorrenciaRepository,
            CartaoRepository cartaoRepository,
            CompraRepository compraRepository,
            FaturaRepository faturaRepository,
            CurrentUser currentUser) {
        this.recorrenciaRepository = recorrenciaRepository;
        this.ocorrenciaRepository = ocorrenciaRepository;
        this.cartaoRepository = cartaoRepository;
        this.compraRepository = compraRepository;
        this.faturaRepository = faturaRepository;
        this.currentUser = currentUser;
    }

    /**
     * @param limite o último dia, inclusive
     * @param hoje vem de quem chama, no fuso do usuário, para todos os números de uma resposta usarem o mesmo dia
     */
    public Compromissos ate(LocalDate limite, LocalDate hoje) {
        return buscar().ate(limite, hoje);
    }

    /** As seis consultas de {@link #ate}, para quem precisa calcular mais de uma vez com os mesmos dados. */
    public DadosDosCompromissos buscar() {
        UUID userId = currentUser.id();
        // Os arquivados também: um cartão arquivado não tem o que pagar, mas pode ter uma recorrência pendente
        List<Cartao> cartoes = new ArrayList<>(cartaoRepository.listarAtivos(userId));
        cartoes.addAll(cartaoRepository.listarArquivados(userId));
        List<UUID> ids = cartoes.stream().map(Cartao::getId).toList();
        return new DadosDosCompromissos(
                recorrenciaRepository.listarTodas(userId),
                ocorrenciaRepository.listarPorUsuario(userId),
                cartoes,
                compraRepository.listarPorCartoes(ids, userId),
                faturaRepository.listarPorCartoes(ids, userId));
    }

    /**
     * A fatura atual de cada cartão ativo, com as recorrências que ainda devem cair nela. Cinco consultas: as de
     * {@link #ate}, menos a dos cartões arquivados.
     */
    public List<FaturaAPagar> nasFaturasAtuais(LocalDate hoje) {
        UUID userId = currentUser.id();
        List<Cartao> cartoes = cartaoRepository.listarAtivos(userId);
        List<UUID> ids = cartoes.stream().map(Cartao::getId).toList();
        return CalculadoraDeCompromissos.nasFaturasAtuais(
                recorrenciaRepository.listarTodas(userId),
                ocorrenciaRepository.listarPorUsuario(userId),
                cartoes,
                compraRepository.listarPorCartoes(ids, userId),
                faturaRepository.listarPorCartoes(ids, userId),
                hoje);
    }
}
