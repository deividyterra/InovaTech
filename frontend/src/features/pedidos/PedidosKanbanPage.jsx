import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import "./PedidosKanbanPage.css";

/* ========================
   DADOS MOCK (trocar por pedidos.api.js)
======================== */

const PERFIS_PERMITIDOS = ["ADMINISTRADOR", "GESTOR_PEDIDOS"];

const MENU_BASE = [
  { label: "Pedidos", icon: "pedidos", rota: "/pedidos", ativo: true },
  { label: "Cardápio", icon: "cardapio", rota: "/cardapio" },
  { label: "Visão geral", icon: "visao", rota: "/visao-geral", apenasAdmin: true },
  { label: "Estoque", icon: "estoque", rota: "/estoque", apenasAdmin: true },
  { label: "Usuários", icon: "usuarios", rota: "/usuarios", apenasAdmin: true },
];

const COZINHEIROS_MOCK = [
  { id: 1, nome: "Beatriz Oliveira", pedidosAtivos: 2 },
  { id: 2, nome: "André Lima", pedidosAtivos: 2 },
];

const PRATOS_DISPONIVEIS = [
  "Salada da casa · disponível",
  "Risoto de cogumelos · disponível",
  "Filé ao molho madeira · disponível",
  "Salmão grelhado · disponível",
];

