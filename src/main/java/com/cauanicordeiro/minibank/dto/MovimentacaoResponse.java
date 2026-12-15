package com.cauanicordeiro.minibank.dto;

import com.cauanicordeiro.minibank.model.Movimentacao;
import com.cauanicordeiro.minibank.model.TipoMovimentacao;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Uma linha do extrato, como a API a devolve. */
public record MovimentacaoResponse(
        Long id,
        TipoMovimentacao tipo,
        BigDecimal valor,
        BigDecimal saldoApos,
        String descricao,
        Long contaContraparteId,
        LocalDateTime dataHora
) {

    public static MovimentacaoResponse de(Movimentacao movimentacao) {
        return new MovimentacaoResponse(
                movimentacao.getId(),
                movimentacao.getTipo(),
                movimentacao.getValor(),
                movimentacao.getSaldoApos(),
                movimentacao.getDescricao(),
                movimentacao.getContaContraparteId(),
                movimentacao.getDataHora());
    }
}
