/*
 * Lógica da interface: renderiza as telas, trata formulários e mostra mensagens.
 * Depende de js/api.js (carregado antes no index.html).
 */

const CATEGORIAS = {
    ACESSO_NAO_AUTORIZADO: "Acesso não autorizado",
    VAZAMENTO_DE_DADOS: "Vazamento de dados",
    MALWARE: "Malware",
    INDISPONIBILIDADE: "Indisponibilidade",
    ATIVIDADE_SUSPEITA: "Atividade suspeita",
    OUTRO: "Outro",
};
const SEVERIDADES = { BAIXA: "Baixa", MEDIA: "Média", ALTA: "Alta", CRITICA: "Crítica" };
const STATUS = { ABERTO: "Aberto", EM_ANALISE: "Em análise", RESOLVIDO: "Resolvido" };

const estado = {
    incidentes: [],
    analistas: [],
    editandoId: null,       // null = cadastro; número = edição
    acaoConfirmada: null,   // função executada ao confirmar uma exclusão
};

const $ = (seletor) => document.querySelector(seletor);

/* ---------------------------------------------------------------- utilidades */

/** Evita que textos vindos da API sejam interpretados como HTML (proteção contra XSS). */
function esc(texto) {
    const div = document.createElement("div");
    div.textContent = texto ?? "";
    return div.innerHTML;
}

function formatarData(iso) {
    if (!iso) return "–";
    return new Date(iso.slice(0, 19)).toLocaleString("pt-BR", { dateStyle: "short", timeStyle: "short" });
}

function linhaMensagem(colunas, texto, erro = false) {
    return `<tr><td colspan="${colunas}" class="linha-vazia ${erro ? "linha-erro" : ""}">${esc(texto)}</td></tr>`;
}

function opcoes(mapa, rotuloVazio) {
    const vazia = `<option value="">${rotuloVazio}</option>`;
    return vazia + Object.entries(mapa).map(([valor, rotulo]) => `<option value="${valor}">${rotulo}</option>`).join("");
}

function notificar(mensagem, tipo = "sucesso") {
    const toast = document.createElement("div");
    toast.className = `toast toast-${tipo}`;
    toast.textContent = mensagem;
    $("#toasts").appendChild(toast);
    setTimeout(() => toast.remove(), 5000);
}

function definirStatusApi(online) {
    const selo = $("#api-status");
    selo.textContent = online ? "API online" : "API offline";
    selo.className = `api-status ${online ? "online" : "offline"}`;
}

/* ------------------------------------------------- erros de validação no form */

function limparErros(form) {
    form.querySelectorAll(".erro-campo").forEach((el) => (el.textContent = ""));
    form.querySelectorAll(".campo.invalido").forEach((el) => el.classList.remove("invalido"));
    const alerta = form.querySelector(".alerta-form");
    alerta.hidden = true;
    alerta.textContent = "";
}

/** Mostra a mensagem geral no topo do formulário e a mensagem de cada campo embaixo dele. */
function mostrarErros(form, erro) {
    const alerta = form.querySelector(".alerta-form");
    alerta.textContent = erro.message;
    alerta.hidden = false;

    Object.entries(erro.campos || {}).forEach(([campo, mensagem]) => {
        const alvo = form.querySelector(`[data-erro="${campo}"]`);
        if (alvo) {
            alvo.textContent = mensagem;
            alvo.closest(".campo").classList.add("invalido");
        }
    });

    // Regra de negócio RN07 (422) não vem com "campos": destacamos o campo manualmente
    if (erro.status === 422 && erro.message.includes("detalhes da resolução")) {
        const alvo = form.querySelector('[data-erro="detalhesResolucao"]');
        if (alvo) {
            alvo.textContent = "Obrigatório quando o status é Resolvido.";
            alvo.closest(".campo").classList.add("invalido");
        }
    }
    if (erro.status === 422 && erro.message.startsWith("Analista com ID")) {
        const alvo = form.querySelector('[data-erro="analistaId"]');
        if (alvo) {
            alvo.textContent = "Selecione um analista existente.";
            alvo.closest(".campo").classList.add("invalido");
        }
    }
}

/* ------------------------------------------------------------ carregamento */

async function carregarDados() {
    $("#tabela-incidentes").innerHTML = linhaMensagem(8, "Carregando incidentes…");
    $("#tabela-analistas").innerHTML = linhaMensagem(5, "Carregando analistas…");
    try {
        const [incidentes, analistas] = await Promise.all([api.listarIncidentes(), api.listarAnalistas()]);
        estado.incidentes = incidentes;
        estado.analistas = analistas;
        definirStatusApi(true);
        renderizarIncidentes();
        renderizarAnalistas();
        atualizarKpis();
    } catch (erro) {
        definirStatusApi(false);
        $("#tabela-incidentes").innerHTML = linhaMensagem(8, erro.message, true);
        $("#tabela-analistas").innerHTML = linhaMensagem(5, erro.message, true);
        notificar(erro.message, "erro");
    }
}

/* -------------------------------------------------------------- incidentes */

