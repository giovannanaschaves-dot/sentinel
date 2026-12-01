# Sentinel — Security Incident Management

Sistema cliente-servidor para registrar, classificar e acompanhar **incidentes de segurança da informação**.
O backend é uma **API REST** em Spring Boot com persistência relacional (duas entidades ligadas por chave estrangeira), e o frontend é uma **interface web** em HTML, CSS e JavaScript puro que consome a API exclusivamente via HTTP.

> Trabalho Prático 2 — API REST Relacional e Interface Gráfica (GUI). Continuação do Trabalho 1, que entregou o CRUD de incidentes.

---

## Sumário

- [Tecnologias](#tecnologias)
- [Estrutura do repositório](#estrutura-do-repositório)
- [Como executar](#como-executar)
- [Modelo de dados](#modelo-de-dados)
- [Regras de negócio](#regras-de-negócio)
- [Rotas da API](#rotas-da-api)
- [Exemplos de JSON](#exemplos-de-json)
- [Tratamento de erros](#tratamento-de-erros)
- [Interface gráfica](#interface-gráfica)
- [Testes](#testes)
- [Arquitetura](#arquitetura)

---

## Tecnologias

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 17+ |
| Framework | Spring Boot 3.5 (Spring Web, Spring Data JPA, Validation) |
| ORM | Hibernate |
| Banco de dados | H2 (em memória) |
| Build | Maven (Maven Wrapper incluso) |
| Frontend | HTML5, CSS3 e Vanilla JavaScript (Fetch API) |
| Testes | JUnit 5 + MockMvc, REST Client / Postman |

---

## Estrutura do repositório

```
.
├── backend/                         API REST (Spring Boot)
│   ├── src/main/java/com/querytel/sentinel/
│   │   ├── config/                  CORS
│   │   ├── controller/              Endpoints REST
│   │   ├── dto/                     Objetos de entrada e saída (records)
│   │   ├── exception/               Exceções e tratamento global de erros
│   │   ├── model/                   Entidades JPA e enums
│   │   ├── repository/              Interfaces JpaRepository
│   │   └── service/                 Regras de negócio
│   ├── src/main/resources/
│   │   ├── application.properties
│   │   └── data.sql                 Dados iniciais (analistas e incidentes)
│   ├── src/test/                    Testes de integração
│   ├── requests.http                Requisições prontas para teste manual
│   └── pom.xml
└── frontend/                        Interface gráfica web
    ├── index.html
    ├── css/style.css
    └── js/
        ├── api.js                   Comunicação com a API (fetch)
        └── app.js                   Telas, formulários e mensagens
```

---

## Como executar

### Pré-requisitos

- **Java 17 ou superior** (confira com `java -version`)
- **VS Code** com a extensão **Live Server** (ou qualquer servidor HTTP estático)

O Maven não precisa estar instalado, porque o projeto inclui o Maven Wrapper.

### 1. Subir a API

```bash
cd backend

# Windows
.\mvnw.cmd spring-boot:run

# Linux / macOS
./mvnw spring-boot:run
```

A API fica disponível em **http://localhost:8080/api**.
Ao iniciar, o Hibernate cria as tabelas automaticamente e o arquivo `data.sql` cadastra 3 analistas e 3 incidentes de exemplo.

> O banco H2 é em memória: os dados voltam ao estado inicial sempre que a aplicação reinicia.

Console do banco: **http://localhost:8080/h2-console**
(JDBC URL `jdbc:h2:mem:sentineldb`, usuário `sa`, senha vazia)

### 2. Abrir a interface gráfica

Com a API rodando:

1. Abra a pasta do projeto no VS Code.
2. Clique com o botão direito em `frontend/index.html` e escolha **Open with Live Server**.
3. O navegador abre em `http://127.0.0.1:5500/frontend/index.html`.

> Não abra o `index.html` com duplo clique (`file://`). O navegador bloqueia as chamadas à API por CORS. A API libera apenas origens `http://localhost:*` e `http://127.0.0.1:*`.

### 3. Rodar os testes automatizados

```bash
cd backend
.\mvnw.cmd clean verify      # Windows
./mvnw clean verify          # Linux / macOS
```

---

## Modelo de dados

### Relacionamento

**1 Analista é responsável por N Incidentes.** Cada incidente pertence obrigatoriamente a um analista.

```mermaid
erDiagram
    ANALISTA ||--o{ INCIDENTE : "é responsável por"
    ANALISTA {
        BIGINT id PK
        VARCHAR nome
        VARCHAR email UK
    }
    INCIDENTE {
        BIGINT id PK
        VARCHAR titulo
        VARCHAR descricao
        VARCHAR categoria
        VARCHAR severidade
        VARCHAR status
        VARCHAR origem
        TEXT detalhes_resolucao
        BIGINT analista_id FK
        TIMESTAMP data_registro
        TIMESTAMP data_atualizacao
    }
```

No código, o lado "muitos" é mapeado na entidade `Incidente`:

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(
        name = "analista_id",
        nullable = false,
        foreignKey = @ForeignKey(name = "fk_incidente_analista")
)
private Analista analista;
```

O relacionamento é **unidirecional**: o `Analista` não guarda a lista de incidentes. Isso evita recursão infinita na serialização do JSON. Para a listagem trazer o analista junto sem consultas extras, o `IncidenteRepository` usa `@EntityGraph(attributePaths = "analista")`, que gera um único `SELECT ... JOIN analista`.

### Entidade `Analista` (secundária)

| Campo | Tipo | Regra |
|---|---|---|
| `id` | Long | Gerado automaticamente |
| `nome` | String | Obrigatório; até 100 caracteres |
| `email` | String | Obrigatório; formato válido; único (sem diferenciar maiúsculas) |

### Entidade `Incidente` (principal)

| Campo | Tipo | Regra |
|---|---|---|
| `id` | Long | Gerado automaticamente |
| `titulo` | String | Obrigatório; de 5 a 120 caracteres |
| `descricao` | String | Obrigatória; até 1.000 caracteres |
| `categoria` | Enum | Obrigatória |
| `severidade` | Enum | Obrigatória |
| `status` | Enum | Obrigatório |
| `origem` | String | Opcional |
| `detalhesResolucao` | String | Obrigatório quando o status é `RESOLVIDO` |
| `analista` | Analista (FK) | Obrigatório; enviado como `analistaId` |
| `dataRegistro` | LocalDateTime | Automática; nunca muda |
| `dataAtualizacao` | LocalDateTime | Automática; muda a cada alteração |

### Valores permitidos (enums, gravados como texto)

| Enum | Valores |
|---|---|
| Categoria | `ACESSO_NAO_AUTORIZADO`, `VAZAMENTO_DE_DADOS`, `MALWARE`, `INDISPONIBILIDADE`, `ATIVIDADE_SUSPEITA`, `OUTRO` |
| Severidade | `BAIXA`, `MEDIA`, `ALTA`, `CRITICA` |
| Status | `ABERTO`, `EM_ANALISE`, `RESOLVIDO` |

---

## Regras de negócio

| Código | Regra | Resposta em caso de violação |
|---|---|---|
| RN01 | Todo incidente deve ter título, descrição, categoria, severidade, status e analista | 400 |
| RN02 | O título deve ter entre 5 e 120 caracteres | 400 |
| RN03 | A descrição deve ter no máximo 1.000 caracteres | 400 |
| RN04–06 | Categoria, severidade e status devem pertencer aos valores permitidos | 400 |
| RN07 | Um incidente `RESOLVIDO` deve ter detalhes da resolução | 422 |
| RN08 | ID e datas automáticas não podem ser alterados pelo cliente | Ignorados |
| RN09 | Toda atualização modifica `dataAtualizacao` | — |
| RN10 | Operações sobre IDs inexistentes retornam 404 | 404 |
| RN11 | O analista informado no incidente deve existir | 422 |
| RN12 | Não pode haver dois analistas com o mesmo e-mail | 422 |
| RN13 | Um analista com incidentes vinculados não pode ser excluído (integridade referencial) | 422 |

---

## Rotas da API

URL base: `http://localhost:8080/api`

### Incidentes (CRUD completo)

| Método | Rota | Descrição | Sucesso |
|---|---|---|---|
| GET | `/incidentes` | Lista todos os incidentes, com o analista aninhado | 200 |
| GET | `/incidentes/{id}` | Consulta um incidente | 200 |
| POST | `/incidentes` | Cadastra um incidente | 201 + header `Location` |
| PUT | `/incidentes/{id}` | Atualiza todos os campos | 200 |
| PATCH | `/incidentes/{id}` | Atualiza apenas os campos enviados | 200 |
| DELETE | `/incidentes/{id}` | Exclui um incidente | 204 |

### Analistas

| Método | Rota | Descrição | Sucesso |
|---|---|---|---|
| GET | `/analistas` | Lista os analistas (ordem alfabética) | 200 |
| GET | `/analistas/{id}` | Consulta um analista | 200 |
| POST | `/analistas` | Cadastra um analista | 201 + header `Location` |
| DELETE | `/analistas/{id}` | Exclui um analista sem incidentes vinculados | 204 |

Todas as rotas estão prontas para teste no arquivo [`backend/requests.http`](backend/requests.http), que funciona com a extensão REST Client do VS Code. Os mesmos exemplos podem ser usados no Postman ou no Insomnia.

---

## Exemplos de JSON

### Cadastrar analista: `POST /api/analistas`

Requisição:

```json
{
  "nome": "Diego Rocha",
  "email": "diego.rocha@sentinel.com"
}
```

Resposta `201 Created`:

```json
{
  "id": 4,
  "nome": "Diego Rocha",
  "email": "diego.rocha@sentinel.com"
}
```

### Cadastrar incidente: `POST /api/incidentes`

O relacionamento é informado apenas pelo ID do analista:

```json
{
  "titulo": "Acesso suspeito",
  "descricao": "Tentativas de acesso fora do horário comercial.",
  "categoria": "ACESSO_NAO_AUTORIZADO",
  "severidade": "ALTA",
  "status": "ABERTO",
  "origem": "Monitoramento",
  "analistaId": 2
}
```

Resposta `201 Created`, com os dados do analista vindos da tabela relacionada:

```json
{
  "id": 4,
  "titulo": "Acesso suspeito",
  "descricao": "Tentativas de acesso fora do horário comercial.",
  "categoria": "ACESSO_NAO_AUTORIZADO",
  "severidade": "ALTA",
  "status": "ABERTO",
  "origem": "Monitoramento",
  "detalhesResolucao": null,
  "analista": {
    "id": 2,
    "nome": "Bruno Lima",
    "email": "bruno.lima@sentinel.com"
  },
  "dataRegistro": "2026-12-01T16:08:12.481203",
  "dataAtualizacao": "2026-12-01T16:08:12.481203"
}
```

### Listar incidentes: `GET /api/incidentes`

```json
[
  {
    "id": 1,
    "titulo": "Login fora do horário",
    "descricao": "Tentativas de acesso ao ERP às 3h da manhã com credenciais válidas.",
    "categoria": "ACESSO_NAO_AUTORIZADO",
    "severidade": "ALTA",
    "status": "EM_ANALISE",
    "origem": "SIEM",
    "detalhesResolucao": null,
    "analista": {
      "id": 1,
      "nome": "Ana Souza",
      "email": "ana.souza@sentinel.com"
    },
    "dataRegistro": "2026-12-01T16:05:40.112000",
    "dataAtualizacao": "2026-12-01T16:05:40.112000"
  }
]
```

### Atualizar parcialmente: `PATCH /api/incidentes/1`

Resolve o incidente e troca o analista responsável:

```json
{
  "status": "RESOLVIDO",
  "detalhesResolucao": "Senha redefinida e sessão encerrada.",
  "analistaId": 3
}
```

---

## Tratamento de erros

Todos os erros seguem o mesmo formato, produzido pelo `ApiExceptionHandler` (`@RestControllerAdvice`):

```json
{
  "timestamp": "2026-12-01T16:10:03.551",
  "status": 400,
  "erro": "Bad Request",
  "mensagem": "Um ou mais campos são inválidos.",
  "caminho": "/api/incidentes",
  "campos": {
    "titulo": "O título deve ter entre 5 e 120 caracteres.",
    "analistaId": "O analista responsável é obrigatório."
  }
}
```

| Código | Quando ocorre |
|---|---|
| **400 Bad Request** | Falha de validação (`@NotBlank`, `@NotNull`, `@Size`, `@Email`), JSON malformado ou valor de enum inexistente |
| **404 Not Found** | Incidente ou analista com o ID informado não existe |
| **409 Conflict** | Violação de restrição de integridade no banco |
| **422 Unprocessable Entity** | Regra de negócio violada: incidente resolvido sem detalhes, analista inexistente, e-mail duplicado ou exclusão de analista com incidentes |

Exemplo `422` ao tentar excluir um analista com incidentes:

```json
{
  "timestamp": "2026-12-01T16:12:47.090",
  "status": 422,
  "erro": "Unprocessable Entity",
  "mensagem": "Não é possível excluir o analista: existem incidentes vinculados a ele.",
  "caminho": "/api/analistas/1",
  "campos": {}
}
```

---

## Interface gráfica

A GUI se comunica com o backend **exclusivamente por requisições HTTP** (Fetch API). Toda a comunicação está concentrada em `frontend/js/api.js`.

**Tela de Incidentes**
- Indicadores: total, abertos, em análise e críticos não resolvidos.
- Tabela com colunas das duas tabelas unidas (dados do incidente, mais o nome e o e-mail do analista).
- Busca por título ou analista e filtro por status.
- Botões **Editar** e **Excluir** em cada linha; a exclusão pede confirmação.

**Formulário de cadastro e edição**
- Campos de texto para título, descrição, origem e detalhes da resolução.
- `<select>` para categoria, severidade e status.
- `<select>` de **Analista responsável**, carregado de `GET /api/analistas` (componente de seleção da chave estrangeira).

**Tela de Analistas**
- Formulário de cadastro e tabela com a quantidade de incidentes de cada analista.
- Exclusão bloqueada pelo backend quando o analista possui incidentes.

**Tratamento de erros na interface**
- A validação fica a cargo do backend: os formulários usam `novalidate` e exibem as mensagens que a API devolve.
- Erros `400` aparecem em vermelho abaixo de cada campo inválido, com um aviso geral no topo do formulário.
- Erros `404` e `422` aparecem como mensagem no formulário ou como notificação no canto da tela.
- Se a API estiver desligada, o selo do topo muda para **API offline** e a tela informa que não foi possível conectar, sem travar.
- Os botões ficam desabilitados ("Salvando…") durante a requisição, o que evita envios duplicados.

---

## Testes

Os testes de integração (`@SpringBootTest` + `MockMvc`) cobrem 15 cenários, entre eles:

- O ciclo CRUD completo do incidente, incluindo a troca de analista via PUT e PATCH.
- A presença do objeto `analista` aninhado no JSON da listagem e da consulta.
- As validações `400`, com os erros identificados por campo.
- Analista inexistente (`422`), e-mail duplicado (`422`) e incidente resolvido sem detalhes (`422`).
- O bloqueio da exclusão de um analista com incidentes vinculados.
- Os retornos `404` para IDs inexistentes.
- O mapeamento de exatamente duas entidades JPA.

```bash
cd backend
.\mvnw.cmd clean verify
```

---

## Arquitetura

```
Navegador (frontend/)  ──HTTP/JSON──►  Controller  ──►  Service  ──►  Repository  ──►  H2
                                       (REST)          (regras)      (JPA)
                                          ▲
                                   DTOs de entrada e saída
                                   ApiExceptionHandler (erros padronizados)
```

- **Controller**: recebe as requisições, aciona a validação com `@Valid` e devolve os códigos HTTP.
- **Service**: aplica as regras de negócio e controla as transações (`@Transactional`).
- **Repository**: acesso a dados via `JpaRepository`, com `@EntityGraph` para o JOIN.
- **Model**: entidades JPA `Incidente` e `Analista` e os enums.
- **DTO**: separa o contrato da API das entidades, o que evita expor a estrutura interna e problemas de serialização.
- **Frontend**: `api.js` (acesso à API) separado de `app.js` (apresentação).
