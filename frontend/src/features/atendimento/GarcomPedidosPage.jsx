import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  assinarEventosTempoReal,
  consultarKanbanPedidos,
  consultarNotificacoes,
  criarPedidoGarcom,
  marcarNotificacaoLida,
  registrarEntregaPedido,
  solicitarEdicaoPedido,
  solicitarExclusaoPedido,
} from "../../services/pedidos.api";
import { listarPratosCardapio } from "../../services/pratos.api";
import { encerrarSessaoLocal, obterSessaoAtual } from "../../services/sessao";
import "./GarcomPedidosPage.css";

/* ========================
   CONSTANTES E AUXILIARES
======================== */

const PERFIS_PERMITIDOS = ["GARCOM", "ADMINISTRADOR"];

const MESAS = Array.from({ length: 15 }, (_, idx) => {
  const num = String(idx + 1).padStart(2, "0");
  return `Mesa ${num}`;
});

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

function adaptarPedidoKanbanParaGarcom(p) {
  let statusGarcom = "confirmar";
  if (p.status === "PRONTO") statusGarcom = "pronto";
  else if (p.status === "ENTREGUE" || p.status === "ENCERRADO") statusGarcom = "entregue";
  else if (p.status === "EM_PREPARO") statusGarcom = "preparo";

  const restante =
    p.status === "A_CONFIRMAR"
      ? Math.max(0, 120 - Number(p.tempoEsperaSegundos || 0))
      : 0;

  return {
    id: p.idNumerico || Number(p.id),
    mesa: p.mesa,
    pratoId: null,
    pratoNome: p.prato,
    preco: 0,
    imagem: p.imagem,
    cliente: p.cliente,
    garcom: p.garcom || "Atendimento",
    idGarcom: p.idGarcom ?? null,
    cozinha: p.cozinheiro || "não alocado",
    status: statusGarcom,
    segundosRestantes: restante,
    solicitacao: p.solicitacao
      ? {
          tipo: p.solicitacao.tipo === "EXCLUSAO" ? "exclusao" : "edicao",
          estado: "pendente",
          detalhe: p.solicitacao.descricao,
        }
      : null,
    itens: Array.isArray(p.itens) ? p.itens : [],
    nomeComanda: p.nomeComanda || "",
    entreguePor: statusGarcom === "entregue" ? p.garcom : null,
    entregueHora: statusGarcom === "entregue" ? p.criadoEm : null,
  };
}

/* ========================
   PÁGINA
======================== */