function atualizarKpis() {
    const lista = estado.incidentes;
    $("#kpi-total").textContent = lista.length;
    $("#kpi-abertos").textContent = lista.filter((i) => i.status === "ABERTO").length;
    $("#kpi-analise").textContent = lista.filter((i) => i.status === "EM_ANALISE").length;
    $("#kpi-criticos").textContent = lista.filter((i) => i.severidade === "CRITICA" && i.status !== "RESOLVIDO").length;
}

function renderizarIncidentes() {
    const busca = $("#busca").value.trim().toLowerCase();
    const status = $("#filtro-status").value;

    const lista = estado.incidentes.filter((i) =>
        (!status || i.status === status) &&
        (!busca || i.titulo.toLowerCase().includes(busca) || i.analista.nome.toLowerCase().includes(busca))
    );

    const corpo = $("#tabela-incidentes");
    if (lista.length === 0) {
        const texto = estado.incidentes.length ? "Nenhum incidente encontrado com esses filtros." : "Nenhum incidente cadastrado ainda.";
        corpo.innerHTML = linhaMensagem(8, texto);
        return;
    }

    corpo.innerHTML = lista.map((i) => `
        <tr>
            <td class="mono">#${i.id}</td>
            <td>
                <strong>${esc(i.titulo)}</strong>
                <div class="sub">${esc(i.origem || "Origem não informada")}</div>
            </td>
            <td>${CATEGORIAS[i.categoria] ?? i.categoria}</td>
            <td><span class="badge sev-${i.severidade}">${SEVERIDADES[i.severidade] ?? i.severidade}</span></td>
            <td><span class="badge st-${i.status}">${STATUS[i.status] ?? i.status}</span></td>
            <td>
                ${esc(i.analista.nome)}
                <div class="sub">${esc(i.analista.email)}</div>
            </td>
            <td class="nowrap">${formatarData(i.dataAtualizacao)}</td>
            <td class="col-acoes">
                <button class="btn btn-fantasma" data-editar="${i.id}">Editar</button>
                <button class="btn btn-fantasma-perigo" data-excluir="${i.id}">Excluir</button>
            </td>
        </tr>`).join("");
}

function preencherSelectAnalistas() {
    $("#analistaId").innerHTML = `<option value="">Selecione…</option>` +
        estado.analistas.map((a) => `<option value="${a.id}">${esc(a.nome)}</option>`).join("");
}

function atualizarDicaResolucao() {
    const resolvido = $("#status").value === "RESOLVIDO";
    $("#dica-resolucao").textContent = resolvido ? "(obrigatório para incidentes resolvidos)" : "(opcional)";
}

function abrirFormulario(incidente = null) {
    if (estado.analistas.length === 0) {
        notificar("Cadastre ao menos um analista antes de registrar incidentes.", "erro");
        return;
    }

    const form = $("#form-incidente");
    const campos = form.elements;
    form.reset();
    limparErros(form);
    preencherSelectAnalistas();

    estado.editandoId = incidente ? incidente.id : null;
    $("#titulo-dialog").textContent = incidente ? `Editar incidente #${incidente.id}` : "Novo incidente";

    if (incidente) {
        campos.titulo.value = incidente.titulo;
        campos.descricao.value = incidente.descricao;
        campos.categoria.value = incidente.categoria;
        campos.severidade.value = incidente.severidade;
        campos.status.value = incidente.status;
        campos.analistaId.value = incidente.analista.id;
        campos.origem.value = incidente.origem ?? "";
        campos.detalhesResolucao.value = incidente.detalhesResolucao ?? "";
    }

    atualizarDicaResolucao();
    $("#dialog-incidente").showModal();
    campos.titulo.focus();
}

async function salvarIncidente(evento) {
    evento.preventDefault();
    const form = evento.target;
    const campos = form.elements;
    limparErros(form);

    // Montamos o JSON exatamente como o IncidenteRequest do backend espera
    const dados = {
        titulo: campos.titulo.value.trim(),
        descricao: campos.descricao.value.trim(),
        categoria: campos.categoria.value || null,
        severidade: campos.severidade.value || null,
        status: campos.status.value || null,
        origem: campos.origem.value.trim() || null,
        detalhesResolucao: campos.detalhesResolucao.value.trim() || null,
        analistaId: campos.analistaId.value ? Number(campos.analistaId.value) : null,
    };

    const botao = $("#btn-salvar");
    botao.disabled = true;
    botao.textContent = "Salvando…";
    try {
        if (estado.editandoId) {
            await api.atualizarIncidente(estado.editandoId, dados);
            notificar("Incidente atualizado com sucesso.");
        } else {
            await api.criarIncidente(dados);
            notificar("Incidente registrado com sucesso.");
        }
        $("#dialog-incidente").close();
        await carregarDados();
    } catch (erro) {
        mostrarErros(form, erro); // o formulário continua aberto para a pessoa corrigir
    } finally {
        botao.disabled = false;
        botao.textContent = "Salvar";
    }
}

