package com.cauanicordeiro.minibank.controller;

import com.cauanicordeiro.minibank.repository.ContaRepository;
import com.cauanicordeiro.minibank.repository.MovimentacaoRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes da API HTTP com MockMvc: simulam requisições reais (JSON, status)
 * sem precisar subir um servidor de verdade.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ContaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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
    void criarContaRetorna201ComSaldo() throws Exception {
        mockMvc.perform(post("/contas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titular": "Ana Silva", "cpf": "529.982.247-25", "saldoInicial": 500.00}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.titular").value("Ana Silva"))
                .andExpect(jsonPath("$.cpf").value("529.982.247-25"))
                .andExpect(jsonPath("$.saldo").value(500.00));
    }

    @Test
    void criarContaComCpfInvalidoRetorna400Padronizado() throws Exception {
        mockMvc.perform(post("/contas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titular": "Ana Silva", "cpf": "123", "saldoInicial": 500.00}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.mensagem").exists())
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void criarContaComValorNegativoRetorna400() throws Exception {
        long contaId = criarConta("Ana Silva", "52998224725", "100.00");

        mockMvc.perform(post("/contas/{id}/depositos", contaId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"valor": -10.00}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void buscarContaInexistenteRetorna404() throws Exception {
        mockMvc.perform(get("/contas/{id}", 999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Conta não encontrada: id 999"));
    }

    @Test
    void saqueSemSaldoRetorna422() throws Exception {
        long contaId = criarConta("Ana Silva", "52998224725", "40.00");

        mockMvc.perform(post("/contas/{id}/saques", contaId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"valor": 100.00}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void fluxoCompletoDeTransferenciaEExtrato() throws Exception {
        long origemId = criarConta("Ana Silva", "52998224725", "1000.00");
        long destinoId = criarConta("Bruno Costa", "11144477735", "0.00");

        mockMvc.perform(post("/transferencias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"origemId": %d, "destinoId": %d, "valor": 300.00}
                                """.formatted(origemId, destinoId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saldoOrigemApos").value(700.00))
                .andExpect(jsonPath("$.saldoDestinoApos").value(300.00));

        mockMvc.perform(get("/contas/{id}", origemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(700.00));

        mockMvc.perform(get("/contas/{id}/extrato", destinoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("TRANSFERENCIA_RECEBIDA"))
                .andExpect(jsonPath("$[0].valor").value(300.00))
                .andExpect(jsonPath("$[0].saldoApos").value(300.00));
    }

    @Test
    void transferenciaSemSaldoRetorna422ENaoAlteraSaldos() throws Exception {
        long origemId = criarConta("Ana Silva", "52998224725", "100.00");
        long destinoId = criarConta("Bruno Costa", "11144477735", "0.00");

        mockMvc.perform(post("/transferencias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"origemId": %d, "destinoId": %d, "valor": 500.00}
                                """.formatted(origemId, destinoId)))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(get("/contas/{id}", origemId))
                .andExpect(jsonPath("$.saldo").value(100.00));
        mockMvc.perform(get("/contas/{id}", destinoId))
                .andExpect(jsonPath("$.saldo").value(0.00));
    }

    private long criarConta(String titular, String cpf, String saldoInicial) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/contas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titular": "%s", "cpf": "%s", "saldoInicial": %s}
                                """.formatted(titular, cpf, saldoInicial)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode corpo = objectMapper.readTree(resultado.getResponse().getContentAsString());
        assertThat(corpo.get("id")).isNotNull();
        return corpo.get("id").asLong();
    }
}
