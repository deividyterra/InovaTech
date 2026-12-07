import { IMAGEM_PADRAO_PRATO } from "./pratos.api";
import { encerrarSessaoLocal } from "./sessao";

const BASE_PEDIDO = "/api/pedido";
const BASE_NOTIFICACAO = "/api/notificacao";
const BASE_EVENTO = "/api/evento";
const FOTOS_STORAGE_KEY = "padrebueno_pratos_fotos";

function getToken() {
  return localStorage.getItem("token") || "";
}

function getAuthHeaders() {
  const token = getToken();
  return {
    "Content-Type": "application/json",
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
  };
}

async function fetchComTimeout(url, options = {}, timeoutMs = 8000) {
  const controller = new AbortController();
  const id = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(url, { ...options, signal: controller.signal });
  } catch (err) {
    if (err.name === "AbortError") {
      throw new Error("Tempo esgotado ao conectar com o servidor (porta 8080).");
    }
    throw err;
  } finally {
    clearTimeout(id);
  }
}

async function tratarResposta(response) {
  if (response.status === 204) return null;

  const texto = await response.text();
  let dados = null;
  try {
    dados = texto ? JSON.parse(texto) : null;
  } catch {
    dados = texto;
  }

  if (!response.ok) {
    if (response.status === 401) {
      // A sessão fica na memória do backend: expira por inatividade e some quando a API reinicia,
      // mesmo com o JWT ainda dentro da validade. Sem isso, as telas ficavam vazias sem aviso.
      encerrarSessaoLocal();
      if (window.location.pathname !== "/login") {
        window.location.assign("/login");
      }
      const erro = new Error("Sessão expirada. Faça login novamente para continuar.");
      erro.status = 401;
      throw erro;
    }
    if (response.status === 403) {
      throw new Error("Seu perfil não possui permissão para realizar esta ação.");
    }

    const mensagem =
      // Erros de validação por campo vêm primeiro: o "message" do Spring é genérico
      // ("Validation failed for object=...") e esconde o motivo real.
      (Array.isArray(dados?.errors) &&
        [...new Set(dados.errors.map((e) => e?.defaultMessage).filter(Boolean))].join(" · ")) ||
      dados?.message ||
      dados?.erro ||
      `Erro ${response.status} ao comunicar com o servidor.`;
    const erro = new Error(mensagem);
    erro.status = response.status;
    throw erro;
  }

  return dados;
}

/* ========================
   AUXILIARES DE NORMALIZAÇÃO
======================== */

function buscarImagemPorNomePrato(nomePrato) {
  try {
    const fotos = JSON.parse(localStorage.getItem(FOTOS_STORAGE_KEY) || "{}");
    const valores = Object.values(fotos);
    if (valores.length > 0 && nomePrato) {
      return IMAGEM_PADRAO_PRATO;
    }
  } catch {
    // ignora
  }
  return IMAGEM_PADRAO_PRATO;
}

function formatarHora(isoString) {
  if (!isoString) return "—";
  const data = new Date(isoString);
  if (Number.isNaN(data.getTime())) return "—";
  return data.toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });
}

function formatarTempoEspera(segundos, status) {
  const totalSeg = Math.max(0, Number(segundos || 0));
  const min = Math.floor(totalSeg / 60);
  const seg = totalSeg % 60;

  if (status === "AGUARDANDO_CONFIRMACAO") {
    const restante = Math.max(0, 120 - totalSeg);
    const rMin = String(Math.floor(restante / 60)).padStart(2, "0");
    const rSeg = String(restante % 60).padStart(2, "0");
    return restante > 0 ? `Confirma em ${rMin}:${rSeg}` : "Encaminhando à cozinha";
  }
  if (status === "EM_PREPARO") {
    return min > 0 ? `${min} min de preparo` : `${seg}s de preparo`;
  }
  if (status === "PRONTO") {
    return min > 0 ? `Pronto há ${min} min` : "Pronto agora";
  }
  if (status === "ENTREGUE") {
    return "Aguardando pagamento";
  }
  return "Pagamento confirmado";
}

const MAPA_STATUS_KANBAN_FRONT = {
  AGUARDANDO_CONFIRMACAO: "A_CONFIRMAR",
  EM_PREPARO: "EM_PREPARO",
  PRONTO: "PRONTO",
  ENTREGUE: "ENTREGUE",
  ENCERRADO: "ENCERRADO",
};

