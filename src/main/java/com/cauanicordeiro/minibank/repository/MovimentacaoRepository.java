package com.cauanicordeiro.minibank.repository;

import com.cauanicordeiro.minibank.model.Movimentacao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MovimentacaoRepository extends JpaRepository<Movimentacao, Long> {

    /** Extrato em ordem cronológica (id desempata operações no mesmo instante). */
    List<Movimentacao> findByContaIdOrderByDataHoraAscIdAsc(Long contaId);
}
