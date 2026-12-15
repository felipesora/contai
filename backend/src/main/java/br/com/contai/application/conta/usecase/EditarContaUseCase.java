package br.com.contai.application.conta.usecase;

import br.com.contai.application.conta.dto.ContaDto;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EditarContaUseCase {

    private final ContasDoUsuario contas;
    private final ContaRepository contaRepository;

    public EditarContaUseCase(ContasDoUsuario contas, ContaRepository contaRepository) {
        this.contas = contas;
        this.contaRepository = contaRepository;
    }

    public ContaDto executar(UUID contaId, String nome, String instituicao, String produto) {
        Conta conta = contas.buscar(contaId);
        conta.editar(nome, instituicao, produto);
        contaRepository.salvar(conta);
        return ContaDto.de(conta, contas.saldo(conta));
    }
}
