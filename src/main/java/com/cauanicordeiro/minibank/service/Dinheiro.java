package com.cauanicordeiro.minibank.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Regras comuns de dinheiro: todo valor monetário tem exatamente 2 casas decimais. */
final class Dinheiro {

    private Dinheiro() {
    }

    static BigDecimal normalizar(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
