/*
 * Camada de comunicação com o backend.
 * Toda conversa com a API passa por aqui, usando a Fetch API.
 */

const API_URL = "http://localhost:8080/api";

/** Erro padronizado: guarda o status HTTP, a mensagem e os erros por campo (vindos do ErroApi do backend). */
class ApiError extends Error {
    constructor(status, mensagem, campos = {}) {
        super(mensagem);
        this.status = status;
        this.campos = campos;
    }
}

async function requisitar(caminho, opcoes = {}) {
    let resposta;
    try {
        resposta = await fetch(API_URL + caminho, {
            headers: { "Content-Type": "application/json" },
            ...opcoes,
        });
    } catch (erroDeRede) {
        // fetch só lança exceção quando nem chega a falar com o servidor (backend desligado, CORS, etc.)
        throw new ApiError(0, "Não foi possível conectar à API. Verifique se o backend está rodando em localhost:8080.");
    }

    if (resposta.status === 204) {
        return null; // DELETE bem-sucedido não tem corpo
    }

    const corpo = await resposta.json().catch(() => null);

    if (!resposta.ok) {
        const mensagem = corpo?.mensagem || `Erro inesperado no servidor (HTTP ${resposta.status}).`;
        throw new ApiError(resposta.status, mensagem, corpo?.campos || {});
    }

    return corpo;
}

const api = {
    listarIncidentes: () => requisitar("/incidentes"),
    criarIncidente: (dados) => requisitar("/incidentes", { method: "POST", body: JSON.stringify(dados) }),
    atualizarIncidente: (id, dados) => requisitar(`/incidentes/${id}`, { method: "PUT", body: JSON.stringify(dados) }),
    excluirIncidente: (id) => requisitar(`/incidentes/${id}`, { method: "DELETE" }),

    listarAnalistas: () => requisitar("/analistas"),
    criarAnalista: (dados) => requisitar("/analistas", { method: "POST", body: JSON.stringify(dados) }),
    excluirAnalista: (id) => requisitar(`/analistas/${id}`, { method: "DELETE" }),
};
