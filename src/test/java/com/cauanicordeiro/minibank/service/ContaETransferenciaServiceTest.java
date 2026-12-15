package com.cauanicordeiro.minibank.service;

import com.cauanicordeiro.minibank.dto.ContaResponse;
import com.cauanicordeiro.minibank.dto.CriarContaRequest;
import com.cauanicordeiro.minibank.dto.MovimentacaoResponse;
import com.cauanicordeiro.minibank.dto.TransferenciaRequest;
import com.cauanicordeiro.minibank.dto.TransferenciaResponse;
import com.cauanicordeiro.minibank.exception.ContaNaoEncontradaException;
import com.cauanicordeiro.minibank.exception.CpfJaCadastradoException;
import com.cauanicordeiro.minibank.exception.OperacaoInvalidaException;
import com.cauanicordeiro.minibank.exception.SaldoInsuficienteException;
import com.cauanicordeiro.minibank.model.TipoMovimentacao;
import com.cauanicordeiro.minibank.repository.ContaRepository;
import com.cauanicordeiro.minibank.repository.MovimentacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testes das regras de negócio com banco H2 real (nada de mock aqui:
 * queremos provar que transação, rollback e lock funcionam de verdade).
 */
@SpringBootTest
class ContaETransferenciaServiceTest {

    @Autowired
    private ContaService contaService;

    @Autowired
    private TransferenciaService transferenciaService;

    @Autowired
    private ContaRepository contaRepository;

    @Autowired
    private MovimentacaoRepository movimentacaoRepository;

    @BeforeEach
    void limparBanco() {
        movimentacaoRepository.deleteAll();
        contaRepository.deleteAll();
    }

    @Test
    void criarContaComSaldoInicialRegistraMovimentacao() {
        ContaResponse conta = contaService.criarConta(
                new CriarContaRequest("Ana Silva", "529.982.247-25", new BigDecimal("500.00")));

        assertThat(conta.saldo()).isEqualByComparingTo("500.00");
        assertThat(conta.cpf()).isEqualTo("529.982.247-25");

        List<MovimentacaoResponse> extrato = contaService.extrato(conta.id());
        assertThat(extrato).hasSize(1);
        assertThat(extrato.get(0).tipo()).isEqualTo(TipoMovimentacao.DEPOSITO);
        assertThat(extrato.get(0).descricao()).isEqualTo("Saldo inicial");
    }

    @Test
    void criarContaSemSaldoInicialComecaZerada() {
        ContaResponse conta = contaService.criarConta(
                new CriarContaRequest("Bruno Costa", "11144477735", null));

        assertThat(conta.saldo()).isEqualByComparingTo("0.00");
        assertThat(contaService.extrato(conta.id())).isEmpty();
    }

    @Test
    void cpfDuplicadoEhRejeitado() {
        contaService.criarConta(new CriarContaRequest("Ana Silva", "52998224725", null));

        assertThatThrownBy(() -> contaService.criarConta(
                new CriarContaRequest("Outra Ana", "529.982.247-25", null)))
                .isInstanceOf(CpfJaCadastradoException.class);
    }

    @Test
    void depositoESaqueAtualizamSaldoEExtrato() {
        ContaResponse conta = contaService.criarConta(
                new CriarContaRequest("Ana Silva", "52998224725", new BigDecimal("100.00")));

        MovimentacaoResponse deposito = contaService.depositar(conta.id(), new BigDecimal("50.25"));
        assertThat(deposito.saldoApos()).isEqualByComparingTo("150.25");

        MovimentacaoResponse saque = contaService.sacar(conta.id(), new BigDecimal("30.00"));
        assertThat(saque.saldoApos()).isEqualByComparingTo("120.25");

        assertThat(contaService.buscarConta(conta.id()).saldo()).isEqualByComparingTo("120.25");
        assertThat(contaService.extrato(conta.id()))
                .extracting(MovimentacaoResponse::tipo)
                .containsExactly(TipoMovimentacao.DEPOSITO, TipoMovimentacao.DEPOSITO, TipoMovimentacao.SAQUE);
    }

    @Test
    void saqueSemSaldoNaoAlteraNada() {
        ContaResponse conta = contaService.criarConta(
                new CriarContaRequest("Ana Silva", "52998224725", new BigDecimal("40.00")));

        assertThatThrownBy(() -> contaService.sacar(conta.id(), new BigDecimal("40.01")))
                .isInstanceOf(SaldoInsuficienteException.class);

        assertThat(contaService.buscarConta(conta.id()).saldo()).isEqualByComparingTo("40.00");
        assertThat(contaService.extrato(conta.id())).hasSize(1); // só o saldo inicial
    }

