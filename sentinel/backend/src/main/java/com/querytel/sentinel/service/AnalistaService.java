package com.querytel.sentinel.service;

import com.querytel.sentinel.dto.AnalistaRequest;
import com.querytel.sentinel.exception.RecursoNaoEncontradoException;
import com.querytel.sentinel.exception.RegraNegocioException;
import com.querytel.sentinel.model.Analista;
import com.querytel.sentinel.repository.AnalistaRepository;
import com.querytel.sentinel.repository.IncidenteRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AnalistaService {

    private final AnalistaRepository repository;
    private final IncidenteRepository incidenteRepository;

    public AnalistaService(AnalistaRepository repository, IncidenteRepository incidenteRepository) {
        this.repository = repository;
        this.incidenteRepository = incidenteRepository;
    }

    @Transactional(readOnly = true)
    public List<Analista> listar() {
        return repository.findAll(Sort.by(Sort.Direction.ASC, "nome"));
    }

    @Transactional(readOnly = true)
    public Analista buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Analista", id));
    }

    @Transactional
    public Analista criar(AnalistaRequest request) {
        String email = request.email().trim().toLowerCase();
        if (repository.existsByEmailIgnoreCase(email)) {
            throw new RegraNegocioException("Já existe um analista cadastrado com este e-mail.");
        }
        return repository.save(new Analista(request.nome().trim(), email));
    }

    @Transactional
    public void excluir(Long id) {
        Analista analista = buscarPorId(id);
        if (incidenteRepository.existsByAnalistaId(id)) {
            throw new RegraNegocioException(
                    "Não é possível excluir o analista: existem incidentes vinculados a ele."
            );
        }
        repository.delete(analista);
    }
}