function normalizarPedidoKanban(p, solicitacoesMap = {}) {
  const itens = Array.isArray(p.itens) ? p.itens : [];
  const pratoPrincipal =
    itens.length > 0
      ? itens
          .map((i) => (i.quantidade > 1 ? `${i.quantidade}x ${i.prato}` : i.prato))
          .join(" + ")
      : "Pedido sem itens";

  const chefs = [...new Set(itens.map((i) => i.chef).filter(Boolean))];
  const cozinheiro = chefs.join(", ");
  const mesaFormatada = p.numeroMesa
    ? `Mesa ${String(p.numeroMesa).padStart(2, "0")}`
    : p.nomeComanda || "Balcão";
  const clienteFormatado = p.nomeComanda || (p.numeroMesa ? `Mesa ${p.numeroMesa}` : "Cliente");

  const statusFront = MAPA_STATUS_KANBAN_FRONT[p.status] || p.status;
  const solicitacao = solicitacoesMap[String(p.id)] || null;

  return {
    id: String(p.id),
    idNumerico: p.id,
    nomeComanda: p.nomeComanda || "",
    status: statusFront,
    statusApi: p.status,
    prato: pratoPrincipal,
    mesa: mesaFormatada,
    cliente: clienteFormatado,
    garcom: p.garcom || "Atendimento",
    idGarcom: p.idGarcom ?? null,
    gestorResponsavel: p.gestorResponsavel || "Não atribuído",
    cozinheiro,
    statusTempo: formatarTempoEspera(p.tempoEsperaSegundos, p.status),
    tempoEsperaSegundos: Number(p.tempoEsperaSegundos || 0),
    criadoEm: formatarHora(p.criadoEm),
    criadoEmIso: p.criadoEm,
    imagem: buscarImagemPorNomePrato(pratoPrincipal),
    itens,
    notaColuna:
      statusFront === "PRONTO"
        ? `${(p.garcom || "Garçom").split(" ")[0]} avisado automaticamente`
        : statusFront === "ENTREGUE"
        ? "Disponível no caixa para conferência e pagamento."
        : statusFront === "ENCERRADO"
        ? "Somente leitura. Não permite exclusão."
        : null,
    solicitacao,
  };
}

/* ========================
   ENDPOINTS DE PEDIDO (/api/pedido)
======================== */

function normalizarSolicitacao(s, notificacoes = []) {
  const notificacao = notificacoes.find(
    (n) => n.tipo === "SOLICITACAO_EDICAO" && Number(n.idPedido) === Number(s.idPedido)
  );
  const isExclusao = s.tipo === "EXCLUSAO";
  return {
    id: s.id,
    notificacaoId: notificacao?.id ?? null,
    tipo: isExclusao ? "EXCLUSAO" : "EDICAO",
    autor: s.garcom || "Garçom",
    tempo: formatarHora(s.criadaEm),
    solicitadoEm: formatarHora(s.criadaEm),
    descricao: s.descricao,
    aviso: isExclusao ? "O pedido não poderá ser desfeito." : undefined,
    // Alteração estruturada pedida pelo garçom: o gestor aplica com um clique ao aceitar.
    pratoAtual: s.pratoAtual || null,
    pratoNovo: s.pratoNovo || null,
    nomeComandaAtual: s.nomeComandaAtual || null,
    nomeComandaNova: s.nomeComandaNova || null,
    aplicavel: !isExclusao && Boolean(s.idPratoNovo || s.nomeComandaNova),
  };
}

/**
 * Consulta o quadro Kanban.
 * Com `incluirSolicitacoes` (perfil Gestor de pedidos), as solicitações pendentes vêm de
 * /pedido/solicitacoes, que traz o id necessário para recusar; sem ele, são deduzidas das notificações.
 */
