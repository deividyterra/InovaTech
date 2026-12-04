import { IMAGEM_PADRAO_PRATO } from "./pratos.api";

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
      throw new Error("Sessão expirada. Faça login novamente para continuar.");
    }
    if (response.status === 403) {
      throw new Error("Seu perfil não possui permissão para realizar esta ação.");
    }

    const mensagem =
      dados?.message ||
      dados?.erro ||
      (Array.isArray(dados?.errors) && dados.errors[0]?.defaultMessage) ||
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
    status: statusFront,
    statusApi: p.status,
    prato: pratoPrincipal,
    mesa: mesaFormatada,
    cliente: clienteFormatado,
    garcom: p.garcom || "Atendimento",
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

export async function consultarKanbanPedidos() {
  const [resKanban, notificacoes] = await Promise.all([
    fetch(`${BASE_PEDIDO}/kanban`, {
      method: "GET",
      headers: getAuthHeaders(),
    }),
    consultarNotificacoes().catch(() => []),
  ]);

  const colunas = await tratarResposta(resKanban);

  // Mapeia notificações de SOLICITACAO_EDICAO vinculadas a cada idPedido
  const solicitacoesMap = {};
  for (const n of notificacoes) {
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

export async function solicitarEdicaoPedido(idPedido, descricao) {
  const res = await fetch(`${BASE_PEDIDO}/${idPedido}/solicitacao-edicao`, {
    method: "POST",
    headers: getAuthHeaders(),
    body: JSON.stringify({ descricao: descricao.trim() }),
  });
  return tratarResposta(res);
}

export async function atualizarStatusItemPedido(idItem, status) {
  const res = await fetch(`${BASE_PEDIDO}/item/${idItem}/status`, {
    method: "PUT",
    headers: getAuthHeaders(),
    body: JSON.stringify({ status }),
  });
  return tratarResposta(res);
}

/**
 * Tenta criar pedido no endpoint REST padrão (/api/pedido ou /api/pedido/cadastro).
 * Se o back-end ainda não expôs a rota de criação de pedido, sinaliza `fallbackLocal: true`
 * para a interface registrar na sessão sem travar o fluxo do garçom.
 */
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

  for (const rota of [BASE_PEDIDO, `${BASE_PEDIDO}/cadastro`]) {
    try {
      const res = await fetch(rota, {
        method: "POST",
        headers: getAuthHeaders(),
        body: JSON.stringify(payload),
      });
      if (res.status === 404 || res.status === 405) continue;
      const criado = await tratarResposta(res);
      return { fallbackLocal: false, dados: criado };
    } catch (err) {
      if (err.status === 404 || err.status === 405) continue;
      throw err;
    }
  }

  return { fallbackLocal: true, dados: null };
}

/* ========================
   NOTIFICAÇÕES (/api/notificacao)
======================== */

export async function consultarNotificacoes() {
  const res = await fetch(BASE_NOTIFICACAO, {
    method: "GET",
    headers: getAuthHeaders(),
  });
  const lista = await tratarResposta(res);
  return Array.isArray(lista) ? lista : [];
}

export async function marcarNotificacaoLida(idNotificacao) {
  if (!idNotificacao) return null;
  const res = await fetch(`${BASE_NOTIFICACAO}/${idNotificacao}/lida`, {
    method: "PUT",
    headers: getAuthHeaders(),
  });
  return tratarResposta(res);
}

/* ========================
   TEMPO REAL VIA SSE (/api/evento)
======================== */

export function assinarEventosTempoReal({ onAtualizacao, onNotificacao }) {
  const controller = new AbortController();
  const token = getToken();
  if (!token) return () => {};

  (async () => {
    try {
      const res = await fetch(BASE_EVENTO, {
        method: "GET",
        headers: {
          Accept: "text/event-stream",
          Authorization: `Bearer ${token}`,
        },
        signal: controller.signal,
      });

      if (!res.ok || !res.body) return;

      const reader = res.body.getReader();
      const decoder = new TextDecoder("utf-8");
      let buffer = "";

      while (!controller.signal.aborted) {
        const { value, done } = await reader.read();
        if (done) break;

        buffer += decoder.decode(value, { stream: true });
        const blocos = buffer.split("\n\n");
        buffer = blocos.pop() || "";

        for (const bloco of blocos) {
          const linhas = bloco.split("\n");
          let evento = "message";
          let dado = "";

          for (const linha of linhas) {
            if (linha.startsWith("event:")) {
              evento = linha.slice(6).trim();
            } else if (linha.startsWith("data:")) {
              dado += linha.slice(5).trim();
            }
          }

          if (evento === "notificacao" && onNotificacao) {
            try {
              onNotificacao(JSON.parse(dado));
            } catch {
              onNotificacao(dado);
            }
          }
          if (onAtualizacao) {
            onAtualizacao(evento, dado);
          }
        }
      }
    } catch {
      // Conexão encerrada ao desmontar componente ou queda temporária
    }
  })();

  return () => controller.abort();
}