function excluirIncidente(id) {
    const incidente = estado.incidentes.find((i) => i.id === id);
    confirmar(`Excluir o incidente #${id} — "${incidente.titulo}"? Essa ação não pode ser desfeita.`, async () => {
        try {
            await api.excluirIncidente(id);
            notificar("Incidente excluído.");
            await carregarDados();
        } catch (erro) {
            notificar(erro.message, "erro");
        }
    });
}

/* --------------------------------------------------------------- analistas */

function renderizarAnalistas() {
    const corpo = $("#tabela-analistas");
    if (estado.analistas.length === 0) {
        corpo.innerHTML = linhaMensagem(5, "Nenhum analista cadastrado ainda.");
        return;
    }
    corpo.innerHTML = estado.analistas.map((a) => {
        const total = estado.incidentes.filter((i) => i.analista.id === a.id).length;
        return `
        <tr>
            <td class="mono">#${a.id}</td>
            <td><strong>${esc(a.nome)}</strong></td>
            <td>${esc(a.email)}</td>
            <td>${total}</td>
            <td class="col-acoes">
                <button class="btn btn-fantasma-perigo" data-excluir-analista="${a.id}">Excluir</button>
            </td>
        </tr>`;
    }).join("");
}

async function salvarAnalista(evento) {
    evento.preventDefault();
    const form = evento.target;
    limparErros(form);

    const dados = {
        nome: form.elements.nome.value.trim(),
        email: form.elements.email.value.trim(),
    };

    const botao = $("#btn-salvar-analista");
    botao.disabled = true;
    botao.textContent = "Cadastrando…";
    try {
        await api.criarAnalista(dados);
        notificar(`Analista ${dados.nome} cadastrado.`);
        form.reset();
        await carregarDados();
    } catch (erro) {
        mostrarErros(form, erro);
    } finally {
        botao.disabled = false;
        botao.textContent = "Cadastrar";
    }
}

function excluirAnalista(id) {
    const analista = estado.analistas.find((a) => a.id === id);
    confirmar(`Excluir o analista ${analista.nome}?`, async () => {
        try {
            await api.excluirAnalista(id);
            notificar("Analista excluído.");
            await carregarDados();
        } catch (erro) {
            notificar(erro.message, "erro"); // ex.: 422 quando ainda há incidentes vinculados
        }
    });
}

/* ------------------------------------------------------------ confirmação */

function confirmar(mensagem, acao) {
    $("#confirmar-texto").textContent = mensagem;
    estado.acaoConfirmada = acao;
    $("#dialog-confirmar").showModal();
}

/* ------------------------------------------------------------- navegação */

function trocarTela(nome) {
    document.querySelectorAll(".tab").forEach((t) => t.classList.toggle("ativa", t.dataset.view === nome));
    document.querySelectorAll(".view").forEach((v) => v.classList.toggle("oculto", v.id !== `view-${nome}`));
}

/* -------------------------------------------------------------- eventos */

function registrarEventos() {
    document.querySelectorAll(".tab").forEach((tab) =>
        tab.addEventListener("click", () => trocarTela(tab.dataset.view)));

    $("#busca").addEventListener("input", renderizarIncidentes);
    $("#filtro-status").addEventListener("change", renderizarIncidentes);
    $("#btn-novo").addEventListener("click", () => abrirFormulario());
    $("#status").addEventListener("change", atualizarDicaResolucao);
    $("#form-incidente").addEventListener("submit", salvarIncidente);
    $("#form-analista").addEventListener("submit", salvarAnalista);

    // Um único listener na tabela atende todos os botões de Editar/Excluir (delegação de eventos)
    $("#tabela-incidentes").addEventListener("click", (e) => {
        const editar = e.target.closest("[data-editar]");
        const excluir = e.target.closest("[data-excluir]");
        if (editar) abrirFormulario(estado.incidentes.find((i) => i.id === Number(editar.dataset.editar)));
        if (excluir) excluirIncidente(Number(excluir.dataset.excluir));
    });

    $("#tabela-analistas").addEventListener("click", (e) => {
        const excluir = e.target.closest("[data-excluir-analista]");
        if (excluir) excluirAnalista(Number(excluir.dataset.excluirAnalista));
    });

    $("#btn-confirmar").addEventListener("click", async () => {
        const acao = estado.acaoConfirmada;
        estado.acaoConfirmada = null;
        $("#dialog-confirmar").close();
        if (acao) await acao();
    });

    document.querySelectorAll("[data-fechar]").forEach((botao) =>
        botao.addEventListener("click", () => botao.closest("dialog").close()));
}

/* ---------------------------------------------------------------- início */

function iniciar() {
    $("#categoria").innerHTML = opcoes(CATEGORIAS, "Selecione…");
    $("#severidade").innerHTML = opcoes(SEVERIDADES, "Selecione…");
    $("#status").innerHTML = opcoes(STATUS, "Selecione…");
    $("#filtro-status").innerHTML = opcoes(STATUS, "Todos os status");
    registrarEventos();
    carregarDados();
}

iniciar();