export default function GarcomPedidosPage() {
  const navigate = useNavigate();

  const sessao = useMemo(() => obterSessaoAtual(), []);
  const garcomLogado = useMemo(() => {
    const nome = sessao?.nome || "";
    return {
      id: sessao?.id ?? null,
      nome,
      primeiroNome: nome.split(" ")[0] || "",
      perfil: sessao?.perfil || "",
      cargo: sessao?.cargoLabel || "Atendimento",
      email: sessao?.email || "atendimento@padrebueno.com.br",
      turno: "Serviço atual",
      unidade: "Restaurante e Cantina Padre Bueno",
    };
  }, [sessao]);

  const temAcesso =
    Boolean(sessao) && PERFIS_PERMITIDOS.includes(garcomLogado.perfil);

  // Navegação inferior: "pedidos" | "cardapio" | "conta"
  const [abaPrincipal, setAbaPrincipal] = useState("pedidos");

  // Estados da aba Pedidos e Cardápio
  const [pedidos, setPedidos] = useState([]);
  const [pratosCardapio, setPratosCardapio] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [erroCarga, setErroCarga] = useState("");
  const [enviando, setEnviando] = useState(false);

  const [abaFiltroPedidos, setAbaFiltroPedidos] = useState("meus"); // "meus" | "todos"
  const [bannerTopo, setBannerTopo] = useState(null);

  // Estados da aba Cardápio
  const [buscaCardapio, setBuscaCardapio] = useState("");
  const [filtroCardapio, setFiltroCardapio] = useState("todos"); // "todos" | "disponiveis"

  // Sheet: Novo pedido
  const [modalNovoAberto, setModalNovoAberto] = useState(false);
  const [pratoSelecionadoId, setPratoSelecionadoId] = useState("");
  const [mesaSelecionada, setMesaSelecionada] = useState("Mesa 02");
  const [nomeCliente, setNomeCliente] = useState("");
  const [erroFormNovo, setErroFormNovo] = useState("");

  // Sheet: Solicitar edição
  const [pedidoEdicaoId, setPedidoEdicaoId] = useState(null);
  const [textoEdicao, setTextoEdicao] = useState("");
  const [erroEdicao, setErroEdicao] = useState("");
  // Alteração que o gestor aplica com um clique ao aceitar: troca de prato e/ou novo nome do cliente.
  const [itemTrocaId, setItemTrocaId] = useState("");
  const [pratoNovoId, setPratoNovoId] = useState("");
  const [nomeClienteNovo, setNomeClienteNovo] = useState("");

  // Sheet: Solicitar exclusão
  const [pedidoExclusaoId, setPedidoExclusaoId] = useState(null);

  const carregarDados = useCallback(async (silencioso = false) => {
    if (!silencioso) setCarregando(true);
    try {
      const [listaKanban, listaPratos, notificacoes] = await Promise.all([
        consultarKanbanPedidos(),
        listarPratosCardapio(),
        consultarNotificacoes().catch(() => []),
      ]);

      setPratosCardapio(listaPratos);
      setPedidos(listaKanban.map(adaptarPedidoKanbanParaGarcom));
      setErroCarga("");

      // Verifica se há notificação de PEDIDO_PRONTO pendente
      const pronta = notificacoes.find((n) => n.tipo === "PEDIDO_PRONTO" && !n.lida);
      if (pronta) {
        const pedidoPronto = listaKanban.find(
          (p) => Number(p.idNumerico) === Number(pronta.idPedido)
        );
        setBannerTopo({
          notificacaoId: pronta.id,
          tipo: "pronto",
          pedidoId: pronta.idPedido,
          mesa: pedidoPronto?.mesa || "Salão",
          pratoNome: pedidoPronto?.prato || pronta.mensagem,
          imagem: pedidoPronto?.imagem || listaPratos[0]?.imagem || "",
        });
      }
    } catch (err) {
      // Mantém os pedidos já exibidos em caso de oscilação de rede, mas informa a falha
      // (antes o erro era engolido e a lista ficava vazia sem explicação).
      setErroCarga(err?.message || "Não foi possível carregar os pedidos.");
    } finally {
      if (!silencioso) setCarregando(false);
    }
  }, []);

  useEffect(() => {
    if (!temAcesso) return;
    carregarDados(false);

    const cancelarSse = assinarEventosTempoReal({
      onAtualizacao: () => carregarDados(true),
    });
    const intervalo = setInterval(() => carregarDados(true), 15000);

    return () => {
      cancelarSse();
      clearInterval(intervalo);
    };
  }, [temAcesso, carregarDados]);

  // Contagem regressiva do Tempo de Confirmação
  useEffect(() => {
    if (!temAcesso) return;
    const intervalo = setInterval(() => {
      setPedidos((lista) =>
        lista.map((p) => {
          if (p.status !== "confirmar" || p.segundosRestantes <= 0) return p;
          return { ...p, segundosRestantes: p.segundosRestantes - 1 };
        })
      );
    }, 1000);

    return () => clearInterval(intervalo);
  }, [temAcesso]);

  // Identifica os pedidos do garçom logado pelo id do usuário (vem no token e no kanban).
  // Comparar pelo nome falhava, pois a sessão podia guardar o login no lugar do nome.
  const meusPedidos = useMemo(
    () =>
      pedidos.filter((p) =>
        p.idGarcom != null && garcomLogado.id != null
          ? Number(p.idGarcom) === Number(garcomLogado.id)
          : p.garcom.toLowerCase() === garcomLogado.nome.toLowerCase()
      ),
    [pedidos, garcomLogado]
  );

  const pedidosExibidos = useMemo(() => {
    if (abaFiltroPedidos === "meus") return meusPedidos;
    return pedidos;
  }, [pedidos, meusPedidos, abaFiltroPedidos]);

  const entregasConcluidasCount = useMemo(
    () => meusPedidos.filter((p) => p.status === "entregue").length,
    [meusPedidos]
  );

  const pratosFiltradosCardapio = useMemo(() => {
    const termo = buscaCardapio.trim().toLowerCase();
    return pratosCardapio.filter((prato) => {
      if (filtroCardapio === "disponiveis" && !prato.disponivel) return false;
      if (!termo) return true;
      return (
        prato.nome.toLowerCase().includes(termo) ||
        (prato.descricao || "").toLowerCase().includes(termo)
      );
    });
  }, [pratosCardapio, buscaCardapio, filtroCardapio]);

  const pratoAtualModal = useMemo(
    () =>
      pratosCardapio.find((p) => p.id === Number(pratoSelecionadoId)) ||
      pratosCardapio.find((p) => p.disponivel) ||
      null,
    [pratosCardapio, pratoSelecionadoId]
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
      pratoPreSelecionado || pratosCardapio.find((p) => p.disponivel);

    if (!escolhido) return;

    setPratoSelecionadoId(escolhido.id);
    setMesaSelecionada("Mesa 02");
    setNomeCliente("");
    setErroFormNovo("");
    setModalNovoAberto(true);
  }

  async function handleEnviarNovoPedido(e) {
    e.preventDefault();
    if (enviando || !pratoAtualModal) return;

    const clienteLimpo = nomeCliente.trim();
    if (clienteLimpo.length < 2) {
      setErroFormNovo("Informe o nome do cliente antes de enviar o pedido.");
      return;
    }

    const numeroMesa = Number(mesaSelecionada.replace(/\D/g, "")) || null;
    setEnviando(true);
    setErroFormNovo("");

    try {
      const resultado = await criarPedidoGarcom({
        numeroMesa,
        nomeComanda: clienteLimpo,
        itens: [{ idPrato: pratoAtualModal.id, quantidade: 1 }],
      });

      if (resultado.fallbackLocal) {
        const novoId = Math.max(...pedidos.map((p) => p.id), 1000) + 1;
        setPedidos((lista) => [
          {
            id: novoId,
            mesa: mesaSelecionada,
            pratoId: pratoAtualModal.id,
            pratoNome: pratoAtualModal.nome,
            preco: pratoAtualModal.preco,
            imagem: pratoAtualModal.imagem,
            cliente: clienteLimpo,
            garcom: garcomLogado.nome,
            cozinha: "não alocado",
            status: "confirmar",
            segundosRestantes: 120,
            solicitacao: null,
            entreguePor: null,
            entregueHora: null,
          },
          ...lista,
        ]);
      } else {
        await carregarDados(true);
      }

      setModalNovoAberto(false);
      setAbaPrincipal("pedidos");
      setAbaFiltroPedidos("meus");
    } catch (err) {
      setErroFormNovo(err.message || "Não foi possível enviar o pedido.");
    } finally {
      setEnviando(false);
    }
  }

  /* ---- Handlers: Solicitar edição ---- */

  function abrirModalEdicao(pedido) {
    setPedidoEdicaoId(pedido.id);
    setTextoEdicao("");
    setErroEdicao("");
    setItemTrocaId(pedido.itens?.[0] ? String(pedido.itens[0].id) : "");
    setPratoNovoId("");
    setNomeClienteNovo(pedido.nomeComanda || "");
  }

  async function handleEnviarSolicitacaoEdicao(e) {
    e.preventDefault();
    if (!pedidoEmEdicao || enviando) return;

    const itemTroca = (pedidoEmEdicao.itens || []).find((i) => String(i.id) === String(itemTrocaId));
    const pratoNovo = pratosCardapio.find((p) => String(p.id) === String(pratoNovoId));
    const trocaPrato = Boolean(itemTroca && pratoNovo);
    const nomeAtual = (pedidoEmEdicao.nomeComanda || "").trim();
    const nomeNovo = nomeClienteNovo.trim();
    const trocaNome = nomeNovo.length > 0 && nomeNovo !== nomeAtual;
    const texto = textoEdicao.trim();

    if (!trocaPrato && !trocaNome && texto.length < 5) {
      setErroEdicao(
        "Escolha o novo prato, altere o nome do cliente ou descreva o que deve mudar no pedido."
      );
      return;
    }

    // A descrição resume a alteração para o gestor e para o aviso que ele recebe.
    const partes = [];
    if (trocaPrato) partes.push(`Trocar ${itemTroca.prato} por ${pratoNovo.nome}`);
    if (trocaNome) partes.push(`Nome do cliente: ${nomeAtual || "—"} → ${nomeNovo}`);
    if (texto) partes.push(texto);
    const descricao = partes.join(". ").slice(0, 500);

    setEnviando(true);
    setErroEdicao("");
    try {
      await solicitarEdicaoPedido(pedidoEmEdicao.id, descricao, {
        idItem: trocaPrato ? itemTroca.id : null,
        idPratoNovo: trocaPrato ? pratoNovo.id : null,
        nomeComandaNova: trocaNome ? nomeNovo : null,
      });
      setPedidos((lista) =>
        lista.map((p) =>
          p.id === pedidoEmEdicao.id
            ? {
                ...p,
                solicitacao: {
                  tipo: "edicao",
                  estado: "pendente",
                  detalhe: descricao,
                },
              }
            : p
        )
      );
      setPedidoEdicaoId(null);
    } catch (err) {
      setErroEdicao(err.message || "Não foi possível enviar a solicitação.");
    } finally {
      setEnviando(false);
    }
  }

  /* ---- Handlers: Solicitar exclusão ---- */

  function abrirModalExclusao(pedido) {
    setPedidoExclusaoId(pedido.id);
  }

  async function handleEnviarSolicitacaoExclusao() {
    if (!pedidoEmExclusao || enviando) return;
    setEnviando(true);
    try {
      await solicitarExclusaoPedido(
        pedidoEmExclusao.id,
        `Solicitação de exclusão do pedido #${pedidoEmExclusao.id} (${pedidoEmExclusao.pratoNome}).`
      );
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
    } catch (err) {
      alert(err.message || "Não foi possível solicitar a exclusão deste pedido.");
    } finally {
      setEnviando(false);
    }
  }

  /* ---- Handler: Registrar entrega ---- */

  async function handleRegistrarEntrega(pedido) {
    if (enviando) return;
    const hora = horaAtualFormatada();

    setEnviando(true);
    try {
      await registrarEntregaPedido(pedido.id);
    } catch (err) {
      alert(err.message || "Não foi possível registrar a entrega deste pedido.");
      return;
    } finally {
      setEnviando(false);
    }

    if (bannerTopo?.notificacaoId && Number(bannerTopo.pedidoId) === Number(pedido.id)) {
      await marcarNotificacaoLida(bannerTopo.notificacaoId).catch(() => {});
    }

    setPedidos((lista) =>
      lista.map((p) =>
        p.id === pedido.id
          ? {
              ...p,
              status: "entregue",
              entreguePor: garcomLogado.nome,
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
    encerrarSessaoLocal();
    navigate("/login");
  }

  if (!temAcesso) {
    return (
      <div className="gar-viewport">
        <div className="gar-shell">
          <main className="gar-content">
            <div className="gar-vazio">
              <h2>Acesso restrito</h2>
              <p>
                Apenas perfis de <strong>Garçom</strong> ou{" "}
                <strong>Administrador</strong> podem acessar esta área.
              </p>
              <button
                type="button"
                className="gar-btn gar-btn--primario"
                onClick={() => navigate(sessao?.rotaInicial || "/login")}
              >
                Voltar
              </button>
            </div>
          </main>
        </div>
      </div>
    );
  }

  return (
    <div className="gar-viewport">
      <div className="gar-shell">
        {/* ===== CABEÇALHO SUPERIOR ===== */}
        <header className="gar-header">
          <div className="gar-header__status-bar">
            <span className="gar-header__hora">{horaAtualFormatada()}</span>
            <span className="gar-header__ao-vivo">
              <i className="gar-header__dot" />
              {carregando ? "Sincronizando" : "Ao vivo"}
            </span>
          </div>

          <div className="gar-header__main">
            <div className="gar-header__brand">
              <h1>padre bueno</h1>
              <span>
                {garcomLogado.nome} · {garcomLogado.cargo}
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
                      : `#${bannerTopo.pedidoId} · ${garcomLogado.nome}, retire o pedido na cozinha.`}
                  </p>
                </div>
                {bannerTopo.imagem && (
                  <img
                    src={bannerTopo.imagem}
                    alt={bannerTopo.pratoNome}
                    className="gar-alerta-pronto__foto"
                  />
                )}
              </section>
            )}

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

            <section className="gar-lista">
              {carregando ? (
                <div className="gar-vazio">
                  <p>Carregando pedidos do serviço...</p>
                </div>
              ) : pedidosExibidos.length === 0 ? (
                <div className="gar-vazio">
                  <p>
                    {erroCarga
                      ? `Não foi possível carregar os pedidos: ${erroCarga}`
                      : "Nenhum pedido registrado nesta visualização."}
                  </p>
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

                        {pedido.status === "preparo" && (
                          <span className="gar-badge gar-badge--amarelo">
                            Em preparo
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

                      {pedido.status === "confirmar" && pedido.solicitacao && (
                        <>
                          <div className="gar-faixa-status gar-faixa-status--neutro">
                            Solicitação enviada
                          </div>
                          <p className="gar-card__nota">
                            Aguardando análise do gestor. O pedido ainda não foi
                            alterado nem excluído.
                          </p>
                        </>
                      )}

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

                      {pedido.status === "pronto" && (
                        <button
                          type="button"
                          className="gar-btn gar-btn--primario"
                          onClick={() => handleRegistrarEntrega(pedido)}
                        >
                          Registrar entrega
                        </button>
                      )}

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
                      <p>{prato.descricao || "Prato preparado na hora"}</p>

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
              <p className="gar-subtitulo">{garcomLogado.unidade}</p>
            </div>

            <section className="gar-conta-card">
              <div className="gar-conta-card__topo">
                <div className="gar-conta-avatar">
                  {garcomLogado.primeiroNome.charAt(0)}
                </div>
                <div>
                  <strong>{garcomLogado.nome}</strong>
                  <span>{garcomLogado.cargo}</span>
                </div>
              </div>

              <div className="gar-conta-dados">
                <div className="gar-conta-linha">
                  <span>E-mail</span>
                  <strong>{garcomLogado.email}</strong>
                </div>
                <div className="gar-conta-linha">
                  <span>Turno atual</span>
                  <strong>{garcomLogado.turno}</strong>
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
        {modalNovoAberto && pratoAtualModal && (
          <div
            className="gar-sheet-overlay"
            role="dialog"
            aria-modal="true"
            onClick={() => !enviando && setModalNovoAberto(false)}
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
                    disabled={enviando}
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
                    disabled={enviando}
                    onChange={(e) => setPratoSelecionadoId(Number(e.target.value))}
                  >
                    {pratosCardapio
                      .filter((p) => p.disponivel)
                      .map((prato) => (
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
                    disabled={enviando}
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
                    disabled={enviando}
                    onChange={(e) => {
                      setNomeCliente(e.target.value);
                      if (erroFormNovo) setErroFormNovo("");
                    }}
                  />
                </label>

                {erroFormNovo && <p className="gar-erro">{erroFormNovo}</p>}

                <div className="gar-sheet__acoes">
                  <button
                    type="button"
                    className="gar-btn gar-btn--neutro"
                    disabled={enviando}
                    onClick={() => setModalNovoAberto(false)}
                  >
                    Cancelar
                  </button>
                  <button
                    type="submit"
                    className="gar-btn gar-btn--primario"
                    disabled={enviando}
                  >
                    {enviando ? "Enviando..." : "Enviar pedido"}
                  </button>
                </div>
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
            onClick={() => !enviando && setPedidoEdicaoId(null)}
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
                    disabled={enviando}
                    onClick={() => setPedidoEdicaoId(null)}
                  >
                    Fechar
                  </button>
                </div>
                <p>
                  Pedido #{pedidoEmEdicao.id} · {pedidoEmEdicao.mesa} ·{" "}
                  {pedidoEmEdicao.pratoNome}
                </p>
              </div>

              <div className="gar-sheet__body">
                {(pedidoEmEdicao.itens || []).length > 0 && (
                  <div className="gar-campo">
                    <span>Trocar prato</span>
                    {pedidoEmEdicao.itens.length > 1 && (
                      <select
                        className="gar-select"
                        aria-label="Item a trocar"
                        value={itemTrocaId}
                        disabled={enviando}
                        onChange={(e) => {
                          setItemTrocaId(e.target.value);
                          setPratoNovoId("");
                        }}
                      >
                        {pedidoEmEdicao.itens.map((item) => (
                          <option key={item.id} value={item.id}>
                            {item.quantidade}x {item.prato}
                          </option>
                        ))}
                      </select>
                    )}
                    <select
                      className="gar-select"
                      aria-label="Novo prato"
                      value={pratoNovoId}
                      disabled={enviando}
                      onChange={(e) => {
                        setPratoNovoId(e.target.value);
                        if (erroEdicao) setErroEdicao("");
                      }}
                    >
                      <option value="">
                        Manter{" "}
                        {pedidoEmEdicao.itens.find((i) => String(i.id) === String(itemTrocaId))
                          ?.prato || "o prato atual"}
                      </option>
                      {pratosCardapio
                        .filter(
                          (p) =>
                            p.disponivel &&
                            p.nome !==
                              pedidoEmEdicao.itens.find((i) => String(i.id) === String(itemTrocaId))
                                ?.prato
                        )
                        .map((prato) => (
                          <option key={prato.id} value={prato.id}>
                            Trocar por {prato.nome}
                          </option>
                        ))}
                    </select>
                  </div>
                )}

                <label className="gar-campo">
                  <span>Nome do cliente</span>
                  <input
                    type="text"
                    className="gar-input"
                    maxLength={100}
                    placeholder="Nome de quem pediu"
                    value={nomeClienteNovo}
                    disabled={enviando}
                    onChange={(e) => {
                      setNomeClienteNovo(e.target.value);
                      if (erroEdicao) setErroEdicao("");
                    }}
                  />
                </label>

                <label className="gar-campo">
                  <span>Observação para o gestor (opcional)</span>
                  <textarea
                    className="gar-input"
                    rows={2}
                    placeholder="Ex.: Retirar cebola ou trocar acompanhamento."
                    value={textoEdicao}
                    disabled={enviando}
                    onChange={(e) => {
                      setTextoEdicao(e.target.value);
                      if (erroEdicao) setErroEdicao("");
                    }}
                  />
                </label>

                {erroEdicao && <p className="gar-erro">{erroEdicao}</p>}

                <div className="gar-sheet__acoes">
                  <button
                    type="button"
                    className="gar-btn gar-btn--neutro"
                    disabled={enviando}
                    onClick={() => setPedidoEdicaoId(null)}
                  >
                    Cancelar
                  </button>
                  <button
                    type="submit"
                    className="gar-btn gar-btn--primario"
                    disabled={enviando}
                  >
                    {enviando ? "Enviando..." : "Enviar solicitação"}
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
            onClick={() => !enviando && setPedidoExclusaoId(null)}
          >
            <div className="gar-sheet" onClick={(e) => e.stopPropagation()}>
              <div className="gar-sheet__header">
                <div className="gar-sheet__header-topo">
                  <h3>Solicitar exclusão</h3>
                  <button
                    type="button"
                    className="gar-sheet__fechar"
                    disabled={enviando}
                    onClick={() => setPedidoExclusaoId(null)}
                  >
                    Fechar
                  </button>
                </div>
                <p>
                  Pedido #{pedidoEmExclusao.id} · {pedidoEmExclusao.mesa} ·{" "}
                  {pedidoEmExclusao.pratoNome}
                </p>
              </div>

              <div className="gar-sheet__body">
                <p className="gar-card__nota">
                  A solicitação será enviada ao gestor de pedidos para aprovação
                  durante o Tempo de Confirmação.
                </p>

                <div className="gar-sheet__acoes">
                  <button
                    type="button"
                    className="gar-btn gar-btn--neutro"
                    disabled={enviando}
                    onClick={() => setPedidoExclusaoId(null)}
                  >
                    Cancelar
                  </button>
                  <button
                    type="button"
                    className="gar-btn gar-btn--perigo"
                    disabled={enviando}
                    onClick={handleEnviarSolicitacaoExclusao}
                  >
                    {enviando ? "Enviando..." : "Confirmar exclusão"}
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