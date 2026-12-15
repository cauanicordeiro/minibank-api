package com.cauanicordeiro.minibank.model;

/** Tipos de movimentação do extrato. Enum impede valores inválidos. */
public enum TipoMovimentacao {
    DEPOSITO,
    SAQUE,
    TRANSFERENCIA_ENVIADA,
    TRANSFERENCIA_RECEBIDA
}
