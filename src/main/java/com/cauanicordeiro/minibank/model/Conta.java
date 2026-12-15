package com.cauanicordeiro.minibank.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Conta bancária (entidade JPA: cada objeto vira uma linha na tabela contas).
 * Saldo em BigDecimal: double é aproximado e não serve para dinheiro.
 * @Version: bloqueio otimista contra alterações simultâneas no mesmo saldo.
 */
@Entity
@Table(name = "contas")
public class Conta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String titular;

    /** CPF só com dígitos (11 caracteres), único por conta. */
    @Column(nullable = false, unique = true, length = 11)
    private String cpf;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal saldo;

    @Column(nullable = false)
    private LocalDateTime criadaEm;

    @Version
    private Long versao;

    protected Conta() {
    }

    public Conta(String titular, String cpf, BigDecimal saldoInicial) {
        this.titular = titular;
        this.cpf = cpf;
        this.saldo = saldoInicial;
        this.criadaEm = LocalDateTime.now();
    }

    public void creditar(BigDecimal valor) {
        this.saldo = this.saldo.add(valor);
    }

    public void debitar(BigDecimal valor) {
        this.saldo = this.saldo.subtract(valor);
    }

    public boolean temSaldoPara(BigDecimal valor) {
        return this.saldo.compareTo(valor) >= 0;
    }

    public Long getId() {
        return id;
    }

    public String getTitular() {
        return titular;
    }

    public String getCpf() {
        return cpf;
    }

    public BigDecimal getSaldo() {
        return saldo;
    }

    public LocalDateTime getCriadaEm() {
        return criadaEm;
    }
}
