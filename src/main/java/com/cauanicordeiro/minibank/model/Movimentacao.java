package com.cauanicordeiro.minibank.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Uma linha do extrato. Guarda o saldo após a operação para o extrato
 * mostrar o saldo da época sem recalcular desde a abertura da conta.
 * Transferência gera duas movimentações: enviada na origem, recebida no destino.
 */
@Entity
@Table(name = "movimentacoes")
public class Movimentacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_id", nullable = false)
    private Conta conta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoMovimentacao tipo;

    /** Valor sempre positivo; o sinal vem do tipo. */
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal saldoApos;

    @Column(nullable = false, length = 200)
    private String descricao;

    /** Em transferências: id da outra conta. Nos demais casos, null. */
    private Long contaContraparteId;

    @Column(nullable = false)
    private LocalDateTime dataHora;

    protected Movimentacao() {
    }

    public Movimentacao(Conta conta, TipoMovimentacao tipo, BigDecimal valor,
                        BigDecimal saldoApos, String descricao, Long contaContraparteId) {
        this.conta = conta;
        this.tipo = tipo;
        this.valor = valor;
        this.saldoApos = saldoApos;
        this.descricao = descricao;
        this.contaContraparteId = contaContraparteId;
        this.dataHora = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Conta getConta() {
        return conta;
    }

    public TipoMovimentacao getTipo() {
        return tipo;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public BigDecimal getSaldoApos() {
        return saldoApos;
    }

    public String getDescricao() {
        return descricao;
    }

    public Long getContaContraparteId() {
        return contaContraparteId;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }
}
