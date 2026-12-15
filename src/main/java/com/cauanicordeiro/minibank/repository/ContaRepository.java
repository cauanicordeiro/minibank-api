package com.cauanicordeiro.minibank.repository;

import com.cauanicordeiro.minibank.model.Conta;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ContaRepository extends JpaRepository<Conta, Long> {

    boolean existsByCpf(String cpf);

    /**
     * Busca a conta com bloqueio pessimista (SELECT ... FOR UPDATE):
     * enquanto uma transação altera o saldo, outra espera a vez.
     * Evita duas transferências simultâneas lerem o mesmo saldo.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Conta c where c.id = :id")
    Optional<Conta> buscarPorIdComBloqueio(@Param("id") Long id);
}
