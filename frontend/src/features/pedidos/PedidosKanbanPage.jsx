import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  alocarChefItemPedido,
  assinarEventosTempoReal,
  atualizarStatusItemPedido,
  consultarChefs,
  consultarKanbanPedidos,
  consultarPedidosEntregues,
  editarPedido,
  excluirPedido,
  aceitarSolicitacaoPedido,
  recusarSolicitacaoPedido,
  registrarPagamentoPedido,
} from "../../services/pedidos.api";
import { encerrarSessaoLocal, obterSessaoAtual } from "../../services/sessao";
import { listarPratosCardapio } from "../../services/pratos.api";
import "./PedidosKanbanPage.css";

/* ========================
   CONSTANTES
======================== */

const PERFIS_PERMITIDOS = ["ADMINISTRADOR", "GESTOR_PEDIDOS", "CAIXA"];

const LABEL_STATUS_ITEM = {
  NA_FILA: "Na fila",
  EM_PREPARO: "Em preparo",
  PRONTO: "Pronto",
};

function formatarMoeda(valor) {
  return Number(valor || 0).toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

const MENU_BASE = [
  { label: "Pedidos", icon: "pedidos", rota: "/pedidos", ativo: true },
  { label: "Cardápio", icon: "cardapio", rota: "/cardapio" },
  { label: "Visão geral", icon: "visao", rota: "/visao-geral", apenasAdmin: true },
  { label: "Estoque", icon: "estoque", rota: "/estoque", apenasAdmin: true },
  { label: "Usuários", icon: "usuarios", rota: "/usuarios", apenasAdmin: true },
];

const COLUNAS = [
  { key: "A_CONFIRMAR", titulo: "A confirmar", tema: "yellow" },
  { key: "EM_PREPARO", titulo: "Em preparo", tema: "blue", destaque: true },
  { key: "PRONTO", titulo: "Pronto", tema: "green" },
  { key: "ENTREGUE", titulo: "Entregue", tema: "purple" },
  { key: "ENCERRADO", titulo: "Encerrado", tema: "gray" },
];

/* ========================
   AUXILIARES
======================== */

function Icon({ name }) {
  const paths = {
    pedidos: <path d="M4 5h4v14H4zM10 5h4v9h-4zM16 5h4v6h-4z" />,
    cardapio: <path d="M7 3v8M5 3v5a2 2 0 0 0 4 0V3M7 11v10M17 3c-2 2-3 5-3 8h3v10" />,
    visao: <path d="M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z" />,
    estoque: <path d="M12 3l8 4v10l-8 4-8-4V7zM4 7l8 4 8-4M12 11v10" />,
    usuarios: (
      <>
        <circle cx="9" cy="8" r="3.5" />
        <path d="M2.5 20c0-3.5 3-6 6.5-6s6.5 2.5 6.5 6M16 4.5a3.5 3.5 0 0 1 0 7M18 14c2 .8 3.5 2.8 3.5 6" />
      </>
    ),
  };

  return (
    <svg
      className="sidebar__icon"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      {paths[name]}
    </svg>
  );
}

/* ========================
   COMPONENTE PRINCIPAL
======================== */

export default function PedidosKanbanPage() {
  const navigate = useNavigate();

  const sessao = useMemo(() => obterSessaoAtual(), []);
  const usuario = useMemo(
    () =>
      sessao || {
        nome: "",
        perfil: "",
        cargoLabel: "",
        rotaInicial: "/login",
      },
    [sessao]
  );
  const temAcesso = Boolean(sessao) && PERFIS_PERMITIDOS.includes(usuario.perfil);
  // No back-end, editar, excluir, alocar chef e responder solicitações são exclusivos do Gestor de pedidos,
  // e o pagamento é exclusivo do Caixa. O Administrador acompanha o quadro em modo leitura.
  const ehGestor = usuario.perfil === "GESTOR_PEDIDOS";
  const ehCaixa = usuario.perfil === "CAIXA";
  // Alocar chef e marcar o pedido como pronto também são permitidos ao Administrador.
  const podeConduzirPreparo = ehGestor || usuario.perfil === "ADMINISTRADOR";

  const [pedidos, setPedidos] = useState([]);
  const [pratosDisponiveis, setPratosDisponiveis] = useState([]);
  const [chefs, setChefs] = useState([]);
  const [entreguesPorPedido, setEntreguesPorPedido] = useState({});
  const [carregando, setCarregando] = useState(true);
  const [processando, setProcessando] = useState(false);

  const [busca, setBusca] = useState("");
  const [filtroCozinheiro, setFiltroCozinheiro] = useState("todos");
  const [apenasSolicitacoes, setApenasSolicitacoes] = useState(false);

  // Tela de detalhes do pedido (null = quadro Kanban)
  const [pedidoSelecionadoId, setPedidoSelecionadoId] = useState(null);
  const [chefSelecionadoId, setChefSelecionadoId] = useState("");
  const [modoAlterarPrato, setModoAlterarPrato] = useState(false);
  // Itens em edição pelo gestor; novos itens não têm `id` e recebem uma `chave` local.
  const [itensEdicao, setItensEdicao] = useState([]);
  const [novoItemPratoId, setNovoItemPratoId] = useState("");
  const [nomeClienteEdicao, setNomeClienteEdicao] = useState("");

  // Modal de confirmação de exclusão
  const [modalExcluirAberto, setModalExcluirAberto] = useState(false);

  // Toast de notificação no canto inferior direito
  const [toastAviso, setToastAviso] = useState(null);

  const carregarDados = useCallback(async (silencioso = false) => {
    if (!silencioso) setCarregando(true);
    try {
      const [listaKanban, listaPratos, listaChefs, listaEntregues] = await Promise.all([
        consultarKanbanPedidos({ incluirSolicitacoes: ehGestor }),
        ehGestor ? listarPratosCardapio().catch(() => []) : Promise.resolve([]),
        podeConduzirPreparo ? consultarChefs().catch(() => []) : Promise.resolve(null),
        ehCaixa ? consultarPedidosEntregues().catch(() => []) : Promise.resolve(null),
      ]);
      setPedidos(listaKanban);
      setPratosDisponiveis(
        listaPratos.map((p) => ({ id: p.id, nome: p.nome, disponivel: p.disponivel }))
      );
      if (listaChefs) setChefs(listaChefs);
      if (listaEntregues) {
        setEntreguesPorPedido(
          Object.fromEntries(listaEntregues.map((e) => [String(e.id), e]))
        );
      }
    } catch (err) {
      if (!silencioso) {
        setToastAviso({
          titulo: "Falha ao sincronizar pedidos",
          mensagem: err.message || "Não foi possível carregar o quadro Kanban.",
        });
      }
    } finally {
      if (!silencioso) setCarregando(false);
    }
  }, [ehGestor, ehCaixa, podeConduzirPreparo]);

  useEffect(() => {
    if (!temAcesso) return;
    carregarDados(false);

    // Escuta eventos SSE em tempo real (/api/evento) + polling de fallback
    const cancelarSse = assinarEventosTempoReal({
      onAtualizacao: () => carregarDados(true),
    });
    const intervalo = setInterval(() => carregarDados(true), 15000);

    return () => {
      cancelarSse();
      clearInterval(intervalo);
    };
  }, [temAcesso, carregarDados]);

  useEffect(() => {
    if (!toastAviso) return;
    const timer = setTimeout(() => setToastAviso(null), 5000);
    return () => clearTimeout(timer);
  }, [toastAviso]);

  const menuVisivel = useMemo(() => {
    if (usuario.perfil === "ADMINISTRADOR") return MENU_BASE;
    // O Caixa só tem acesso à rota de pedidos.
    if (usuario.perfil === "CAIXA") return MENU_BASE.filter((item) => item.rota === "/pedidos");
    return MENU_BASE.filter((item) => !item.apenasAdmin);
  }, [usuario.perfil]);

  // Lista dinâmica de cozinheiros presentes nos pedidos ativos
  const cozinheirosAtivos = useMemo(() => {
    const mapa = new Map();
    for (const p of pedidos) {
      if (!p.cozinheiro) continue;
      for (const nome of p.cozinheiro.split(",").map((s) => s.trim()).filter(Boolean)) {
        const atual = mapa.get(nome) || { id: nome, nome, pedidosAtivos: 0 };
        if (p.status === "EM_PREPARO") atual.pedidosAtivos += 1;
        mapa.set(nome, atual);
      }
    }
    return Array.from(mapa.values());
  }, [pedidos]);

  const pedidosFiltrados = useMemo(() => {
    const termo = busca.trim().toLowerCase();
    return pedidos.filter((p) => {
      const bateBusca =
        !termo ||
        p.mesa.toLowerCase().includes(termo) ||
        p.cliente.toLowerCase().includes(termo) ||
        p.prato.toLowerCase().includes(termo) ||
        String(p.id).includes(termo);

      const bateCozinheiro =
        filtroCozinheiro === "todos" || p.cozinheiro.includes(filtroCozinheiro);

      const bateSolicitacao = !apenasSolicitacoes || Boolean(p.solicitacao);

      return bateBusca && bateCozinheiro && bateSolicitacao;
    });
  }, [pedidos, busca, filtroCozinheiro, apenasSolicitacoes]);

  const totalEmAberto = pedidos.filter((p) => p.status !== "ENCERRADO").length;
  const totalEmPreparo = pedidos.filter((p) => p.status === "EM_PREPARO").length;
  const totalProntos = pedidos.filter((p) => p.status === "PRONTO").length;
  const totalSolicitacoes = pedidos.filter((p) => Boolean(p.solicitacao)).length;

  const pedidoAtual = pedidos.find((p) => p.id === pedidoSelecionadoId) || null;

  function handleLogout(e) {
    e.preventDefault();
    encerrarSessaoLocal();
    navigate("/login");
  }

  function idChefDoPedido(pedido) {
    const nomeChef = (pedido.itens || []).map((i) => i.chef).find(Boolean);
    const chef = chefs.find((c) => c.nome === nomeChef);
    return chef ? String(chef.id) : "";
  }

  function avisarErro(titulo, err, padrao) {
    setToastAviso({ titulo, mensagem: err?.message || padrao });
  }

  function abrirDetalhesPedido(pedido) {
    setPedidoSelecionadoId(pedido.id);
    setChefSelecionadoId(idChefDoPedido(pedido));
    setModoAlterarPrato(false);
    setModalExcluirAberto(false);
  }

  function fecharDetalhesPedido() {
    setPedidoSelecionadoId(null);
    setModoAlterarPrato(false);
    setModalExcluirAberto(false);
  }

  /* ---- Alocação de chef (Gestor de pedidos) ---- */

  async function handleAlocarChef() {
    if (!pedidoAtual || !chefSelecionadoId || processando) return;
    const itensPendentes = (pedidoAtual.itens || []).filter((i) => i.status !== "PRONTO");
    if (itensPendentes.length === 0) return;

    setProcessando(true);
    try {
      for (const item of itensPendentes) {
        await alocarChefItemPedido(item.id, chefSelecionadoId);
      }
      const chef = chefs.find((c) => String(c.id) === String(chefSelecionadoId));
      await carregarDados(true);
      setToastAviso({
        titulo: `Pedido #${pedidoAtual.id}`,
        mensagem: `Itens alocados a ${chef?.nome || "chef de cozinha"}.`,
      });
    } catch (err) {
      avisarErro("Falha ao alocar chef", err, "Não foi possível alocar o chef de cozinha.");
    } finally {
      setProcessando(false);
    }
  }

  async function handleMarcarPedidoPronto() {
    if (!pedidoAtual || processando) return;
    setProcessando(true);
    try {
      for (const item of pedidoAtual.itens || []) {
        if (item.status === "NA_FILA") {
          await atualizarStatusItemPedido(item.id, "EM_PREPARO");
          await atualizarStatusItemPedido(item.id, "PRONTO");
        } else if (item.status === "EM_PREPARO") {
          await atualizarStatusItemPedido(item.id, "PRONTO");
        }
      }
      await carregarDados(true);
      fecharDetalhesPedido();
    } catch (err) {
      setToastAviso({
        titulo: `Pedido #${pedidoAtual.id}`,
        mensagem:
          err.message ||
          "Verifique se os itens já estão alocados a um chef de cozinha antes de concluir.",
      });
    } finally {
      setProcessando(false);
    }
  }

  /* ---- Edição dos itens (Gestor de pedidos) ---- */

  function abrirEditorItens() {
    if (!pedidoAtual) return;
    setItensEdicao(
      (pedidoAtual.itens || []).map((i) => {
        // O kanban traz o nome do prato; o id vem do cardápio (nomes de prato são únicos).
        const idPrato = pratosDisponiveis.find((p) => p.nome === i.prato)?.id ?? null;
        return {
          chave: `item-${i.id}`,
          id: i.id,
          prato: i.prato,
          pratoOriginal: i.prato,
          idPrato,
          idPratoOriginal: idPrato,
          quantidade: i.quantidade,
          observacao: i.observacao || "",
          status: i.status,
        };
      })
    );
    const primeiroDisponivel = pratosDisponiveis.find((p) => p.disponivel);
    setNovoItemPratoId(primeiroDisponivel ? String(primeiroDisponivel.id) : "");
    setNomeClienteEdicao(pedidoAtual.nomeComanda || "");
    setModoAlterarPrato(true);
  }

  function alternarEditorItens() {
    if (modoAlterarPrato) {
      setModoAlterarPrato(false);
    } else {
      abrirEditorItens();
    }
  }

  function atualizarItemEdicao(chave, campos) {
    setItensEdicao((lista) => lista.map((i) => (i.chave === chave ? { ...i, ...campos } : i)));
  }

  function removerItemEdicao(chave) {
    setItensEdicao((lista) => lista.filter((i) => i.chave !== chave));
  }

  function adicionarItemEdicao() {
    const prato = pratosDisponiveis.find((p) => String(p.id) === String(novoItemPratoId));
    if (!prato) return;
    setItensEdicao((lista) => [
      ...lista,
      {
        chave: `novo-${Date.now()}`,
        id: null,
        idPrato: prato.id,
        idPratoOriginal: null,
        prato: prato.nome,
        quantidade: 1,
        observacao: "",
        status: "NOVO",
      },
    ]);
  }

  function trocarPratoItem(chave, idPratoStr) {
    const prato = pratosDisponiveis.find((p) => String(p.id) === String(idPratoStr));
    if (!prato) return;
    atualizarItemEdicao(chave, { idPrato: prato.id, prato: prato.nome });
  }

  // Item já existente cujo prato foi trocado no editor.
  function foiTrocado(item) {
    return Boolean(item.id) && item.idPrato != null && item.idPrato !== item.idPratoOriginal;
  }

  async function handleSalvarEdicao() {
    if (!pedidoAtual || processando) return;
    if (itensEdicao.length === 0) {
      setToastAviso({
        titulo: `Pedido #${pedidoAtual.id}`,
        mensagem: "O pedido precisa de ao menos um item. Para cancelá-lo, use Excluir pedido.",
      });
      return;
    }

    setProcessando(true);
    try {
      // O item com o prato trocado sai do pedido e entra um novo com o prato escolhido,
      // mantendo a quantidade e a observação (o back-end ajusta o estoque pela diferença).
      const itens = itensEdicao.map((i) => (foiTrocado(i) ? { ...i, id: null } : i));
      await editarPedido(pedidoAtual.idNumerico, itens, { nomeComanda: nomeClienteEdicao });
      setModoAlterarPrato(false);
      await carregarDados(true);
      setToastAviso({
        titulo: `Pedido #${pedidoAtual.id} atualizado`,
        mensagem: `Alteração registrada e ${pedidoAtual.garcom.split(" ")[0]} notificado.`,
      });
    } catch (err) {
      avisarErro(`Pedido #${pedidoAtual.id}`, err, "Não foi possível salvar a alteração.");
    } finally {
      setProcessando(false);
    }
  }

  /* ---- Solicitações do garçom ---- */

  // Aplica a troca de prato e/ou de nome pedida pelo garçom e aceita a solicitação.
  async function handleAceitarSolicitacao() {
    const solicitacao = pedidoAtual?.solicitacao;
    if (!solicitacao?.id || processando) return;

    setProcessando(true);
    try {
      await aceitarSolicitacaoPedido(solicitacao.id);
      setModoAlterarPrato(false);
      await carregarDados(true);
      setToastAviso({
        titulo: `Pedido #${pedidoAtual.id} atualizado`,
        mensagem: `Alteração aplicada e ${pedidoAtual.garcom.split(" ")[0]} notificado.`,
      });
    } catch (err) {
      avisarErro(`Pedido #${pedidoAtual.id}`, err, "Não foi possível aplicar a alteração.");
    } finally {
      setProcessando(false);
    }
  }

  async function handleRecusarSolicitacao() {
    const solicitacao = pedidoAtual?.solicitacao;
    if (!solicitacao || processando) return;
    if (!solicitacao.id) {
      setToastAviso({
        titulo: `Pedido #${pedidoAtual.id}`,
        mensagem: "Somente o Gestor de pedidos pode responder solicitações.",
      });
      return;
    }

    setProcessando(true);
    try {
      await recusarSolicitacaoPedido(solicitacao.id);
      await carregarDados(true);
      setToastAviso({
        titulo: `Pedido #${pedidoAtual.id}`,
        mensagem: `Solicitação de ${solicitacao.tipo === "EXCLUSAO" ? "exclusão" : "edição"} recusada.`,
      });
    } catch (err) {
      avisarErro("Falha ao recusar solicitação", err, "Não foi possível recusar a solicitação.");
    } finally {
      setProcessando(false);
    }
  }

  async function confirmarExclusaoPedido() {
    if (!pedidoAtual || pedidoAtual.status === "ENCERRADO" || processando) return;

    const excluido = pedidoAtual;
    setProcessando(true);
    try {
      await excluirPedido(excluido.idNumerico);
      setModalExcluirAberto(false);
      setPedidoSelecionadoId(null);
      await carregarDados(true);
      setToastAviso({
        titulo: `Pedido #${excluido.id} excluído`,
        mensagem: `${excluido.mesa} · O pedido foi removido da operação.`,
      });
    } catch (err) {
      setModalExcluirAberto(false);
      avisarErro(`Pedido #${excluido.id}`, err, "Não foi possível excluir o pedido.");
    } finally {
      setProcessando(false);
    }
  }

  /* ---- Pagamento (Caixa) ---- */

  // Chamado pelo botão da tela de detalhes ou direto pelo cartão da coluna "Entregue".
  async function handleRegistrarPagamento(pedido = pedidoAtual) {
    if (!pedido || processando) return;

    const pago = pedido;
    setProcessando(true);
    try {
      const pagamento = await registrarPagamentoPedido(pago.idNumerico);
      fecharDetalhesPedido();
      await carregarDados(true);
      setToastAviso({
        titulo: `Pedido #${pago.id} encerrado`,
        mensagem: `Pagamento de ${formatarMoeda(pagamento?.valor)} registrado · ${pago.mesa}.`,
      });
    } catch (err) {
      avisarErro(`Pedido #${pago.id}`, err, "Não foi possível registrar o pagamento.");
    } finally {
      setProcessando(false);
    }
  }

  if (!temAcesso) {
    return (
      <div className="kb-bloqueado">
        <div className="kb-bloqueado__card">
          <h3>Acesso restrito</h3>
          <p>
            Apenas perfis de <strong>Administrador</strong>, <strong>Gestor de pedidos</strong>{" "}
            ou <strong>Caixa</strong> podem acessar o painel de pedidos.
          </p>
          <button
            type="button"
            className="kb-btn kb-btn--verde"
            onClick={() => navigate("/login")}
          >
            Voltar ao login
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="kb-layout">
      {/* ===== MODAL DE CONFIRMAÇÃO DE EXCLUSÃO ===== */}
      {modalExcluirAberto && pedidoAtual && (
        <div
          className="kb-modal-overlay"
          role="dialog"
          aria-modal="true"
          onClick={() => setModalExcluirAberto(false)}
        >
          <div className="kb-modal-excluir" onClick={(e) => e.stopPropagation()}>
            <span className="kb-modal-excluir__tag">EXCLUSÃO</span>
            <h3>Excluir pedido #{pedidoAtual.id}?</h3>
            <p className="kb-modal-excluir__resumo">
              {pedidoAtual.mesa} · {pedidoAtual.cliente} · {pedidoAtual.prato}
            </p>
            <p className="kb-modal-excluir__aviso">
              O pedido será removido da operação. Esta ação não pode ser desfeita.
            </p>

            <div className="kb-modal-excluir__acoes">
              <button
                type="button"
                className="kb-btn kb-btn--neutro"
                onClick={() => setModalExcluirAberto(false)}
              >
                Cancelar
              </button>
              <button
                type="button"
                className="kb-btn kb-btn--vermelho-solido"
                disabled={processando}
                onClick={confirmarExclusaoPedido}
              >
                {processando ? "Excluindo..." : "Excluir pedido"}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* ===== NOTIFICAÇÃO TOAST NO CANTO INFERIOR DIREITO ===== */}
      {toastAviso && (
        <div className="kb-toast" role="status" aria-live="polite">
          <div className="kb-toast__corpo">
            <strong>{toastAviso.titulo}</strong>
            <span>{toastAviso.mensagem}</span>
          </div>
          <button
            type="button"
            className="kb-toast__fechar"
            aria-label="Fechar notificação"
            onClick={() => setToastAviso(null)}
          >
            ×
          </button>
        </div>
      )}

      {/* ===== SIDEBAR ===== */}
      <aside className="sidebar">
        <div className="sidebar__top">
          <div className="sidebar__brand">
            <h1>
              padre
              <br />
              bueno
            </h1>
            <span>GESTÃO DE RESTAURANTE</span>
          </div>

          <p className="sidebar__section">OPERAÇÃO</p>

          <nav className="sidebar__nav">
            {menuVisivel.map((item) => (
              <a
                key={item.label}
                href={item.rota}
                onClick={(e) => {
                  e.preventDefault();
                  if (item.rota === "/pedidos") {
                    fecharDetalhesPedido();
                  } else {
                    navigate(item.rota);
                  }
                }}
                className={`sidebar__link ${item.ativo ? "sidebar__link--active" : ""}`}
              >
                <Icon name={item.icon} />
                {item.label}
              </a>
            ))}
          </nav>
        </div>

        <div className="sidebar__footer">
          <strong>Restaurante e Cantina Padre Bueno</strong>
          <span>{usuario.cargoLabel}</span>
          <a href="/login" onClick={handleLogout}>
            Sair da conta
          </a>
        </div>
      </aside>

      {/* ===== CONTEÚDO PRINCIPAL ===== */}
      <div className="kb-main">
        <header className="topbar">
          <span className="topbar__breadcrumb">
            {pedidoAtual ? `Operação / Pedidos / #${pedidoAtual.id}` : "Operação / Pedidos"}
          </span>

          <div className="topbar__right">
            <span className="topbar__sync">
              <i className="topbar__dot" />
              {carregando ? "Sincronizando..." : "Sincronizado agora"}
            </span>
            <div className="topbar__user">
              <strong>{usuario.nome}</strong>
              <span>{usuario.cargoLabel}</span>
            </div>
          </div>
        </header>

        {/* ============================================================
            TELA 2: DETALHES DO PEDIDO (EDIÇÃO OU EXCLUSÃO PENDENTE)
        ============================================================ */}
        {pedidoAtual ? (
          <main className="kb-content">
            <section className="kb-banner">
              <div>
                <h4>Detalhes do pedido</h4>
                <p>
                  {pedidoAtual.solicitacao?.tipo === "EXCLUSAO"
                    ? `Pedido #${pedidoAtual.id} · Solicitação de exclusão enviada por ${pedidoAtual.garcom}.`
                    : `Pedido #${pedidoAtual.id} · Revise alterações e organize a cozinha.`}
                </p>
              </div>
              <button
                type="button"
                className="kb-btn-voltar"
                onClick={fecharDetalhesPedido}
              >
                ← Voltar ao quadro
              </button>
            </section>

            <div className="kb-detalhes-grid">
              <section className="kb-card kb-detalhes-principal">
                <div className="kb-detalhes-topo">
                  <div>
                    <span className={`kb-pill kb-pill--${pedidoAtual.status.toLowerCase()}`}>
                      {pedidoAtual.status === "A_CONFIRMAR" && "AGUARDANDO CONFIRMAÇÃO"}
                      {pedidoAtual.status === "EM_PREPARO" && "EM PREPARO"}
                      {pedidoAtual.status === "PRONTO" && "PRONTO PARA RETIRADA"}
                      {pedidoAtual.status === "ENTREGUE" && "ENTREGUE NA MESA"}
                      {pedidoAtual.status === "ENCERRADO" && "PEDIDO ENCERRADO"}
                    </span>
                    <h3 className="kb-detalhes-prato">{pedidoAtual.prato}</h3>
                    <p className="kb-detalhes-mesa">
                      {pedidoAtual.mesa} · {pedidoAtual.cliente}
                    </p>
                  </div>

                  <img
                    src={pedidoAtual.imagem}
                    alt={pedidoAtual.prato}
                    className="kb-detalhes-foto"
                  />
                </div>

                <div className="kb-detalhes-responsaveis">
                  <div className="kb-campo">
                    <span>GARÇOM SOLICITANTE</span>
                    <strong>{pedidoAtual.garcom}</strong>
                  </div>

                  <div className="kb-campo">
                    <span>GESTOR RESPONSÁVEL</span>
                    <strong>{pedidoAtual.gestorResponsavel}</strong>
                  </div>

                  <div className="kb-campo">
                    <span>COZINHEIRO RESPONSÁVEL</span>
                    {podeConduzirPreparo && pedidoAtual.status === "EM_PREPARO" ? (
                      <div className="kb-alterar-box__linha">
                        <select
                          className="kb-input"
                          value={chefSelecionadoId}
                          disabled={processando || chefs.length === 0}
                          onChange={(e) => setChefSelecionadoId(e.target.value)}
                        >
                          <option value="">
                            {chefs.length === 0
                              ? "Nenhum chef de cozinha cadastrado"
                              : "Selecione o chef"}
                          </option>
                          {chefs.map((chef) => (
                            <option key={chef.id} value={chef.id}>
                              {chef.nome}
                            </option>
                          ))}
                        </select>
                        <button
                          type="button"
                          className="kb-btn kb-btn--neutro"
                          disabled={processando || !chefSelecionadoId}
                          onClick={handleAlocarChef}
                        >
                          Alocar
                        </button>
                      </div>
                    ) : (
                      <strong>{pedidoAtual.cozinheiro || "Aguardando alocação na cozinha"}</strong>
                    )}
                  </div>
                </div>

                {cozinheirosAtivos.length > 0 && (
                  <p className="kb-detalhes-carga">
                    {cozinheirosAtivos
                      .map((c) => `${c.nome} · ${c.pedidosAtivos} pedidos`)
                      .join(" / ")}
                  </p>
                )}

                {!modoAlterarPrato && (pedidoAtual.itens || []).length > 0 && (
                  <ul className="kb-itens">
                    {pedidoAtual.itens.map((item) => (
                      <li key={item.id} className="kb-itens__linha">
                        <span className="kb-itens__nome">
                          {item.quantidade}x {item.prato}
                          {item.observacao && <small> · {item.observacao}</small>}
                        </span>
                        <span className="kb-itens__meta">
                          {LABEL_STATUS_ITEM[item.status] || item.status}
                          {item.chef ? ` · ${item.chef}` : ""}
                        </span>
                      </li>
                    ))}
                  </ul>
                )}

                {ehCaixa && pedidoAtual.status === "ENTREGUE" && (
                  <p className="kb-detalhes-info">
                    Total do pedido:{" "}
                    <strong>
                      {entreguesPorPedido[pedidoAtual.id]
                        ? formatarMoeda(entreguesPorPedido[pedidoAtual.id].valorTotal)
                        : "—"}
                    </strong>
                  </p>
                )}

                {ehGestor && modoAlterarPrato && pedidoAtual.status !== "ENCERRADO" && (
                  <div className="kb-alterar-box">
                    <label className="kb-campo">
                      <span>Nome do cliente</span>
                      <input
                        type="text"
                        className="kb-input"
                        maxLength={100}
                        placeholder="Nome de quem pediu"
                        value={nomeClienteEdicao}
                        onChange={(e) => setNomeClienteEdicao(e.target.value)}
                      />
                    </label>

                    <div className="kb-campo">
                      <span>Itens do pedido</span>
                      <ul className="kb-itens kb-itens--edicao">
                        {itensEdicao.map((item, indice) => {
                          const trocado = foiTrocado(item);
                          // Itens que já começaram a ser preparados só podem ser removidos ou trocados de prato.
                          const bloqueado = item.id && item.status !== "NA_FILA" && !trocado;
                          return (
                            <li key={item.chave} className="kb-itens__linha">
                              <div className="kb-itens__nome">
                                <select
                                  className="kb-input kb-itens__prato"
                                  aria-label={`Prato do item ${indice + 1}`}
                                  value={item.idPrato ?? ""}
                                  onChange={(e) => trocarPratoItem(item.chave, e.target.value)}
                                >
                                  {item.idPrato == null && <option value="">{item.prato}</option>}
                                  {pratosDisponiveis.map((prato) => (
                                    <option
                                      key={prato.id}
                                      value={prato.id}
                                      disabled={!prato.disponivel && prato.id !== item.idPratoOriginal}
                                    >
                                      {prato.nome}
                                      {prato.disponivel ? "" : " · indisponível"}
                                    </option>
                                  ))}
                                </select>
                                {item.status === "NOVO" ? (
                                  <small>novo item</small>
                                ) : trocado ? (
                                  <small>troca de {item.pratoOriginal}</small>
                                ) : (
                                  bloqueado && <small>{LABEL_STATUS_ITEM[item.status] || item.status}</small>
                                )}
                              </div>
                              <input
                                type="number"
                                min="1"
                                className="kb-input kb-itens__qtd"
                                aria-label={`Quantidade de ${item.prato}`}
                                value={item.quantidade}
                                disabled={bloqueado}
                                onChange={(e) =>
                                  atualizarItemEdicao(item.chave, {
                                    quantidade: Math.max(1, Number(e.target.value) || 1),
                                  })
                                }
                              />
                              <input
                                type="text"
                                maxLength={255}
                                className="kb-input kb-itens__obs"
                                placeholder="Observação"
                                aria-label={`Observação de ${item.prato}`}
                                value={item.observacao}
                                disabled={bloqueado}
                                onChange={(e) =>
                                  atualizarItemEdicao(item.chave, { observacao: e.target.value })
                                }
                              />
                              <button
                                type="button"
                                className="kb-btn kb-btn--vermelho"
                                onClick={() => removerItemEdicao(item.chave)}
                              >
                                Remover
                              </button>
                            </li>
                          );
                        })}
                      </ul>
                    </div>

                    <label className="kb-campo">
                      <span>Incluir prato</span>
                      <div className="kb-alterar-box__linha">
                        <select
                          className="kb-input"
                          value={novoItemPratoId}
                          onChange={(e) => setNovoItemPratoId(e.target.value)}
                        >
                          {pratosDisponiveis.length === 0 && (
                            <option value="">Nenhum prato no cardápio</option>
                          )}
                          {pratosDisponiveis.map((prato) => (
                            <option key={prato.id} value={prato.id} disabled={!prato.disponivel}>
                              {prato.nome}
                              {prato.disponivel ? "" : " · indisponível"}
                            </option>
                          ))}
                        </select>
                        <button
                          type="button"
                          className="kb-btn kb-btn--neutro"
                          disabled={!novoItemPratoId}
                          onClick={adicionarItemEdicao}
                        >
                          Adicionar
                        </button>
                      </div>
                    </label>

                    <div className="kb-alterar-box__linha kb-alterar-box__acoes">
                      <button
                        type="button"
                        className="kb-btn kb-btn--neutro"
                        disabled={processando}
                        onClick={() => setModoAlterarPrato(false)}
                      >
                        Cancelar
                      </button>
                      <button
                        type="button"
                        className="kb-btn kb-btn--verde"
                        disabled={processando}
                        onClick={handleSalvarEdicao}
                      >
                        {processando ? "Salvando..." : "Salvar alterações"}
                      </button>
                    </div>
                  </div>
                )}

                {pedidoAtual.status !== "ENCERRADO" && (
                  <div className="kb-detalhes-acoes">
                    {pedidoAtual.status === "A_CONFIRMAR" && (
                      <span className="kb-detalhes-info">
                        Segue para a cozinha automaticamente ao fim do tempo de confirmação ·{" "}
                        {pedidoAtual.statusTempo}
                      </span>
                    )}

                    {podeConduzirPreparo && pedidoAtual.status === "EM_PREPARO" && (
                      <button
                        type="button"
                        className="kb-btn kb-btn--verde"
                        disabled={processando}
                        onClick={handleMarcarPedidoPronto}
                      >
                        {processando ? "Atualizando..." : "Marcar como pronto"}
                      </button>
                    )}

                    {pedidoAtual.status === "PRONTO" && (
                      <span className="kb-detalhes-info">
                        Aguardando {pedidoAtual.garcom.split(" ")[0]} registrar a entrega na mesa.
                      </span>
                    )}

                    {pedidoAtual.status === "ENTREGUE" &&
                      (ehCaixa ? (
                        <button
                          type="button"
                          className="kb-btn kb-btn--verde"
                          disabled={processando}
                          onClick={() => handleRegistrarPagamento()}
                        >
                          {processando ? "Registrando..." : "Registrar pagamento"}
                        </button>
                      ) : (
                        <span className="kb-detalhes-info">Aguardando pagamento no caixa.</span>
                      ))}

                    {ehGestor && (
                      <>
                        <button
                          type="button"
                          className="kb-btn kb-btn--neutro"
                          disabled={processando}
                          onClick={alternarEditorItens}
                        >
                          {modoAlterarPrato ? "Fechar edição" : "Alterar pedido"}
                        </button>

                        <button
                          type="button"
                          className="kb-btn kb-btn--vermelho"
                          disabled={processando}
                          onClick={() => setModalExcluirAberto(true)}
                        >
                          Excluir pedido
                        </button>
                      </>
                    )}
                  </div>
                )}
              </section>

              {pedidoAtual.solicitacao?.tipo === "EXCLUSAO" ? (
                <aside className="kb-card kb-edicao-pendente">
                  <span className="kb-edicao-pendente__tag">EXCLUSÃO PENDENTE</span>
                  <h4>Revisar exclusão</h4>
                  <span className="kb-edicao-pendente__meta">
                    {pedidoAtual.garcom} · {pedidoAtual.solicitacao.tempo}
                  </span>
                  <p className="kb-edicao-pendente__desc">
                    {pedidoAtual.solicitacao.descricao}
                  </p>
                  {pedidoAtual.solicitacao.aviso && (
                    <p className="kb-edicao-pendente__subaviso">
                      {pedidoAtual.solicitacao.aviso}
                    </p>
                  )}

                  {ehGestor && (
                    <div className="kb-edicao-pendente__acoes">
                      <button
                        type="button"
                        className="kb-btn kb-btn--vermelho-solido"
                        disabled={processando}
                        onClick={() => setModalExcluirAberto(true)}
                      >
                        Aprovar exclusão
                      </button>
                      <button
                        type="button"
                        className="kb-btn kb-btn--neutro"
                        disabled={processando}
                        onClick={handleRecusarSolicitacao}
                      >
                        Recusar
                      </button>
                    </div>
                  )}
                </aside>
              ) : pedidoAtual.solicitacao?.tipo === "EDICAO" ? (
                <aside className="kb-card kb-edicao-pendente">
                  <span className="kb-edicao-pendente__tag">EDIÇÃO PENDENTE</span>
                  <h4>Revisar antes de preparar</h4>
                  <span className="kb-edicao-pendente__meta">
                    {pedidoAtual.garcom} · {pedidoAtual.solicitacao.tempo}
                  </span>
                  <p className="kb-edicao-pendente__desc">
                    {pedidoAtual.solicitacao.descricao}
                  </p>

                  {(pedidoAtual.solicitacao.pratoNovo || pedidoAtual.solicitacao.nomeComandaNova) && (
                    <ul className="kb-alteracao-pedida">
                      {pedidoAtual.solicitacao.pratoNovo && (
                        <li>
                          <span>Prato</span>
                          <strong>
                            {pedidoAtual.solicitacao.pratoAtual || "Item removido"} →{" "}
                            {pedidoAtual.solicitacao.pratoNovo}
                          </strong>
                        </li>
                      )}
                      {pedidoAtual.solicitacao.nomeComandaNova && (
                        <li>
                          <span>Nome do cliente</span>
                          <strong>
                            {pedidoAtual.solicitacao.nomeComandaAtual || "—"} →{" "}
                            {pedidoAtual.solicitacao.nomeComandaNova}
                          </strong>
                        </li>
                      )}
                    </ul>
                  )}

                  {ehGestor && (
                    <>
                      <p className="kb-edicao-pendente__subaviso">
                        {pedidoAtual.solicitacao.aplicavel
                          ? "Ao aprovar, a alteração é aplicada no pedido"
                          : "Ao salvar a edição dos itens, a solicitação é aceita"}{" "}
                        e {pedidoAtual.garcom.split(" ")[0]} é avisado.
                      </p>
                      <div className="kb-edicao-pendente__acoes">
                        {pedidoAtual.solicitacao.aplicavel && (
                          <button
                            type="button"
                            className="kb-btn kb-btn--verde"
                            disabled={processando}
                            onClick={handleAceitarSolicitacao}
                          >
                            {processando ? "Aplicando..." : "Aprovar e aplicar"}
                          </button>
                        )}
                        <button
                          type="button"
                          className={`kb-btn ${
                            pedidoAtual.solicitacao.aplicavel ? "kb-btn--neutro" : "kb-btn--verde"
                          }`}
                          disabled={processando}
                          onClick={abrirEditorItens}
                        >
                          {pedidoAtual.solicitacao.aplicavel ? "Editar à mão" : "Editar itens do pedido"}
                        </button>
                        <button
                          type="button"
                          className="kb-btn kb-btn--neutro"
                          disabled={processando}
                          onClick={handleRecusarSolicitacao}
                        >
                          Recusar
                        </button>
                      </div>
                    </>
                  )}
                </aside>
              ) : (
                <aside className="kb-card kb-edicao-pendente kb-edicao-pendente--vazio">
                  <span className="kb-edicao-pendente__tag">ACOMPANHAMENTO</span>
                  <h4>Nenhuma solicitação pendente</h4>
                  <p className="kb-edicao-pendente__desc">
                    Não há solicitações de exclusão ou troca abertas para este pedido.
                  </p>
                </aside>
              )}
            </div>

            <section className="kb-card kb-timeline">
              <h4>Linha do tempo</h4>
              <div className="kb-timeline__grid">
                <div className="kb-timeline__item">
                  <strong className="kb-timeline__hora kb-timeline__hora--verde">
                    {pedidoAtual.criadoEm}
                  </strong>
                  <span>Pedido criado</span>
                  <small>
                    {pedidoAtual.garcom} · {pedidoAtual.mesa}
                  </small>
                </div>

                <div className="kb-timeline__item">
                  <strong className="kb-timeline__hora kb-timeline__hora--verde">
                    {pedidoAtual.solicitacao?.solicitadoEm || "—"}
                  </strong>
                  <span>
                    {pedidoAtual.solicitacao?.tipo === "EXCLUSAO"
                      ? "Exclusão solicitada"
                      : "Edição solicitada"}
                  </span>
                  <small>
                    {pedidoAtual.solicitacao?.tipo === "EXCLUSAO"
                      ? "Solicitada ao gestor"
                      : pedidoAtual.solicitacao?.tipo === "EDICAO"
                      ? "Troca de prato em análise"
                      : "Sem alterações solicitadas"}
                  </small>
                </div>

                <div className="kb-timeline__item">
                  <strong className="kb-timeline__hora kb-timeline__hora--vermelho">
                    {pedidoAtual.statusTempo.replace("Confirma em ", "")}
                  </strong>
                  <span>Status atual</span>
                  <small>Sincronizado com o servidor</small>
                </div>
              </div>
            </section>

            <p className="kb-rodape-nota">
              Somente o gestor aplica alterações e exclusões. Pedidos encerrados são
              somente leitura.
            </p>
          </main>
        ) : (
          /* ============================================================
              TELA 1: QUADRO KANBAN DE PEDIDOS
          ============================================================ */
          <main className="kb-content">
            <section className="kb-banner">
              <div>
                <h4>Pedidos</h4>
                <p>Seu serviço em tempo real.</p>
              </div>
              <span className="kb-banner__badge">
                {usuario.cargoLabel.toUpperCase()}
              </span>
            </section>

            <section className="kb-kpis" aria-label="Resumo dos pedidos">
              <article className="kb-kpi kb-kpi--yellow">
                <strong className="kb-kpi__numero">
                  {String(totalEmAberto).padStart(2, "0")}
                </strong>
                <div>
                  <span className="kb-kpi__titulo">Pedidos em aberto</span>
                  <small>Neste serviço</small>
                </div>
              </article>

              <article className="kb-kpi kb-kpi--blue">
                <strong className="kb-kpi__numero">
                  {String(totalEmPreparo).padStart(2, "0")}
                </strong>
                <div>
                  <span className="kb-kpi__titulo">Em preparo</span>
                  <small>{cozinheirosAtivos.length} cozinheiros ativos</small>
                </div>
              </article>

              <article className="kb-kpi kb-kpi--green">
                <strong className="kb-kpi__numero">
                  {String(totalProntos).padStart(2, "0")}
                </strong>
                <div>
                  <span className="kb-kpi__titulo">Prontos para sair</span>
                  <small>Atendimento avisado</small>
                </div>
              </article>

              <article className="kb-kpi kb-kpi--red">
                <strong className="kb-kpi__numero">
                  {String(totalSolicitacoes).padStart(2, "0")}
                </strong>
                <div>
                  <span className="kb-kpi__titulo">Solicitações pendentes</span>
                  <small>Aguardando sua revisão</small>
                </div>
              </article>
            </section>

            <div className="kb-filtros">
              <div className="kb-filtros__esquerda">
                <button
                  type="button"
                  className={`kb-filtro-pill ${
                    !apenasSolicitacoes ? "kb-filtro-pill--ativo" : ""
                  }`}
                  onClick={() => setApenasSolicitacoes(false)}
                >
                  Todos os pedidos
                </button>

                <input
                  type="text"
                  className="kb-input kb-input--busca"
                  placeholder="Mesa ou cliente"
                  value={busca}
                  onChange={(e) => setBusca(e.target.value)}
                />

                <select
                  className="kb-input kb-input--select"
                  value={filtroCozinheiro}
                  onChange={(e) => setFiltroCozinheiro(e.target.value)}
                >
                  <option value="todos">Cozinheiro: todos</option>
                  {cozinheirosAtivos.map((c) => (
                    <option key={c.id} value={c.nome}>
                      {c.nome}
                    </option>
                  ))}
                </select>
              </div>

              <button
                type="button"
                className={`kb-filtro-solicitacoes ${
                  apenasSolicitacoes ? "kb-filtro-solicitacoes--ativo" : ""
                }`}
                onClick={() => setApenasSolicitacoes((v) => !v)}
              >
                Solicitações pendentes · {totalSolicitacoes}
              </button>
            </div>

            <section className="kb-board" aria-label="Quadro Kanban de pedidos">
              {COLUNAS.map((coluna) => {
                const cardsColuna = pedidosFiltrados.filter(
                  (p) => p.status === coluna.key
                );

                return (
                  <div
                    key={coluna.key}
                    className={`kb-coluna kb-coluna--${coluna.tema} ${
                      coluna.destaque ? "kb-coluna--destaque" : ""
                    }`}
                  >
                    <header className="kb-coluna__topo">
                      <h5>{coluna.titulo}</h5>
                      <span>{String(cardsColuna.length).padStart(2, "0")}</span>
                    </header>

                    <div className="kb-coluna__cards">
                      {carregando ? (
                        <p className="kb-coluna__vazio">Carregando...</p>
                      ) : (
                        <>
                          {cardsColuna.map((pedido) => (
                            <article
                              key={pedido.id}
                              className="kb-pedido-card"
                              onClick={() => abrirDetalhesPedido(pedido)}
                              role="button"
                              tabIndex={0}
                              onKeyDown={(e) => {
                                if (e.key === "Enter" || e.key === " ") {
                                  abrirDetalhesPedido(pedido);
                                }
                              }}
                            >
                              <div className="kb-pedido-card__foto-wrap">
                                <img
                                  src={pedido.imagem}
                                  alt={pedido.prato}
                                  className="kb-pedido-card__foto"
                                />
                                <span className="kb-pedido-card__id">#{pedido.id}</span>
                                {pedido.solicitacao && (
                                  <span
                                    className="kb-pedido-card__alerta"
                                    title={
                                      pedido.solicitacao.tipo === "EXCLUSAO"
                                        ? "Solicitação de exclusão pendente"
                                        : "Solicitação de alteração pendente"
                                    }
                                  >
                                    !
                                  </span>
                                )}
                              </div>

                              <strong className="kb-pedido-card__prato">
                                {pedido.prato}
                              </strong>
                              <span className="kb-pedido-card__mesa">
                                {pedido.mesa} · {pedido.cliente}
                              </span>

                              <div className="kb-pedido-card__equipe">
                                <span>Garçom: {pedido.garcom.split(" ")[0]}</span>
                                <span>
                                  Cozinha:{" "}
                                  {pedido.cozinheiro
                                    ? pedido.cozinheiro.split(" ")[0]
                                    : "Não alocado"}
                                </span>
                              </div>

                              <span
                                className={`kb-pedido-card__status kb-pedido-card__status--${coluna.tema}`}
                              >
                                {pedido.statusTempo}
                              </span>

                              {pedido.notaColuna && (
                                <p className="kb-pedido-card__nota">{pedido.notaColuna}</p>
                              )}

                              {ehCaixa && pedido.status === "ENTREGUE" && (
                                <button
                                  type="button"
                                  className="kb-btn kb-btn--verde kb-pedido-card__pagar"
                                  disabled={processando}
                                  onClick={(e) => {
                                    e.stopPropagation();
                                    handleRegistrarPagamento(pedido);
                                  }}
                                  onKeyDown={(e) => e.stopPropagation()}
                                >
                                  {processando ? (
                                    "Registrando..."
                                  ) : (
                                    <>
                                      <span>Registrar pagamento</span>
                                      <strong>
                                        {entreguesPorPedido[pedido.id]
                                          ? formatarMoeda(entreguesPorPedido[pedido.id].valorTotal)
                                          : "—"}
                                      </strong>
                                    </>
                                  )}
                                </button>
                              )}
                            </article>
                          ))}

                          {cardsColuna.length === 0 && (
                            <p className="kb-coluna__vazio">Nenhum pedido nesta etapa.</p>
                          )}
                        </>
                      )}
                    </div>
                  </div>
                );
              })}
            </section>

            <p className="kb-rodape-nota">
              Sincronizado em tempo real com a cozinha e o atendimento.
            </p>
          </main>
        )}
      </div>
    </div>
  );
}