export async function consultarKanbanPedidos({ incluirSolicitacoes = false } = {}) {
  const [resKanban, notificacoes, solicitacoes] = await Promise.all([
    fetchComTimeout(`${BASE_PEDIDO}/kanban`, {
      method: "GET",
      headers: getAuthHeaders(),
    }),
    consultarNotificacoes().catch(() => []),
    incluirSolicitacoes
      ? consultarSolicitacoesPendentes().catch(() => null)
      : Promise.resolve(null),
  ]);

  const colunas = await tratarResposta(resKanban);

  const solicitacoesMap = {};
  if (Array.isArray(solicitacoes)) {
    for (const s of solicitacoes) {
      const chave = String(s.idPedido);
      // Se houver edição e exclusão pendentes no mesmo pedido, a exclusão tem prioridade na revisão.
      if (solicitacoesMap[chave]?.tipo === "EXCLUSAO") continue;
      solicitacoesMap[chave] = normalizarSolicitacao(s, notificacoes);
    }
  }

  for (const n of Array.isArray(solicitacoes) ? [] : notificacoes) {
    if (n.tipo === "SOLICITACAO_EDICAO" && n.idPedido && !n.lida) {
      const isExclusao = /exclu/i.test(n.mensagem || "");
      solicitacoesMap[String(n.idPedido)] = {
        notificacaoId: n.id,
        tipo: isExclusao ? "EXCLUSAO" : "EDICAO",
        autor: "Garçom",
        tempo: formatarHora(n.criadaEm),
        solicitadoEm: formatarHora(n.criadaEm),
        descricao: n.mensagem,
        aviso: isExclusao ? "O pedido não poderá ser desfeito." : undefined,
      };
    }
  }

  const todosPedidos = [];
  if (Array.isArray(colunas)) {
    for (const col of colunas) {
      const listaCol = Array.isArray(col.pedidos) ? col.pedidos : [];
      for (const ped of listaCol) {
        todosPedidos.push(normalizarPedidoKanban(ped, solicitacoesMap));
      }
    }
  }

  return todosPedidos;
}

/**
 * Solicita a edição do pedido. Além da descrição, o garçom pode pedir uma alteração que o gestor
 * aplica com um clique ao aceitar: trocar o prato de um item ({ idItem, idPratoNovo }) e/ou
 * o nome do cliente ({ nomeComandaNova }).
 */
export async function solicitarEdicaoPedido(idPedido, descricao, alteracao = {}) {
  const res = await fetchComTimeout(`${BASE_PEDIDO}/${idPedido}/solicitacao-edicao`, {
    method: "POST",
    headers: getAuthHeaders(),
    body: JSON.stringify({
      descricao: descricao.trim(),
      idItem: alteracao.idItem ? Number(alteracao.idItem) : null,
      idPratoNovo: alteracao.idPratoNovo ? Number(alteracao.idPratoNovo) : null,
      nomeComandaNova: alteracao.nomeComandaNova?.trim() || null,
    }),
  });
  return tratarResposta(res);
}

/** O gestor aceita a solicitação e a troca de prato e/ou de nome pedida pelo garçom é aplicada. */
export async function aceitarSolicitacaoPedido(idSolicitacao) {
  const res = await fetchComTimeout(`${BASE_PEDIDO}/solicitacao/${idSolicitacao}/aceite`, {
    method: "PUT",
    headers: getAuthHeaders(),
  });
  return tratarResposta(res);
}

export async function atualizarStatusItemPedido(idItem, status) {
  const res = await fetchComTimeout(`${BASE_PEDIDO}/item/${idItem}/status`, {
    method: "PUT",
    headers: getAuthHeaders(),
    body: JSON.stringify({ status }),
  });
  return tratarResposta(res);
}

export async function criarPedidoGarcom({ numeroMesa, nomeComanda, itens }) {
  const payload = {
    numeroMesa: numeroMesa ? Number(numeroMesa) : null,
    nomeComanda: nomeComanda?.trim() || null,
    itens: itens.map((i) => ({
      idPrato: Number(i.idPrato),
      quantidade: Number(i.quantidade || 1),
      observacao: i.observacao?.trim() || null,
    })),
  };

  const res = await fetchComTimeout(BASE_PEDIDO, {
    method: "POST",
    headers: getAuthHeaders(),
    body: JSON.stringify(payload),
  });

  const criado = await tratarResposta(res);
  return { fallbackLocal: false, dados: criado };
}

/* ========================
   SOLICITAÇÕES DO GARÇOM E RESPOSTA DO GESTOR
======================== */

export async function solicitarExclusaoPedido(idPedido, descricao) {
  const res = await fetchComTimeout(`${BASE_PEDIDO}/${idPedido}/solicitacao-exclusao`, {
    method: "POST",
    headers: getAuthHeaders(),
    body: JSON.stringify({ descricao: descricao.trim() }),
  });
  return tratarResposta(res);
}

export async function consultarSolicitacoesPendentes() {
  const res = await fetchComTimeout(`${BASE_PEDIDO}/solicitacoes`, {
    method: "GET",
    headers: getAuthHeaders(),
  });
  const lista = await tratarResposta(res);
  return Array.isArray(lista) ? lista : [];
}

export async function recusarSolicitacaoPedido(idSolicitacao) {
  const res = await fetchComTimeout(`${BASE_PEDIDO}/solicitacao/${idSolicitacao}/recusa`, {
    method: "PUT",
    headers: getAuthHeaders(),
  });
  return tratarResposta(res);
}