    @Test
    void transferenciaValidaDebitaECreditaAtomicamente() {
        ContaResponse origem = contaService.criarConta(
                new CriarContaRequest("Ana Silva", "52998224725", new BigDecimal("1000.00")));
        ContaResponse destino = contaService.criarConta(
                new CriarContaRequest("Bruno Costa", "11144477735", new BigDecimal("100.00")));

        TransferenciaResponse resultado = transferenciaService.transferir(
                new TransferenciaRequest(origem.id(), destino.id(), new BigDecimal("250.50")));

        assertThat(resultado.saldoOrigemApos()).isEqualByComparingTo("749.50");
        assertThat(resultado.saldoDestinoApos()).isEqualByComparingTo("350.50");
        assertThat(contaService.buscarConta(origem.id()).saldo()).isEqualByComparingTo("749.50");
        assertThat(contaService.buscarConta(destino.id()).saldo()).isEqualByComparingTo("350.50");

        MovimentacaoResponse enviada = contaService.extrato(origem.id()).get(1);
        assertThat(enviada.tipo()).isEqualTo(TipoMovimentacao.TRANSFERENCIA_ENVIADA);
        assertThat(enviada.contaContraparteId()).isEqualTo(destino.id());

        MovimentacaoResponse recebida = contaService.extrato(destino.id()).get(1);
        assertThat(recebida.tipo()).isEqualTo(TipoMovimentacao.TRANSFERENCIA_RECEBIDA);
        assertThat(recebida.contaContraparteId()).isEqualTo(origem.id());
    }

    @Test
    void transferenciaSemSaldoFazRollbackCompleto() {
        ContaResponse origem = contaService.criarConta(
                new CriarContaRequest("Ana Silva", "52998224725", new BigDecimal("100.00")));
        ContaResponse destino = contaService.criarConta(
                new CriarContaRequest("Bruno Costa", "11144477735", new BigDecimal("50.00")));

        assertThatThrownBy(() -> transferenciaService.transferir(
                new TransferenciaRequest(origem.id(), destino.id(), new BigDecimal("150.00"))))
                .isInstanceOf(SaldoInsuficienteException.class);

        // Rollback: nenhum saldo muda e nenhuma movimentação nova aparece.
        assertThat(contaService.buscarConta(origem.id()).saldo()).isEqualByComparingTo("100.00");
        assertThat(contaService.buscarConta(destino.id()).saldo()).isEqualByComparingTo("50.00");
        assertThat(contaService.extrato(origem.id())).hasSize(1);
        assertThat(contaService.extrato(destino.id())).hasSize(1);
    }

    @Test
    void transferenciaParaPropriaContaEhRejeitada() {
        ContaResponse conta = contaService.criarConta(
                new CriarContaRequest("Ana Silva", "52998224725", new BigDecimal("100.00")));

        assertThatThrownBy(() -> transferenciaService.transferir(
                new TransferenciaRequest(conta.id(), conta.id(), new BigDecimal("10.00"))))
                .isInstanceOf(OperacaoInvalidaException.class);
    }

    @Test
    void contaInexistenteLancaExcecao() {
        assertThatThrownBy(() -> contaService.buscarConta(999L))
                .isInstanceOf(ContaNaoEncontradaException.class);
        assertThatThrownBy(() -> contaService.depositar(999L, new BigDecimal("10.00")))
                .isInstanceOf(ContaNaoEncontradaException.class);
    }

    /**
     * Concorrência: origem com R$ 100 e duas transferências simultâneas de R$ 80.
     * Só uma pode passar. Se as duas lessem o saldo ao mesmo tempo sem lock,
     * a conta terminaria negativa (dinheiro criado do nada).
     */
    @Test
    void transferenciasSimultaneasNaoCriamDinheiro() throws Exception {
        ContaResponse origem = contaService.criarConta(
                new CriarContaRequest("Ana Silva", "52998224725", new BigDecimal("100.00")));
        ContaResponse destino = contaService.criarConta(
                new CriarContaRequest("Bruno Costa", "11144477735", BigDecimal.ZERO));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch largada = new CountDownLatch(1);
        AtomicInteger sucessos = new AtomicInteger();
        AtomicInteger recusas = new AtomicInteger();

        Runnable tentarTransferir = () -> {
            try {
                largada.await();
                transferenciaService.transferir(new TransferenciaRequest(
                        origem.id(), destino.id(), new BigDecimal("80.00")));
                sucessos.incrementAndGet();
            } catch (SaldoInsuficienteException e) {
                recusas.incrementAndGet();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        };

        Future<?> primeira = executor.submit(tentarTransferir);
        Future<?> segunda = executor.submit(tentarTransferir);
        largada.countDown(); // solta as duas ao mesmo tempo
        primeira.get();
        segunda.get();
        executor.shutdown();

        assertThat(sucessos.get()).isEqualTo(1);
        assertThat(recusas.get()).isEqualTo(1);
        assertThat(contaService.buscarConta(origem.id()).saldo()).isEqualByComparingTo("20.00");
        assertThat(contaService.buscarConta(destino.id()).saldo()).isEqualByComparingTo("80.00");
    }
}
