package com.querytel.sentinel;

import com.querytel.sentinel.model.Analista;
import com.querytel.sentinel.model.Categoria;
import com.querytel.sentinel.model.Incidente;
import com.querytel.sentinel.model.Severidade;
import com.querytel.sentinel.model.StatusIncidente;
import com.querytel.sentinel.repository.AnalistaRepository;
import com.querytel.sentinel.repository.IncidenteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AnalistaApiIntegrationTest {

    private static final String BASE_URL = "/api/analistas";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AnalistaRepository repository;

    @Autowired
    private IncidenteRepository incidenteRepository;

    @BeforeEach
    void limparBanco() {
        incidenteRepository.deleteAll();
        repository.deleteAll();
    }

    @Test
    void deveCriarListarEConsultarAnalista() throws Exception {
        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Ana Souza\",\"email\":\"Ana.Souza@Sentinel.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value("ana.souza@sentinel.com"));

        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nome").value("Ana Souza"));
    }

    @Test
    void deveValidarCamposDoAnalista() throws Exception {
        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"\",\"email\":\"email-invalido\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nome").exists())
                .andExpect(jsonPath("$.campos.email").exists());
    }

    @Test
    void deveRejeitarEmailDuplicado() throws Exception {
        repository.save(new Analista("Ana Souza", "ana@sentinel.com"));

        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Outra Ana\",\"email\":\"ANA@sentinel.com\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensagem").value("Já existe um analista cadastrado com este e-mail."));
    }

    @Test
    void deveRetornar404ParaAnalistaInexistente() throws Exception {
        mockMvc.perform(get(BASE_URL + "/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Analista com ID 999 não foi encontrado."));
        mockMvc.perform(delete(BASE_URL + "/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void naoDeveExcluirAnalistaComIncidentesVinculados() throws Exception {
        Analista analista = repository.save(new Analista("Bruno Lima", "bruno@sentinel.com"));
        incidenteRepository.save(new Incidente(
                "Malware detectado",
                "Arquivo malicioso na estação.",
                Categoria.MALWARE,
                Severidade.ALTA,
                StatusIncidente.ABERTO,
                null,
                null,
                analista
        ));

        mockMvc.perform(delete(BASE_URL + "/" + analista.getId()))
                .andExpect(status().isUnprocessableEntity());

        incidenteRepository.deleteAll();
        mockMvc.perform(delete(BASE_URL + "/" + analista.getId()))
                .andExpect(status().isNoContent());
    }
}