const PEDIDOS_INICIAIS = [
  {
    id: "1048",
    status: "A_CONFIRMAR",
    prato: "Risoto de cogumelos",
    mesa: "Mesa 08",
    cliente: "Ana Lima",
    garcom: "Clara Nunes",
    cozinheiro: "",
    statusTempo: "Confirma em 00:42",
    criadoEm: "12:31",
    imagem:
      "https://images.unsplash.com/photo-1633964913295-ceb43826e7c9?auto=format&fit=crop&w=400&q=80",
    solicitacao: {
      tipo: "EXCLUSAO", // "EXCLUSAO" | "EDICAO"
      autor: "Clara Nunes",
      tempo: "há 1 minuto",
      solicitadoEm: "12:32",
      descricao: "Cliente solicitou a exclusão durante o Tempo de Confirmação.",
      aviso: "O pedido não poderá ser desfeito.",
    },
  },
  {
    id: "1049",
    status: "A_CONFIRMAR",
    prato: "Salada da casa",
    mesa: "Mesa 02",
    cliente: "Bruno Luz",
    garcom: "Clara Nunes",
    cozinheiro: "",
    statusTempo: "Confirma em 01:15",
    criadoEm: "12:34",
    imagem:
      "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=400&q=80",
    solicitacao: null,
  },
  {
    id: "1043",
    status: "EM_PREPARO",
    prato: "Filé ao molho madeira",
    mesa: "Mesa 04",
    cliente: "João Melo",
    garcom: "Pedro Alves",
    cozinheiro: "Beatriz Oliveira",
    statusTempo: "12 min de preparo",
    criadoEm: "12:18",
    imagem:
      "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=400&q=80",
    solicitacao: null,
  },
  {
    id: "1045",
    status: "EM_PREPARO",
    prato: "Risoto de cogumelos",
    mesa: "Mesa 09",
    cliente: "Nina Cruz",
    garcom: "Pedro Alves",
    cozinheiro: "André Lima",
    statusTempo: "8 min de preparo",
    criadoEm: "12:22",
    imagem:
      "https://images.unsplash.com/photo-1633964913295-ceb43826e7c9?auto=format&fit=crop&w=400&q=80",
    solicitacao: {
      tipo: "EDICAO",
      autor: "Pedro Alves",
      tempo: "há 3 minutos",
      solicitadoEm: "12:25",
      descricao: "Cliente pediu para trocar o risoto por salada da casa. Manter mesa e cliente.",
      novoPratoSugerido: "Salada da casa · disponível",
    },
  },
  {
    id: "1041",
    status: "PRONTO",
    prato: "Salmão grelhado",
    mesa: "Mesa 12",
    cliente: "Sofia Reis",
    garcom: "Clara Nunes",
    cozinheiro: "André Lima",
    statusTempo: "Pronto há 2 min",
    notaColuna: "Clara avisada automaticamente",
    criadoEm: "12:05",
    imagem:
      "https://images.unsplash.com/photo-1467003909585-2f8a72700288?auto=format&fit=crop&w=400&q=80",
    solicitacao: null,
  },
  {
    id: "1037",
    status: "ENTREGUE",
    prato: "Risoto de cogumelos",
    mesa: "Mesa 03",
    cliente: "Rui Alves",
    garcom: "Pedro Alves",
    cozinheiro: "Beatriz Oliveira",
    statusTempo: "Aguardando pagamento",
    notaColuna: "Disponível no caixa para conferência e pagamento.",
    criadoEm: "11:48",
    imagem:
      "https://images.unsplash.com/photo-1633964913295-ceb43826e7c9?auto=format&fit=crop&w=400&q=80",
    solicitacao: null,
  },
  {
    id: "1032",
    status: "ENCERRADO",
    prato: "Filé ao molho madeira",
    mesa: "Mesa 06",
    cliente: "Lara Dias",
    garcom: "Clara Nunes",
    cozinheiro: "André Lima",
    statusTempo: "Pagamento confirmado",
    notaColuna: "Somente leitura. Não permite exclusão.",
    criadoEm: "11:20",
    imagem:
      "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=400&q=80",
    solicitacao: null,
  },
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

function obterUsuarioLogado() {
  try {
    const salvo = JSON.parse(localStorage.getItem("usuario") || "{}");
    const perfil = String(salvo.perfil || "GESTOR_PEDIDOS").toUpperCase();
    return {
      nome: salvo.nome || (perfil === "ADMINISTRADOR" ? "Marina Costa" : "Rafael Mendes"),
      perfil,
      cargoLabel: perfil === "ADMINISTRADOR" ? "Administrador" : "Gestor de pedidos",
    };
  } catch {
    return {
      nome: "Rafael Mendes",
      perfil: "GESTOR_PEDIDOS",
      cargoLabel: "Gestor de pedidos",
    };
  }
}

/* ========================
   COMPONENTE PRINCIPAL
======================== */

export default function PedidosKanbanPage() {
  const navigate = useNavigate();
  const usuario = useMemo(() => obterUsuarioLogado(), []);
  const temAcesso = PERFIS_PERMITIDOS.includes(usuario.perfil);

  const [pedidos, setPedidos] = useState(PEDIDOS_INICIAIS);
  const [busca, setBusca] = useState("");
  const [filtroCozinheiro, setFiltroCozinheiro] = useState("todos");
  const [apenasSolicitacoes, setApenasSolicitacoes] = useState(false);

  // Tela de detalhes do pedido (null = quadro Kanban)
  const [pedidoSelecionadoId, setPedidoSelecionadoId] = useState(null);
  const [cozinheiroForm, setCozinheiroForm] = useState("");
  const [novoPratoForm, setNovoPratoForm] = useState(PRATOS_DISPONIVEIS[0]);
  const [modoAlterarPrato, setModoAlterarPrato] = useState(false);

  // Modal de confirmação de exclusão
  const [modalExcluirAberto, setModalExcluirAberto] = useState(false);

  // Toast de notificação no canto inferior direito
  const [toastExclusao, setToastExclusao] = useState(null);

  useEffect(() => {
    if (!toastExclusao) return;
    const timer = setTimeout(() => setToastExclusao(null), 5000);
    return () => clearTimeout(timer);
  }, [toastExclusao]);

  const menuVisivel = useMemo(() => {
    if (usuario.perfil === "ADMINISTRADOR") return MENU_BASE;
    return MENU_BASE.filter((item) => !item.apenasAdmin);
  }, [usuario.perfil]);

  const pedidosFiltrados = useMemo(() => {
    const termo = busca.trim().toLowerCase();
    return pedidos.filter((p) => {
      const bateBusca =
        !termo ||
        p.mesa.toLowerCase().includes(termo) ||
        p.cliente.toLowerCase().includes(termo) ||
        p.prato.toLowerCase().includes(termo) ||
        p.id.includes(termo);

      const bateCozinheiro =
        filtroCozinheiro === "todos" || p.cozinheiro === filtroCozinheiro;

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
    localStorage.removeItem("token");
    localStorage.removeItem("usuario");
    navigate("/login");
  }

  function abrirDetalhesPedido(pedido) {
    setPedidoSelecionadoId(pedido.id);
    setCozinheiroForm(pedido.cozinheiro || "");
    setNovoPratoForm(
      pedido.solicitacao?.novoPratoSugerido || PRATOS_DISPONIVEIS[0]
    );
    setModoAlterarPrato(false);
    setModalExcluirAberto(false);
  }

  function fecharDetalhesPedido() {
    setPedidoSelecionadoId(null);
    setModoAlterarPrato(false);
    setModalExcluirAberto(false);
  }

  function handleConfirmarEnviarCozinha() {
    if (!pedidoAtual) return;
    if (!cozinheiroForm) {
      alert("Selecione um cozinheiro responsável antes de enviar para a cozinha.");
      return;
    }

    setPedidos((lista) =>
      lista.map((p) =>
        p.id === pedidoAtual.id
          ? {
              ...p,
              status: "EM_PREPARO",
              cozinheiro: cozinheiroForm,
              statusTempo: "1 min de preparo",
            }
          : p
      )
    );
    fecharDetalhesPedido();
  }

  function handleAvancarStatus(novoStatus, novoTempo) {
    if (!pedidoAtual) return;
    setPedidos((lista) =>
      lista.map((p) =>
        p.id === pedidoAtual.id
          ? { ...p, status: novoStatus, statusTempo: novoTempo }
          : p
      )
    );
    fecharDetalhesPedido();
  }

  function handleAplicarAlteracao() {
    if (!pedidoAtual) return;
    const nomePratoLimpo = novoPratoForm.split("·")[0].trim();

    setPedidos((lista) =>
      lista.map((p) =>
        p.id === pedidoAtual.id
          ? {
              ...p,
              prato: nomePratoLimpo,
              solicitacao: null,
            }
          : p
      )
    );
    setModoAlterarPrato(false);
  }

  function handleRecusarSolicitacao() {
    if (!pedidoAtual) return;
    setPedidos((lista) =>
      lista.map((p) =>
        p.id === pedidoAtual.id ? { ...p, solicitacao: null } : p
      )
    );
  }

  function confirmarExclusaoPedido() {
    if (!pedidoAtual || pedidoAtual.status === "ENCERRADO") return;

    const excluido = pedidoAtual;
    setPedidos((lista) => lista.filter((p) => p.id !== excluido.id));
    setModalExcluirAberto(false);
    setPedidoSelecionadoId(null);
    setToastExclusao({
      id: excluido.id,
      mesa: excluido.mesa,
    });
  }

  if (!temAcesso) {
    return (
      <div className="kb-bloqueado">
        <div className="kb-bloqueado__card">
          <h3>Acesso restrito</h3>
          <p>
            Apenas perfis de <strong>Administrador</strong> ou{" "}
            <strong>Gestor de pedidos</strong> podem acessar o painel de pedidos.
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
                onClick={confirmarExclusaoPedido}
              >
                Excluir pedido
              </button>
            </div>
          </div>
        </div>
      )}

      {/* ===== NOTIFICAÇÃO TOAST NO CANTO INFERIOR DIREITO ===== */}
      {toastExclusao && (
        <div className="kb-toast" role="status" aria-live="polite">
          <div className="kb-toast__corpo">
            <strong>Pedido #{toastExclusao.id} excluído</strong>
            <span>
              {toastExclusao.mesa} · O pedido foi removido da operação.
            </span>
          </div>
          <button
            type="button"
            className="kb-toast__fechar"
            aria-label="Fechar notificação"
            onClick={() => setToastExclusao(null)}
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
              Sincronizado agora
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
                    ? `Pedido #${pedidoAtual.id} · Solicitação de exclusão enviada por ${pedidoAtual.solicitacao.autor}.`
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
              {/* Card principal do pedido */}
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
                    <span>COZINHEIRO RESPONSÁVEL</span>
                    <select
                      className="kb-input"
                      value={cozinheiroForm}
                      disabled={pedidoAtual.status === "ENCERRADO"}
                      onChange={(e) => {
                        const novoCoz = e.target.value;
                        setCozinheiroForm(novoCoz);
                        setPedidos((lista) =>
                          lista.map((p) =>
                            p.id === pedidoAtual.id ? { ...p, cozinheiro: novoCoz } : p
                          )
                        );
                      }}
                    >
                      <option value="">Selecionar cozinheiro</option>
                      {COZINHEIROS_MOCK.map((c) => (
                        <option key={c.id} value={c.nome}>
                          {c.nome}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                <p className="kb-detalhes-carga">
                  {COZINHEIROS_MOCK.map(
                    (c) => `${c.nome} · ${c.pedidosAtivos} pedidos`
                  ).join(" / ")}
                </p>

                {modoAlterarPrato && pedidoAtual.status !== "ENCERRADO" && (
                  <div className="kb-alterar-box">
                    <label className="kb-campo">
                      <span>Substituir prato do pedido</span>
                      <div className="kb-alterar-box__linha">
                        <select
                          className="kb-input"
                          value={novoPratoForm}
                          onChange={(e) => setNovoPratoForm(e.target.value)}
                        >
                          {PRATOS_DISPONIVEIS.map((prato) => (
                            <option key={prato} value={prato}>
                              {prato}
                            </option>
                          ))}
                        </select>
                        <button
                          type="button"
                          className="kb-btn kb-btn--verde"
                          onClick={handleAplicarAlteracao}
                        >
                          Salvar prato
                        </button>
                      </div>
                    </label>
                  </div>
                )}

                {pedidoAtual.status !== "ENCERRADO" && (
                  <div className="kb-detalhes-acoes">
                    {pedidoAtual.status === "A_CONFIRMAR" && (
                      <button
                        type="button"
                        className="kb-btn kb-btn--verde"
                        onClick={handleConfirmarEnviarCozinha}
                      >
                        Confirmar e enviar à cozinha
                      </button>
                    )}

                    {pedidoAtual.status === "EM_PREPARO" && (
                      <button
                        type="button"
                        className="kb-btn kb-btn--verde"
                        onClick={() => handleAvancarStatus("PRONTO", "Pronto agora")}
                      >
                        Marcar como pronto
                      </button>
                    )}

                    {pedidoAtual.status === "PRONTO" && (
                      <button
                        type="button"
                        className="kb-btn kb-btn--verde"
                        onClick={() =>
                          handleAvancarStatus("ENTREGUE", "Aguardando pagamento")
                        }
                      >
                        Confirmar entrega na mesa
                      </button>
                    )}

                    {pedidoAtual.status === "ENTREGUE" && (
                      <button
                        type="button"
                        className="kb-btn kb-btn--verde"
                        onClick={() =>
                          handleAvancarStatus("ENCERRADO", "Pagamento confirmado")
                        }
                      >
                        Encerrar pedido
                      </button>
                    )}

                    <button
                      type="button"
                      className="kb-btn kb-btn--neutro"
                      onClick={() => setModoAlterarPrato((v) => !v)}
                    >
                      Alterar pedido
                    </button>

                    <button
                      type="button"
                      className="kb-btn kb-btn--vermelho"
                      onClick={() => setModalExcluirAberto(true)}
                    >
                      Excluir pedido
                    </button>
                  </div>
                )}
              </section>

              {/* Card lateral: Exclusão Pendente OU Edição Pendente */}
              {pedidoAtual.solicitacao?.tipo === "EXCLUSAO" ? (
                <aside className="kb-card kb-edicao-pendente">
                  <span className="kb-edicao-pendente__tag">EXCLUSÃO PENDENTE</span>
                  <h4>Revisar exclusão</h4>
                  <span className="kb-edicao-pendente__meta">
                    {pedidoAtual.solicitacao.autor} · {pedidoAtual.solicitacao.tempo}
                  </span>
                  <p className="kb-edicao-pendente__desc">
                    {pedidoAtual.solicitacao.descricao}
                  </p>
                  <p className="kb-edicao-pendente__subaviso">
                    {pedidoAtual.solicitacao.aviso}
                  </p>

                  <div className="kb-edicao-pendente__acoes">
                    <button
                      type="button"
                      className="kb-btn kb-btn--vermelho-solido"
                      onClick={() => setModalExcluirAberto(true)}
                    >
                      Aprovar exclusão
                    </button>
                    <button
                      type="button"
                      className="kb-btn kb-btn--neutro"
                      onClick={handleRecusarSolicitacao}
                    >
                      Recusar
                    </button>
                  </div>
                </aside>
              ) : pedidoAtual.solicitacao?.tipo === "EDICAO" ? (
                <aside className="kb-card kb-edicao-pendente">
                  <span className="kb-edicao-pendente__tag">EDIÇÃO PENDENTE</span>
                  <h4>Revisar antes de preparar</h4>
                  <span className="kb-edicao-pendente__meta">
                    {pedidoAtual.solicitacao.autor} · {pedidoAtual.solicitacao.tempo}
                  </span>
                  <p className="kb-edicao-pendente__desc">
                    {pedidoAtual.solicitacao.descricao}
                  </p>

                  <label className="kb-campo">
                    <span>Novo prato</span>
                    <select
                      className="kb-input"
                      value={novoPratoForm}
                      onChange={(e) => setNovoPratoForm(e.target.value)}
                    >
                      {PRATOS_DISPONIVEIS.map((prato) => (
                        <option key={prato} value={prato}>
                          {prato}
                        </option>
                      ))}
                    </select>
                  </label>

                  <div className="kb-edicao-pendente__acoes">
                    <button
                      type="button"
                      className="kb-btn kb-btn--verde"
                      onClick={handleAplicarAlteracao}
                    >
                      Aplicar e avisar {pedidoAtual.garcom.split(" ")[0]}
                    </button>
                    <button
                      type="button"
                      className="kb-btn kb-btn--neutro"
                      onClick={handleRecusarSolicitacao}
                    >
                      Recusar
                    </button>
                  </div>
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

            {/* Linha do tempo */}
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
                  <span>Aguardando confirmação</span>
                  <small>Tempo ilustrativo · duração a definir</small>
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
                  <small>{COZINHEIROS_MOCK.length} cozinheiros ativos</small>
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
                  {COZINHEIROS_MOCK.map((c) => (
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
                        </article>
                      ))}

                      {cardsColuna.length === 0 && (
                        <p className="kb-coluna__vazio">Nenhum pedido nesta etapa.</p>
                      )}
                    </div>
                  </div>
                );
              })}
            </section>

            <p className="kb-rodape-nota">
              Colunas propostas · tempo de confirmação ilustrativo, a definir com a
              operação.
            </p>
          </main>
        )}
      </div>
    </div>
  );
}