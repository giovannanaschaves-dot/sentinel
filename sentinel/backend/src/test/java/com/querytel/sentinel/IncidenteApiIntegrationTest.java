package com.querytel.sentinel;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.querytel.sentinel.model.Analista;
import com.querytel.sentinel.model.Categoria;
import com.querytel.sentinel.model.Incidente;
import com.querytel.sentinel.model.Severidade;
import com.querytel.sentinel.model.StatusIncidente;
import com.querytel.sentinel.repository.AnalistaRepository;
import com.querytel.sentinel.repository.IncidenteRepository;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class IncidenteApiIntegrationTest {

    private static final String BASE_URL = "/api/incidentes";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IncidenteRepository repository;

    @Autowired
    private AnalistaRepository analistaRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Analista analista;

    @BeforeEach
    void prepararBanco() {
        repository.deleteAll();
        analistaRepository.deleteAll();
        analista = analistaRepository.save(new Analista("Analista Teste", "teste@sentinel.com"));
    }

    private String incidenteValido() {
        return """
                {
                  "titulo": "Acesso suspeito",
                  "descricao": "Tentativas de acesso fora do horário comercial.",
                  "categoria": "ACESSO_NAO_AUTORIZADO",
                  "severidade": "ALTA",
                  "status": "ABERTO",
                  "origem": "Monitoramento",
                  "analistaId": %d
                }
                """.formatted(analista.getId());
    }

    @Test
    void deveExecutarCicloCrudCompleto() throws Exception {
        String respostaCriacao = mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(incidenteValido()))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.analista.id").value(analista.getId()))
                .andExpect(jsonPath("$.analista.nome").value("Analista Teste"))
                .andExpect(jsonPath("$.dataRegistro", notNullValue()))
                .andExpect(jsonPath("$.dataAtualizacao", notNullValue()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = objectMapper.readTree(respostaCriacao).get("id").asLong();
        String dataRegistroOriginal = objectMapper.readTree(respostaCriacao).get("dataRegistro").asText();
        String dataAtualizacaoOriginal = objectMapper.readTree(respostaCriacao).get("dataAtualizacao").asText();

        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].categoria").value("ACESSO_NAO_AUTORIZADO"))
                .andExpect(jsonPath("$[0].analista.email").value("teste@sentinel.com"));

        mockMvc.perform(get(BASE_URL + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Acesso suspeito"))
                .andExpect(jsonPath("$.analista.nome").value("Analista Teste"));

        Analista outro = analistaRepository.save(new Analista("Outro Analista", "outro@sentinel.com"));
        String atualizacao = """
                {
                  "titulo": "Acesso não autorizado",
                  "descricao": "Credenciais acessadas sem permissão.",
                  "categoria": "ATIVIDADE_SUSPEITA",
                  "severidade": "CRITICA",
                  "status": "EM_ANALISE",
                  "origem": "EDR",
                  "detalhesResolucao": null,
                  "analistaId": %d
                }
                """.formatted(outro.getId());
        String respostaAtualizacao = mockMvc.perform(put(BASE_URL + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(atualizacao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Acesso não autorizado"))
                .andExpect(jsonPath("$.severidade").value("CRITICA"))
                .andExpect(jsonPath("$.status").value("EM_ANALISE"))
                .andExpect(jsonPath("$.analista.nome").value("Outro Analista"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        var incidenteAtualizado = objectMapper.readTree(respostaAtualizacao);
        assertEquals(dataRegistroOriginal, incidenteAtualizado.get("dataRegistro").asText());
        assertNotEquals(dataAtualizacaoOriginal, incidenteAtualizado.get("dataAtualizacao").asText());

        mockMvc.perform(patch(BASE_URL + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVIDO\",\"detalhesResolucao\":\"Senha redefinida e sessão encerrada.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVIDO"))
                .andExpect(jsonPath("$.detalhesResolucao").value("Senha redefinida e sessão encerrada."))
                .andExpect(jsonPath("$.analista.nome").value("Outro Analista"));

        mockMvc.perform(patch(BASE_URL + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"analistaId\":" + analista.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analista.id").value(analista.getId()));

        mockMvc.perform(delete(BASE_URL + "/" + id))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(BASE_URL + "/" + id))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornar400QuandoCamposObrigatoriosForemInvalidos() throws Exception {
        String corpoInvalido = """
                {
                  "titulo": "abc",
                  "descricao": "",
                  "categoria": null,
                  "severidade": "ALTA",
                  "status": "ABERTO"
                }
                """;

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.campos.titulo").exists())
                .andExpect(jsonPath("$.campos.descricao").exists())
                .andExpect(jsonPath("$.campos.analistaId").exists());
    }

    @Test
    void deveRejeitarAnalistaInexistente() throws Exception {
        String corpo = incidenteValido().replace(
                "\"analistaId\": " + analista.getId(),
                "\"analistaId\": 999999"
        );

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensagem").value("Analista com ID 999999 não foi encontrado."));
    }

    @Test
    void deveRejeitarValorDeEnumDesconhecido() throws Exception {
        String corpo = incidenteValido().replace("\"ALTA\"", "\"URGENTE\"");

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "O corpo da requisição está malformado ou contém um valor inválido."
                ));
    }

    @Test
    void deveExigirDetalhesAoResolverIncidente() throws Exception {
        String resolvidoSemDetalhes = """
                {
                  "titulo": "Malware identificado",
                  "descricao": "Arquivo malicioso detectado na estação.",
                  "categoria": "MALWARE",
                  "severidade": "ALTA",
                  "status": "RESOLVIDO",
                  "analistaId": %d
                }
                """.formatted(analista.getId());

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resolvidoSemDetalhes))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.mensagem").value(
                        "Incidentes com status RESOLVIDO devem possuir detalhes da resolução."
                ));
    }

    @Test
    void deveRetornar404ParaIdentificadorInexistenteEmOperacoesDeEscrita() throws Exception {
        mockMvc.perform(put(BASE_URL + "/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(incidenteValido()))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch(BASE_URL + "/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Título atualizado\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch(BASE_URL + "/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete(BASE_URL + "/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveIgnorarIdEDatasEnviadosPeloCliente() throws Exception {
        String corpoComCamposDeControle = """
                {
                  "id": 789,
                  "titulo": "Incidente informado",
                  "descricao": "Registro válido para testar campos controlados pelo servidor.",
                  "categoria": "OUTRO",
                  "severidade": "BAIXA",
                  "status": "ABERTO",
                  "analistaId": %d,
                  "dataRegistro": "2000-01-01T00:00:00",
                  "dataAtualizacao": "2000-01-01T00:00:00"
                }
                """.formatted(analista.getId());

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoComCamposDeControle))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(not(789)))
                .andExpect(jsonPath("$.dataRegistro").value(not("2000-01-01T00:00:00")));
    }

    @Test
    void deveRejeitarPatchVazioECamposInvalidos() throws Exception {
        Incidente incidente = criarIncidentePersistido();
        mockMvc.perform(patch(BASE_URL + "/" + incidente.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(patch(BASE_URL + "/" + incidente.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.titulo").exists());
    }

    @Test
    void deveAplicarLimitesDeTituloEDescricao() throws Exception {
        String tituloNoLimite = "T".repeat(120);
        String descricaoNoLimite = "D".repeat(1000);
        String corpoNoLimite = objectMapper.writeValueAsString(Map.of(
                "titulo", tituloNoLimite,
                "descricao", descricaoNoLimite,
                "categoria", "OUTRO",
                "severidade", "BAIXA",
                "status", "ABERTO",
                "analistaId", analista.getId()
        ));

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoNoLimite))
                .andExpect(status().isCreated());

        String corpoTituloLongo = corpoNoLimite.replace(tituloNoLimite, "T".repeat(121));
        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoTituloLongo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.titulo").exists());

        String corpoDescricaoLonga = corpoNoLimite.replace(descricaoNoLimite, "D".repeat(1001));
        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDescricaoLonga))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.descricao").exists());
    }

    @Test
    void deveMapearDuasEntidadesJPA() {
        assertEquals(2, entityManagerFactory.getMetamodel().getEntities().size());
    }

    private Incidente criarIncidentePersistido() {
        return repository.save(new Incidente(
                "Acesso suspeito",
                "Tentativas de acesso fora do horário comercial.",
                Categoria.ACESSO_NAO_AUTORIZADO,
                Severidade.ALTA,
                StatusIncidente.ABERTO,
                null,
                null,
                analista
        ));
    }
}
