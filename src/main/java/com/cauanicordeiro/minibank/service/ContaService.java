package com.cauanicordeiro.minibank.service;

import com.cauanicordeiro.minibank.dto.ContaResponse;
import com.cauanicordeiro.minibank.dto.CriarContaRequest;
import com.cauanicordeiro.minibank.dto.MovimentacaoResponse;
import com.cauanicordeiro.minibank.exception.ContaNaoEncontradaException;
import com.cauanicordeiro.minibank.exception.CpfJaCadastradoException;
import com.cauanicordeiro.minibank.exception.SaldoInsuficienteException;
import com.cauanicordeiro.minibank.model.Conta;
import com.cauanicordeiro.minibank.model.Movimentacao;
import com.cauanicordeiro.minibank.model.TipoMovimentacao;
import com.cauanicordeiro.minibank.repository.ContaRepository;
import com.cauanicordeiro.minibank.repository.MovimentacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Regras de negócio das contas: abertura, depósito, saque e extrato.
 * @Transactional: se algo falhar no meio, o banco desfaz tudo (rollback) —
 * saldo e movimentação nunca ficam dessincronizados.
 */
@Service
public class ContaService {

    private final ContaRepository contaRepository;
    private final MovimentacaoRepository movimentacaoRepository;

    // Injeção de dependência pelo construtor: o Spring entrega os repositórios prontos.
    public ContaService(ContaRepository contaRepository, MovimentacaoRepository movimentacaoRepository) {
        this.contaRepository = contaRepository;
        this.movimentacaoRepository = movimentacaoRepository;
    }

    @Transactional
    public ContaResponse criarConta(CriarContaRequest requisicao) {
        String cpfSomenteDigitos = requisicao.cpf().replaceAll("\\D", "");
        if (contaRepository.existsByCpf(cpfSomenteDigitos)) {
            throw new CpfJaCadastradoException();
        }

        BigDecimal saldoInicial = requisicao.saldoInicial() == null
                ? BigDecimal.ZERO.setScale(2)
                : Dinheiro.normalizar(requisicao.saldoInicial());

        Conta conta = contaRepository.save(
                new Conta(requisicao.titular().trim(), cpfSomenteDigitos, saldoInicial));

        if (saldoInicial.signum() > 0) {
            registrarMovimentacao(conta, TipoMovimentacao.DEPOSITO, saldoInicial, "Saldo inicial", null);
        }
        return ContaResponse.de(conta);
    }

    @Transactional(readOnly = true)
    public ContaResponse buscarConta(Long id) {
        return ContaResponse.de(buscarContaOuFalhar(id));
    }

    @Transactional(readOnly = true)
    public List<ContaResponse> listarContas() {
        return contaRepository.findAll().stream().map(ContaResponse::de).toList();
    }

    @Transactional
    public MovimentacaoResponse depositar(Long contaId, BigDecimal valor) {
        Conta conta = buscarContaComBloqueioOuFalhar(contaId);
        BigDecimal valorNormalizado = Dinheiro.normalizar(valor);
        conta.creditar(valorNormalizado);
        contaRepository.save(conta);
        Movimentacao movimentacao = registrarMovimentacao(
                conta, TipoMovimentacao.DEPOSITO, valorNormalizado, "Depósito", null);
        return MovimentacaoResponse.de(movimentacao);
    }

    @Transactional
    public MovimentacaoResponse sacar(Long contaId, BigDecimal valor) {
        Conta conta = buscarContaComBloqueioOuFalhar(contaId);
        BigDecimal valorNormalizado = Dinheiro.normalizar(valor);
        if (!conta.temSaldoPara(valorNormalizado)) {
            throw new SaldoInsuficienteException(contaId);
        }
        conta.debitar(valorNormalizado);
        contaRepository.save(conta);
        Movimentacao movimentacao = registrarMovimentacao(
                conta, TipoMovimentacao.SAQUE, valorNormalizado, "Saque", null);
        return MovimentacaoResponse.de(movimentacao);
    }

    @Transactional(readOnly = true)
    public List<MovimentacaoResponse> extrato(Long contaId) {
        buscarContaOuFalhar(contaId);
        return movimentacaoRepository.findByContaIdOrderByDataHoraAscIdAsc(contaId).stream()
                .map(MovimentacaoResponse::de)
                .toList();
    }

    private Conta buscarContaOuFalhar(Long id) {
        return contaRepository.findById(id).orElseThrow(() -> new ContaNaoEncontradaException(id));
    }

    /** Versão com bloqueio pessimista, usada quando o saldo vai mudar. */
    private Conta buscarContaComBloqueioOuFalhar(Long id) {
        return contaRepository.buscarPorIdComBloqueio(id)
                .orElseThrow(() -> new ContaNaoEncontradaException(id));
    }

    private Movimentacao registrarMovimentacao(Conta conta, TipoMovimentacao tipo, BigDecimal valor,
                                               String descricao, Long contaContraparteId) {
        Movimentacao movimentacao = new Movimentacao(
                conta, tipo, valor, conta.getSaldo(), descricao, contaContraparteId);
        return movimentacaoRepository.save(movimentacao);
    }
}
