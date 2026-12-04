import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import "./GarcomPedidosPage.css";

/* ========================
   DADOS MOCK (trocar por pedidos.api.js / cardapio.api.js)
======================== */

const GARCOM_LOGADO = {
  nome: "Clara Nunes",
  primeiroNome: "Clara",
  cargo: "Atendimento",
  email: "clara.nunes@padrebueno.com.br",
  turno: "Almoço · 11:00 às 16:00",
  unidade: "Restaurante e Cantina Padre Bueno",
};

const PRATOS_CARDAPIO = [
  {
    id: 1,
    nome: "Risoto de cogumelos",
    descricao: "Arroz arbóreo e cogumelos",
    preco: 48.0,
    disponivel: true,
    imagem:
      "https://images.unsplash.com/photo-1633964913295-ceb43826e7c9?auto=format&fit=crop&w=600&q=80",
  },
  {
    id: 2,
    nome: "Salmão grelhado",
    descricao: "Arroz e legumes",
    preco: 58.0,
    disponivel: true,
    imagem:
      "https://images.unsplash.com/photo-1467003909585-2f8a72700288?auto=format&fit=crop&w=600&q=80",
  },
  {
    id: 3,
    nome: "Salada da casa",
    descricao: "Folhas, cenoura e molho cítrico",
    preco: 28.0,
    disponivel: true,
    imagem:
      "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=600&q=80",
  },
  {
    id: 4,
    nome: "Bruschetta de tomate",
    descricao: "Pão artesanal e tomate",
    preco: 24.0,
    disponivel: false,
    imagem:
      "https://images.unsplash.com/photo-1572695157366-5e585ab2b69f?auto=format&fit=crop&w=600&q=80",
  },
  {
    id: 5,
    nome: "Filé ao molho madeira",
    descricao: "Filé mignon e purê rústico",
    preco: 64.0,
    disponivel: true,
    imagem:
      "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=600&q=80",
  },
];

const MESAS = Array.from({ length: 15 }, (_, idx) => {
  const num = String(idx + 1).padStart(2, "0");
  return `Mesa ${num}`;
});

const PEDIDOS_INICIAIS = [
  {
    id: 1048,
    mesa: "Mesa 08",
    pratoId: 1,
    pratoNome: "Risoto de cogumelos",
    preco: 48.0,
    imagem:
      "https://images.unsplash.com/photo-1633964913295-ceb43826e7c9?auto=format&fit=crop&w=600&q=80",
    cliente: "Ana Lima",
    garcom: "Clara",
    cozinha: "não alocado",
    status: "confirmar", // "confirmar" | "pronto" | "entregue"
    segundosRestantes: 42,
    solicitacao: null, // null | { tipo: "edicao" | "exclusao", estado: "pendente" | "aceita" | "recusada", detalhe?: string }
    entreguePor: null,
    entregueHora: null,
  },
  {
    id: 1041,
    mesa: "Mesa 12",
    pratoId: 2,
    pratoNome: "Salmão grelhado",
    preco: 58.0,
    imagem:
      "https://images.unsplash.com/photo-1467003909585-2f8a72700288?auto=format&fit=crop&w=600&q=80",
    cliente: "Sofia Reis",
    garcom: "Clara",
    cozinha: "André",
    status: "pronto",
    segundosRestantes: 0,
    solicitacao: null,
    entreguePor: null,
    entregueHora: null,
  },
  {
    id: 1039,
    mesa: "Mesa 04",
    pratoId: 5,
    pratoNome: "Filé ao molho madeira",
    preco: 64.0,
    imagem:
      "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=600&q=80",
    cliente: "Lucas Melo",
    garcom: "Mateus",
    cozinha: "André",
    status: "pronto",
    segundosRestantes: 0,
    solicitacao: null,
    entreguePor: null,
    entregueHora: null,
  },
];

/* ========================
   AUXILIARES
======================== */

function formatarPreco(valor) {
  return Number(valor).toLocaleString("pt-BR", {
    style: "currency",
    currency: "BRL",
  });
}

function formatarTimer(segundos) {
  const min = String(Math.floor(segundos / 60)).padStart(2, "0");
  const seg = String(segundos % 60).padStart(2, "0");
  return `${min}:${seg}`;
}

