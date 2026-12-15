package com.cauanicordeiro.minibank.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Resultado de uma transferência: valor e os dois saldos já atualizados. */
public record TransferenciaResponse(
        Long origemId,
        Long destinoId,
        BigDecimal valor,
        BigDecimal saldoOrigemApos,
        BigDecimal saldoDestinoApos,
        LocalDateTime dataHora
) {
}