/* ========================
   GESTÃO DO PEDIDO (GESTOR DE PEDIDOS)
======================== */

/**
 * Substitui os itens do pedido. Itens existentes vão com `id` (só quantidade e observação
 * podem mudar, e apenas enquanto estiverem na fila); itens novos vão sem `id` e com `idPrato`.
 * Itens ausentes da lista são removidos.
 */
export async function editarPedido(idPedido, itens, { nomeComanda } = {}) {
  const payload = {
    itens: itens.map((i) => ({
      id: i.id ?? null,
      idPrato: i.id ? null : Number(i.idPrato),
      quantidade: Number(i.quantidade || 1),
      observacao: i.observacao?.trim() || null,
    })),
    // Vazio ou ausente mantém o nome atual do cliente.
    nomeComanda: nomeComanda?.trim() || null,
  };
  const res = await fetchComTimeout(`${BASE_PEDIDO}/${idPedido}`, {
    method: "PUT",
    headers: getAuthHeaders(),
    body: JSON.stringify(payload),
  });
  return tratarResposta(res);
}

export async function excluirPedido(idPedido) {
  const res = await fetchComTimeout(`${BASE_PEDIDO}/${idPedido}`, {
    method: "DELETE",
    headers: getAuthHeaders(),
  });
  return tratarResposta(res);
}

export async function consultarChefs() {
  const res = await fetchComTimeout(`${BASE_PEDIDO}/chefs`, {
    method: "GET",
    headers: getAuthHeaders(),
  });
  const lista = await tratarResposta(res);
  return Array.isArray(lista) ? lista : [];
}

export async function alocarChefItemPedido(idItem, idChef) {
  const res = await fetchComTimeout(`${BASE_PEDIDO}/item/${idItem}/chef`, {
    method: "PUT",
    headers: getAuthHeaders(),
    body: JSON.stringify({ idChef: Number(idChef) }),
  });
  return tratarResposta(res);
}

/* ========================
   ENTREGA (GARÇOM) E PAGAMENTO (CAIXA)
======================== */

export async function registrarEntregaPedido(idPedido) {
  const res = await fetchComTimeout(`${BASE_PEDIDO}/${idPedido}/entrega`, {
    method: "PUT",
    headers: getAuthHeaders(),
  });
  return tratarResposta(res);
}

function montarFiltroEntregues({ mesa, comanda } = {}) {
  const params = new URLSearchParams();
  if (mesa) params.set("mesa", String(mesa));
  if (comanda?.trim()) params.set("comanda", comanda.trim());
  const query = params.toString();
  return query ? `?${query}` : "";
}

export async function consultarPedidosEntregues(filtro) {
  const res = await fetchComTimeout(`${BASE_PEDIDO}/entregues${montarFiltroEntregues(filtro)}`, {
    method: "GET",
    headers: getAuthHeaders(),
  });
  const lista = await tratarResposta(res);
  return Array.isArray(lista) ? lista : [];
}

export async function consultarTotalEntregues(filtro) {
  const res = await fetchComTimeout(
    `${BASE_PEDIDO}/entregues/total${montarFiltroEntregues(filtro)}`,
    { method: "GET", headers: getAuthHeaders() }
  );
  return tratarResposta(res);
}

export async function registrarPagamentoPedido(idPedido) {
  const res = await fetchComTimeout(`${BASE_PEDIDO}/${idPedido}/pagamento`, {
    method: "POST",
    headers: getAuthHeaders(),
  });
  return tratarResposta(res);
}

/* ========================
   NOTIFICAÇÕES (/api/notificacao)
======================== */

export async function consultarNotificacoes() {
  const res = await fetchComTimeout(BASE_NOTIFICACAO, {
    method: "GET",
    headers: getAuthHeaders(),
  });
  const lista = await tratarResposta(res);
  return Array.isArray(lista) ? lista : [];
}

export async function marcarNotificacaoLida(idNotificacao) {
  if (!idNotificacao) return null;
  const res = await fetchComTimeout(`${BASE_NOTIFICACAO}/${idNotificacao}/lida`, {
    method: "PUT",
    headers: getAuthHeaders(),
  });
  return tratarResposta(res);
}

/* ========================
   TEMPO REAL VIA SSE (/api/evento)
======================== */

export function assinarEventosTempoReal({ onAtualizacao, onNotificacao }) {
  return () => {};
}