function horaAtualFormatada() {
  const agora = new Date();
  const h = String(agora.getHours()).padStart(2, "0");
  const m = String(agora.getMinutes()).padStart(2, "0");
  return `${h}:${m}`;
}

/* ========================
   PÁGINA
======================== */

export default function GarcomPedidosPage() {
  const navigate = useNavigate();

  // Navegação inferior: "pedidos" | "cardapio" | "conta"
  const [abaPrincipal, setAbaPrincipal] = useState("pedidos");

  // Estados da aba Pedidos
  const [pedidos, setPedidos] = useState(PEDIDOS_INICIAIS);
  const [abaFiltroPedidos, setAbaFiltroPedidos] = useState("meus"); // "meus" | "todos"
  const [bannerTopo, setBannerTopo] = useState({
    tipo: "pronto", // "pronto" | "entrega_registrada"
    pedidoId: 1041,
    mesa: "Mesa 12",
    pratoNome: "Salmão grelhado",
    imagem:
      "https://images.unsplash.com/photo-1467003909585-2f8a72700288?auto=format&fit=crop&w=600&q=80",
  });

  // Estados da aba Cardápio
  const [buscaCardapio, setBuscaCardapio] = useState("");
  const [filtroCardapio, setFiltroCardapio] = useState("todos"); // "todos" | "disponiveis"

  // Sheet: Novo pedido
  const [modalNovoAberto, setModalNovoAberto] = useState(false);
  const [pratoSelecionadoId, setPratoSelecionadoId] = useState(3);
  const [mesaSelecionada, setMesaSelecionada] = useState("Mesa 02");
  const [nomeCliente, setNomeCliente] = useState("");
  const [erroFormNovo, setErroFormNovo] = useState("");

  // Sheet: Solicitar edição
  const [pedidoEdicaoId, setPedidoEdicaoId] = useState(null);
  const [textoEdicao, setTextoEdicao] = useState("");
  const [erroEdicao, setErroEdicao] = useState("");

  // Sheet: Solicitar exclusão
  const [pedidoExclusaoId, setPedidoExclusaoId] = useState(null);

  // Contagem regressiva do Tempo de Confirmação
  useEffect(() => {
    const intervalo = setInterval(() => {
      setPedidos((lista) =>
        lista.map((p) => {
          if (p.status !== "confirmar" || p.segundosRestantes <= 0) return p;
          return { ...p, segundosRestantes: p.segundosRestantes - 1 };
        })
      );
    }, 1000);

    return () => clearInterval(intervalo);
  }, []);

  const meusPedidos = useMemo(
    () => pedidos.filter((p) => p.garcom === GARCOM_LOGADO.primeiroNome),
    [pedidos]
  );

  const pedidosExibidos = useMemo(() => {
    if (abaFiltroPedidos === "meus") return meusPedidos;
    return pedidos;
  }, [pedidos, meusPedidos, abaFiltroPedidos]);

  const entregasConcluidasCount = useMemo(
    () =>
      meusPedidos.filter((p) => p.status === "entregue").length,
    [meusPedidos]
  );

  const pratosFiltradosCardapio = useMemo(() => {
    const termo = buscaCardapio.trim().toLowerCase();
    return PRATOS_CARDAPIO.filter((prato) => {
      if (filtroCardapio === "disponiveis" && !prato.disponivel) return false;
      if (!termo) return true;
      return (
        prato.nome.toLowerCase().includes(termo) ||
        prato.descricao.toLowerCase().includes(termo)
      );
    });
  }, [buscaCardapio, filtroCardapio]);

  const pratoAtualModal = useMemo(
    () =>
      PRATOS_CARDAPIO.find((p) => p.id === Number(pratoSelecionadoId)) ||
      PRATOS_CARDAPIO.find((p) => p.disponivel),
    [pratoSelecionadoId]
  );

  const pedidoEmEdicao = useMemo(
    () => pedidos.find((p) => p.id === pedidoEdicaoId) || null,
    [pedidos, pedidoEdicaoId]
  );

  const pedidoEmExclusao = useMemo(
    () => pedidos.find((p) => p.id === pedidoExclusaoId) || null,
    [pedidos, pedidoExclusaoId]
  );

  /* ---- Handlers: Novo pedido ---- */

  function abrirModalNovo(pratoPreSelecionado) {
    const escolhido =
      pratoPreSelecionado ||
      PRATOS_CARDAPIO.find((p) => p.id === 3) ||
      PRATOS_CARDAPIO.find((p) => p.disponivel);

    setPratoSelecionadoId(escolhido.id);
    setMesaSelecionada("Mesa 02");
    setNomeCliente("");
    setErroFormNovo("");
    setModalNovoAberto(true);
  }

  function handleEnviarNovoPedido(e) {
    e.preventDefault();
    const clienteLimpo = nomeCliente.trim();

    if (clienteLimpo.length < 2) {
      setErroFormNovo("Informe o nome do cliente antes de enviar o pedido.");
      return;
    }

    const novoId = Math.max(...pedidos.map((p) => p.id), 1048) + 1;
    const novoPedido = {
      id: novoId,
      mesa: mesaSelecionada,
      pratoId: pratoAtualModal.id,
      pratoNome: pratoAtualModal.nome,
      preco: pratoAtualModal.preco,
      imagem: pratoAtualModal.imagem,
      cliente: clienteLimpo,
      garcom: GARCOM_LOGADO.primeiroNome,
      cozinha: "não alocado",
      status: "confirmar",
      segundosRestantes: 60,
      solicitacao: null,
      entreguePor: null,
      entregueHora: null,
    };

    setPedidos((lista) => [novoPedido, ...lista]);
    setModalNovoAberto(false);
    setAbaPrincipal("pedidos");
    setAbaFiltroPedidos("meus");
  }

  /* ---- Handlers: Solicitar edição ---- */

  function abrirModalEdicao(pedido) {
    setPedidoEdicaoId(pedido.id);
    setTextoEdicao("");
    setErroEdicao("");
  }

  function handleEnviarSolicitacaoEdicao(e) {
    e.preventDefault();
    if (!pedidoEmEdicao) return;

    if (textoEdicao.trim().length < 5) {
      setErroEdicao("Descreva o que deve mudar no pedido para o gestor revisar.");
      return;
    }

    setPedidos((lista) =>
      lista.map((p) =>
        p.id === pedidoEmEdicao.id
          ? {
              ...p,
              solicitacao: {
                tipo: "edicao",
                estado: "pendente",
                detalhe: textoEdicao.trim(),
              },
            }
          : p
      )
    );
    setPedidoEdicaoId(null);
  }

  /* ---- Handlers: Solicitar exclusão ---- */

  function abrirModalExclusao(pedido) {
    setPedidoExclusaoId(pedido.id);
  }

  function handleEnviarSolicitacaoExclusao() {
    if (!pedidoEmExclusao) return;

    setPedidos((lista) =>
      lista.map((p) =>
        p.id === pedidoEmExclusao.id
          ? {
              ...p,
              solicitacao: {
                tipo: "exclusao",
                estado: "pendente",
              },
            }
          : p
      )
    );
    setPedidoExclusaoId(null);
  }

  /* ---- Simulação do retorno do gestor (aceitar / recusar solicitação) ---- */

  function handleRespostaGestor(pedidoId, decisao) {
    setPedidos((lista) =>
      lista.flatMap((p) => {
        if (p.id !== pedidoId || !p.solicitacao) return [p];

        if (decisao === "aceita" && p.solicitacao.tipo === "exclusao") {
          return [];
        }

        return [
          {
            ...p,
            solicitacao: {
              ...p.solicitacao,
              estado: decisao, // "aceita" | "recusada"
            },
          },
        ];
      })
    );
  }

  /* ---- Handler: Registrar entrega ---- */

  function handleRegistrarEntrega(pedido) {
    const hora = horaAtualFormatada();

    setPedidos((lista) =>
      lista.map((p) =>
        p.id === pedido.id
          ? {
              ...p,
              status: "entregue",
              entreguePor: GARCOM_LOGADO.nome,
              entregueHora: hora,
            }
          : p
      )
    );

    setBannerTopo({
      tipo: "entrega_registrada",
      pedidoId: pedido.id,
      mesa: pedido.mesa,
      pratoNome: pedido.pratoNome,
      imagem: pedido.imagem,
    });
  }

  function handleLogout() {
    localStorage.removeItem("token");
    localStorage.removeItem("usuario");
    navigate("/login");
  }

  return (
    <div className="gar-viewport">
      <div className="gar-shell">
        {/* ===== CABEÇALHO SUPERIOR ===== */}
        <header className="gar-header">
          <div className="gar-header__status-bar">
            <span className="gar-header__hora">9:41</span>
            <span className="gar-header__ao-vivo">
              <i className="gar-header__dot" />
              Ao vivo
            </span>
          </div>

          <div className="gar-header__main">
            <div className="gar-header__brand">
              <h1>padre bueno</h1>
              <span>
                {GARCOM_LOGADO.nome} · {GARCOM_LOGADO.cargo}
              </span>
            </div>

            <button
              type="button"
              className="gar-header__menu-btn"
              onClick={() =>
                setAbaPrincipal((atual) => (atual === "conta" ? "pedidos" : "conta"))
              }
            >
              Menu
            </button>
          </div>
        </header>

        {/* ===== ABA 1: PEDIDOS ===== */}
        {abaPrincipal === "pedidos" && (
          <main className="gar-content">
            <h2 className="gar-titulo">Seu serviço, em dia.</h2>

            {/* Banner superior dinâmico (Pedido pronto / Entrega registrada) */}
            {bannerTopo && (
              <section className="gar-alerta-pronto">
                <div className="gar-alerta-pronto__texto">
                  <span className="gar-alerta-pronto__tag">
                    {bannerTopo.tipo === "entrega_registrada"
                      ? "ENTREGA REGISTRADA"
                      : "PEDIDO PRONTO · AGORA"}
                  </span>
                  <strong>
                    {bannerTopo.mesa} · {bannerTopo.pratoNome}
                  </strong>
                  <p>
                    {bannerTopo.tipo === "entrega_registrada"
                      ? `Pedido #${bannerTopo.pedidoId} marcado como Entregue.`
                      : `#${bannerTopo.pedidoId} · ${GARCOM_LOGADO.nome}, retire o pedido na cozinha.`}
                  </p>
                </div>
                <img
                  src={bannerTopo.imagem}
                  alt={bannerTopo.pratoNome}
                  className="gar-alerta-pronto__foto"
                />
              </section>
            )}

            {/* Abas de filtro */}
            <div className="gar-tabs">
              <button
                type="button"
                className={`gar-tab ${
                  abaFiltroPedidos === "meus" ? "gar-tab--ativa" : ""
                }`}
                onClick={() => setAbaFiltroPedidos("meus")}
              >
                Meus pedidos · {meusPedidos.length}
              </button>
              <button
                type="button"
                className={`gar-tab ${
                  abaFiltroPedidos === "todos" ? "gar-tab--ativa" : ""
                }`}
                onClick={() => setAbaFiltroPedidos("todos")}
              >
                Todos os pedidos
              </button>
            </div>

            {/* Lista de cards de pedidos */}
            <section className="gar-lista">
              {pedidosExibidos.length === 0 ? (
                <div className="gar-vazio">
                  <p>Nenhum pedido registrado nesta visualização.</p>
                </div>
              ) : (
                pedidosExibidos.map((pedido) => {
                  const prazoEncerrado =
                    pedido.status === "confirmar" && pedido.segundosRestantes <= 0;

                  return (
                    <article key={pedido.id} className="gar-card">
                      <div className="gar-card__topo">
                        <span className="gar-card__codigo">
                          #{pedido.id} · {pedido.mesa}
                        </span>

                        {pedido.status === "confirmar" && !prazoEncerrado && (
                          <span className="gar-badge gar-badge--amarelo">
                            A confirmar · {formatarTimer(pedido.segundosRestantes)}
                          </span>
                        )}

                        {pedido.status === "confirmar" && prazoEncerrado && (
                          <span className="gar-badge gar-badge--cinza">
                            Prazo encerrado
                          </span>
                        )}

                        {pedido.status === "pronto" && (
                          <span className="gar-badge gar-badge--verde">Pronto</span>
                        )}

                        {pedido.status === "entregue" && (
                          <span className="gar-badge gar-badge--verde">Entregue</span>
                        )}
                      </div>

                      <div className="gar-card__corpo">
                        <img
                          src={pedido.imagem}
                          alt={pedido.pratoNome}
                          className="gar-card__foto"
                        />
                        <div className="gar-card__info">
                          <strong>{pedido.pratoNome}</strong>
                          <span>{pedido.cliente}</span>
                        </div>
                      </div>

                      <p className="gar-card__meta">
                        Garçom: {pedido.garcom} · Cozinha: {pedido.cozinha}
                      </p>

                      {/* Estado 1: A confirmar com solicitação já enviada */}
                      {pedido.status === "confirmar" && pedido.solicitacao && (
                        <>
                          {pedido.solicitacao.estado === "pendente" && (
                            <>
                              <div className="gar-faixa-status gar-faixa-status--neutro">
                                Solicitação enviada
                              </div>
                              <p className="gar-card__nota">
                                Aguardando análise do gestor. O pedido ainda não foi
                                alterado nem excluído.
                              </p>
                              <div className="gar-simulador-gestor">
                                <span>Simular resposta do gestor:</span>
                                <button
                                  type="button"
                                  onClick={() =>
                                    handleRespostaGestor(pedido.id, "aceita")
                                  }
                                >
                                  Aceitar
                                </button>
                                <button
                                  type="button"
                                  onClick={() =>
                                    handleRespostaGestor(pedido.id, "recusada")
                                  }
                                >
                                  Recusar
                                </button>
                              </div>
                            </>
                          )}

                          {pedido.solicitacao.estado === "aceita" && (
                            <>
                              <div className="gar-faixa-status gar-faixa-status--verde">
                                Solicitação de edição aceita pelo gestor
                              </div>
                              <p className="gar-card__nota">
                                Alteração aplicada: "{pedido.solicitacao.detalhe}".
                              </p>
                            </>
                          )}

                          {pedido.solicitacao.estado === "recusada" && (
                            <>
                              <div className="gar-faixa-status gar-faixa-status--vermelho">
                                Solicitação recusada pelo gestor
                              </div>
                              <p className="gar-card__nota">
                                O pedido original foi mantido sem alterações.
                              </p>
                            </>
                          )}
                        </>
                      )}

                      {/* Estado 2: A confirmar dentro do prazo (sem solicitação ainda) */}
                      {pedido.status === "confirmar" &&
                        !pedido.solicitacao &&
                        !prazoEncerrado && (
                          <>
                            <p className="gar-card__nota">
                              Disponível durante o Tempo de Confirmação.
                            </p>
                            <div className="gar-card__acoes-duplas">
                              <button
                                type="button"
                                className="gar-btn gar-btn--neutro"
                                onClick={() => abrirModalEdicao(pedido)}
                              >
                                Solicitar edição
                              </button>
                              <button
                                type="button"
                                className="gar-btn gar-btn--perigo"
                                onClick={() => abrirModalExclusao(pedido)}
                              >
                                Solicitar exclusão
                              </button>
                            </div>
                          </>
                        )}

                      {/* Estado 3: Tempo de Confirmação encerrado */}
                      {pedido.status === "confirmar" &&
                        !pedido.solicitacao &&
                        prazoEncerrado && (
                          <>
                            <div className="gar-faixa-status gar-faixa-status--neutro">
                              Tempo de Confirmação encerrado
                            </div>
                            <p className="gar-card__nota">
                              Não é mais possível solicitar edição ou exclusão.
                            </p>
                          </>
                        )}

                      {/* Estado 4: Pronto para entrega */}
                      {pedido.status === "pronto" && (
                        <button
                          type="button"
                          className="gar-btn gar-btn--primario"
                          onClick={() => handleRegistrarEntrega(pedido)}
                        >
                          Registrar entrega
                        </button>
                      )}

                      {/* Estado 5: Entrega já registrada */}
                      {pedido.status === "entregue" && (
                        <div className="gar-faixa-status gar-faixa-status--neutro">
                          Entregue por {pedido.entreguePor} · {pedido.entregueHora}
                        </div>
                      )}
                    </article>
                  );
                })
              )}
            </section>

            <button
              type="button"
              className="gar-btn-novo"
              onClick={() => abrirModalNovo()}
            >
              + Novo pedido
            </button>
          </main>
        )}

        {/* ===== ABA 2: CARDÁPIO DA CASA ===== */}
        {abaPrincipal === "cardapio" && (
          <main className="gar-content">
            <div className="gar-cardapio-topo">
              <h2 className="gar-titulo">Cardápio da casa</h2>
              <p className="gar-subtitulo">
                Disponibilidade atualizada em tempo real.
              </p>
            </div>

            <input
              type="search"
              className="gar-busca"
              placeholder="Buscar prato"
              value={buscaCardapio}
              onChange={(e) => setBuscaCardapio(e.target.value)}
            />

            <div className="gar-tabs">
              <button
                type="button"
                className={`gar-tab ${
                  filtroCardapio === "todos" ? "gar-tab--ativa" : ""
                }`}
                onClick={() => setFiltroCardapio("todos")}
              >
                Todos
              </button>
              <button
                type="button"
                className={`gar-tab ${
                  filtroCardapio === "disponiveis" ? "gar-tab--ativa" : ""
                }`}
                onClick={() => setFiltroCardapio("disponiveis")}
              >
                Disponíveis
              </button>
            </div>

            <section className="gar-lista">
              {pratosFiltradosCardapio.length === 0 ? (
                <div className="gar-vazio">
                  <p>Nenhum prato encontrado para esta busca.</p>
                </div>
              ) : (
                pratosFiltradosCardapio.map((prato) => (
                  <article
                    key={prato.id}
                    className={`gar-prato-card ${
                      !prato.disponivel ? "gar-prato-card--indisponivel" : ""
                    }`}
                    onClick={() => {
                      if (prato.disponivel) abrirModalNovo(prato);
                    }}
                  >
                    <img
                      src={prato.imagem}
                      alt={prato.nome}
                      className="gar-prato-card__foto"
                    />

                    <div className="gar-prato-card__corpo">
                      <strong>{prato.nome}</strong>
                      <p>{prato.descricao}</p>

                      <div className="gar-prato-card__rodape">
                        <span>{formatarPreco(prato.preco)}</span>
                        <span
                          className={`gar-badge ${
                            prato.disponivel
                              ? "gar-badge--verde"
                              : "gar-badge--vermelho"
                          }`}
                        >
                          {prato.disponivel ? "Disponível" : "Indisponível"}
                        </span>
                      </div>
                    </div>
                  </article>
                ))
              )}
            </section>

            <p className="gar-rodape-nota">
              Pratos indisponíveis não podem ser pedidos.
            </p>
          </main>
        )}

        {/* ===== ABA 3: CONTA DO GARÇOM ===== */}
        {abaPrincipal === "conta" && (
          <main className="gar-content">
            <div className="gar-cardapio-topo">
              <h2 className="gar-titulo">Minha conta</h2>
              <p className="gar-subtitulo">{GARCOM_LOGADO.unidade}</p>
            </div>

            <section className="gar-conta-card">
              <div className="gar-conta-card__topo">
                <div className="gar-conta-avatar">
                  {GARCOM_LOGADO.primeiroNome.charAt(0)}
                </div>
                <div>
                  <strong>{GARCOM_LOGADO.nome}</strong>
                  <span>{GARCOM_LOGADO.cargo}</span>
                </div>
              </div>

              <div className="gar-conta-dados">
                <div className="gar-conta-linha">
                  <span>E-mail</span>
                  <strong>{GARCOM_LOGADO.email}</strong>
                </div>
                <div className="gar-conta-linha">
                  <span>Turno atual</span>
                  <strong>{GARCOM_LOGADO.turno}</strong>
                </div>
                <div className="gar-conta-linha">
                  <span>Status da sessão</span>
                  <span className="gar-badge gar-badge--verde">Ativo no salão</span>
                </div>
              </div>
            </section>

            <section className="gar-conta-metricas">
              <div className="gar-conta-metrica">
                <span>Meus pedidos no turno</span>
                <strong>{meusPedidos.length}</strong>
              </div>
              <div className="gar-conta-metrica">
                <span>Entregas registradas</span>
                <strong>{entregasConcluidasCount}</strong>
              </div>
            </section>

            <button
              type="button"
              className="gar-btn-sair"
              onClick={handleLogout}
            >
              Sair da conta
            </button>
          </main>
        )}

        {/* ===== NAVEGAÇÃO INFERIOR ===== */}
        <nav className="gar-bottom-nav" aria-label="Navegação do garçom">
          <button
            type="button"
            className={`gar-bottom-nav__item ${
              abaPrincipal === "pedidos" ? "gar-bottom-nav__item--ativo" : ""
            }`}
            onClick={() => setAbaPrincipal("pedidos")}
          >
            Pedidos
          </button>
          <button
            type="button"
            className={`gar-bottom-nav__item ${
              abaPrincipal === "cardapio" ? "gar-bottom-nav__item--ativo" : ""
            }`}
            onClick={() => setAbaPrincipal("cardapio")}
          >
            Cardápio
          </button>
          <button
            type="button"
            className={`gar-bottom-nav__item ${
              abaPrincipal === "conta" ? "gar-bottom-nav__item--ativo" : ""
            }`}
            onClick={() => setAbaPrincipal("conta")}
          >
            Conta
          </button>
        </nav>

        {/* ===== SHEET 1: NOVO PEDIDO ===== */}
        {modalNovoAberto && (
          <div
            className="gar-sheet-overlay"
            role="dialog"
            aria-modal="true"
            onClick={() => setModalNovoAberto(false)}
          >
            <form
              className="gar-sheet"
              onClick={(e) => e.stopPropagation()}
              onSubmit={handleEnviarNovoPedido}
              noValidate
            >
              <div className="gar-sheet__header">
                <div className="gar-sheet__header-topo">
                  <h3>Novo pedido</h3>
                  <button
                    type="button"
                    className="gar-sheet__fechar"
                    onClick={() => setModalNovoAberto(false)}
                  >
                    Fechar
                  </button>
                </div>
                <p>Selecione um prato cadastrado no cardápio.</p>
              </div>

              <div className="gar-sheet__body">
                <label className="gar-campo">
                  <span>Prato</span>
                  <select
                    className="gar-select"
                    value={pratoSelecionadoId}
                    onChange={(e) => setPratoSelecionadoId(Number(e.target.value))}
                  >
                    {PRATOS_CARDAPIO.filter((p) => p.disponivel).map((prato) => (
                      <option key={prato.id} value={prato.id}>
                        {prato.nome}
                      </option>
                    ))}
                  </select>
                </label>

                <div className="gar-prato-preview">
                  <img
                    src={pratoAtualModal.imagem}
                    alt={pratoAtualModal.nome}
                    className="gar-prato-preview__foto"
                  />
                  <div className="gar-prato-preview__status">
                    Ingredientes em estoque
                  </div>
                </div>

                <label className="gar-campo">
                  <span>Mesa</span>
                  <select
                    className="gar-select"
                    value={mesaSelecionada}
                    onChange={(e) => setMesaSelecionada(e.target.value)}
                  >
                    {MESAS.map((mesa) => (
                      <option key={mesa} value={mesa}>
                        {mesa}
                      </option>
                    ))}
                  </select>
                </label>

                <label className="gar-campo">
                  <span>Nome do cliente</span>
                  <input
                    type="text"
                    className="gar-input"
                    placeholder="Bruno Luz"
                    value={nomeCliente}
                    onChange={(e) => {
                      setNomeCliente(e.target.value);
                      if (erroFormNovo) setErroFormNovo("");
                    }}
                  />
                </label>

                {erroFormNovo && <p className="gar-erro-msg">{erroFormNovo}</p>}

                <p className="gar-sheet__solicitante">
                  Solicitante: {GARCOM_LOGADO.nome} · registro automático
                </p>

                <div className="gar-sheet__aviso-box">
                  O pedido aguardará confirmação do gestor. Nesse período, você pode
                  solicitar edição ou exclusão.
                </div>

                <button type="submit" className="gar-sheet__submit">
                  Enviar pedido · {formatarPreco(pratoAtualModal.preco)}
                </button>

                <p className="gar-sheet__rodape-nota">
                  Estoque conferido novamente ao enviar.
                </p>
              </div>
            </form>
          </div>
        )}

        {/* ===== SHEET 2: SOLICITAR EDIÇÃO ===== */}
        {pedidoEmEdicao && (
          <div
            className="gar-sheet-overlay"
            role="dialog"
            aria-modal="true"
            onClick={() => setPedidoEdicaoId(null)}
          >
            <form
              className="gar-sheet"
              onClick={(e) => e.stopPropagation()}
              onSubmit={handleEnviarSolicitacaoEdicao}
              noValidate
            >
              <div className="gar-sheet__header">
                <div className="gar-sheet__header-topo">
                  <h3>Solicitar edição</h3>
                  <button
                    type="button"
                    className="gar-sheet__fechar"
                    onClick={() => setPedidoEdicaoId(null)}
                  >
                    Fechar
                  </button>
                </div>
                <p>
                  #{pedidoEmEdicao.id} · {pedidoEmEdicao.mesa} ·{" "}
                  {pedidoEmEdicao.cliente}
                </p>
              </div>

              <div className="gar-sheet__body">
                <div className="gar-sheet__status-barra">
                  A confirmar · {formatarTimer(pedidoEmEdicao.segundosRestantes)}
                </div>

                <label className="gar-campo">
                  <span>O que deve mudar?</span>
                  <textarea
                    className="gar-textarea"
                    rows={3}
                    placeholder="Cliente pediu para trocar o risoto por salada da casa. Manter mesa e cliente."
                    value={textoEdicao}
                    onChange={(e) => {
                      setTextoEdicao(e.target.value);
                      if (erroEdicao) setErroEdicao("");
                    }}
                  />
                </label>

                {erroEdicao && <p className="gar-erro-msg">{erroEdicao}</p>}

                <p className="gar-sheet__rodape-nota">
                  A edição só será aplicada após a revisão do gestor.
                </p>

                <div className="gar-sheet__acoes-rodape">
                  <button
                    type="button"
                    className="gar-btn-outline"
                    onClick={() => setPedidoEdicaoId(null)}
                  >
                    Cancelar
                  </button>
                  <button
                    type="submit"
                    className="gar-btn-confirmar gar-btn-confirmar--verde"
                  >
                    Enviar solicitação
                  </button>
                </div>
              </div>
            </form>
          </div>
        )}

        {/* ===== SHEET 3: SOLICITAR EXCLUSÃO ===== */}
        {pedidoEmExclusao && (
          <div
            className="gar-sheet-overlay"
            role="dialog"
            aria-modal="true"
            onClick={() => setPedidoExclusaoId(null)}
          >
            <div className="gar-sheet" onClick={(e) => e.stopPropagation()}>
              <div className="gar-sheet__header">
                <div className="gar-sheet__header-topo">
                  <h3>Solicitar exclusão</h3>
                  <button
                    type="button"
                    className="gar-sheet__fechar"
                    onClick={() => setPedidoExclusaoId(null)}
                  >
                    Fechar
                  </button>
                </div>
                <p>
                  #{pedidoEmExclusao.id} · {pedidoEmExclusao.mesa} ·{" "}
                  {pedidoEmExclusao.cliente}
                </p>
              </div>

              <div className="gar-sheet__body">
                <div className="gar-sheet__status-barra">
                  A confirmar · {formatarTimer(pedidoEmExclusao.segundosRestantes)}
                </div>

                <div className="gar-sheet__exclusao-info">
                  <strong>Pedido: {pedidoEmExclusao.pratoNome}</strong>
                  <p>
                    O pedido <strong>não</strong> será excluído agora. O gestor
                    receberá a solicitação e decidirá se deve excluí-lo.
                  </p>
                </div>

                <div className="gar-sheet__acoes-rodape">
                  <button
                    type="button"
                    className="gar-btn-outline"
                    onClick={() => setPedidoExclusaoId(null)}
                  >
                    Cancelar
                  </button>
                  <button
                    type="button"
                    className="gar-btn-confirmar gar-btn-confirmar--vermelho"
                    onClick={handleEnviarSolicitacaoExclusao}
                  >
                    Enviar solicitação
                  </button>
                </div>
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}