import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { consultarEstatisticas } from "../../services/estatistica.api";
import { listarIngredientes } from "../../services/estoque.api";
import {
  assinarEventosTempoReal,
  consultarKanbanPedidos,
} from "../../services/pedidos.api";
import { listarPratosCardapio } from "../../services/pratos.api";
import { encerrarSessaoLocal, obterSessaoAtual } from "../../services/sessao";
import "./VisaoGeralPage.css";

/* ========================
   CONSTANTES
======================== */

const PERFIS_PERMITIDOS = ["ADMINISTRADOR", "GESTOR_PEDIDOS"];

const MENU_BASE = [
  { label: "Pedidos", icon: "pedidos", rota: "/pedidos" },
  { label: "Cardápio", icon: "cardapio", rota: "/cardapio" },
  { label: "Visão geral", icon: "visao", rota: "/visao-geral", ativo: true },
  { label: "Estoque", icon: "estoque", rota: "/estoque", apenasAdmin: true },
  { label: "Usuários", icon: "usuarios", rota: "/usuarios", apenasAdmin: true },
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

function formatarDiaCurto(isoDate) {
  if (!isoDate) return "";
  const [, mes, dia] = String(isoDate).split("-");
  return dia && mes ? `${dia}/${mes}` : String(isoDate);
}

/* ========================
   PÁGINA
======================== */

export default function VisaoGeralPage() {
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

  const [abaAtiva, setAbaAtiva] = useState("administracao");
  const [carregando, setCarregando] = useState(true);
  const [estatistica, setEstatistica] = useState(null);
  const [pedidosKanban, setPedidosKanban] = useState([]);
  const [ingredientes, setIngredientes] = useState([]);
  const [pratos, setPratos] = useState([]);

  const menuVisivel = useMemo(() => {
    if (usuario.perfil === "ADMINISTRADOR") return MENU_BASE;
    return MENU_BASE.filter((item) => !item.apenasAdmin);
  }, [usuario.perfil]);

  const carregarIndicadores = useCallback(async (silencioso = false) => {
    if (!silencioso) setCarregando(true);
    try {
      const [dadosEst, listaKanban, listaIng, listaPratos] = await Promise.all([
        consultarEstatisticas(),
        consultarKanbanPedidos().catch(() => []),
        listarIngredientes().catch(() => []),
        listarPratosCardapio().catch(() => []),
      ]);

      setEstatistica(dadosEst);
      setPedidosKanban(listaKanban);
      setIngredientes(listaIng);
      setPratos(listaPratos);
    } catch {
      // Mantém dados atuais em caso de oscilação
    } finally {
      if (!silencioso) setCarregando(false);
    }
  }, []);

  useEffect(() => {
    if (!temAcesso) return;
    carregarIndicadores(false);

    const cancelarSse = assinarEventosTempoReal({
      onAtualizacao: () => carregarIndicadores(true),
    });
    const intervalo = setInterval(() => carregarIndicadores(true), 30000);

    return () => {
      cancelarSse();
      clearInterval(intervalo);
    };
  }, [temAcesso, carregarIndicadores]);

  const kpis = useMemo(() => {
    const pedidosEncerrados = Number(estatistica?.totalPedidos ?? 0);
    const pedidosAbertos = pedidosKanban.filter((p) => p.status !== "ENCERRADO").length;
    const totalPedidosTurno = pedidosEncerrados + pedidosAbertos;

    const esperaSeg = Number(estatistica?.tempoEsperaMedioSegundos ?? 0);
    const esperaMin = Math.round(esperaSeg / 60);

    const ingredientesCriticos = ingredientes.filter(
      (i) => i.status === "critico" || i.status === "zerado"
    );

    const pratoTop = estatistica?.pratosMaisPedidos?.[0];
    const valorPratoTop = pratoTop
      ? `${pratoTop.nome}`
      : `${pratos.filter((p) => p.disponivel).length} pratos ativos`;
    const rodapePratoTop = pratoTop
      ? `${pratoTop.quantidade} porções encerradas`
      : "Cardápio disponível";

    return [
      {
        id: "pedidos-turno",
        titulo: "Pedidos no período",
        valor: String(totalPedidosTurno).padStart(2, "0"),
        rodape: `${pedidosAbertos} ainda em aberto`,
        variante: "verde-claro",
      },
      {
        id: "prato-lider",
        titulo: "Mais pedido",
        valor: valorPratoTop,
        rodape: rodapePratoTop,
        variante: "verde-escuro",
      },
      {
        id: "preparo-medio",
        titulo: "Espera média",
        valor: esperaSeg > 0 ? `${esperaMin} min` : "—",
        rodape: "Pedidos encerrados",
        variante: "amarelo",
      },
      {
        id: "ingredientes-alerta",
        titulo: "Ingredientes em alerta",
        valor: String(ingredientesCriticos.length).padStart(2, "0"),
        rodape: "Revise o estoque",
        variante: "rosa",
      },
    ];
  }, [estatistica, pedidosKanban, ingredientes, pratos]);

  const serieGrafico = useMemo(() => {
    const listaDias = estatistica?.pedidosPorDia || [];
    if (listaDias.length === 0) return [];

    const maiorQtd = Math.max(...listaDias.map((d) => d.quantidade), 0);
    return listaDias.map((d) => ({
      hora: formatarDiaCurto(d.dia),
      pedidos: d.quantidade,
      pico: maiorQtd > 0 && d.quantidade === maiorQtd,
    }));
  }, [estatistica]);

  const maxPedidos = useMemo(
    () => Math.max(...serieGrafico.map((item) => item.pedidos), 1),
    [serieGrafico]
  );

  const alertasServico = useMemo(() => {
    const lista = [];
    const criticos = ingredientes.filter(
      (i) => i.status === "critico" || i.status === "zerado"
    );

    if (criticos.length > 0) {
      const primeiro = criticos[0];
      lista.push({
        id: "01",
        tag: "01 / ESTOQUE",
        titulo:
          primeiro.status === "zerado"
            ? `${primeiro.nome} zerado no estoque.`
            : `${primeiro.nome} abaixo do mínimo.`,
        descricao:
          criticos.length > 1
            ? `Mais ${criticos.length - 1} insumo(s) precisam de reposição.`
            : "Reponha para evitar indisponibilidade no cardápio.",
      });
    } else {
      lista.push({
        id: "01",
        tag: "01 / ESTOQUE",
        titulo: "Estoque abastecido.",
        descricao: "Todos os ingredientes estão acima do nível mínimo.",
      });
    }

    const prontos = pedidosKanban.filter((p) => p.status === "PRONTO").length;
    lista.push({
      id: "02",
      tag: "02 / ATENDIMENTO",
      titulo:
        prontos > 0
          ? `${prontos} pedido(s) pronto(s) aguardando retirada.`
          : "Nenhum pedido parado no balcão.",
      descricao:
        prontos > 0
          ? "Priorize a saída com os garçons."
          : "Fluxo de entrega em dia.",
    });

    return lista;
  }, [ingredientes, pedidosKanban]);

  const setores = useMemo(() => {
    const emPreparo = pedidosKanban.filter((p) => p.status === "EM_PREPARO");
    const chefsUnicos = new Set(
      emPreparo
        .map((p) => p.cozinheiro)
        .filter(Boolean)
        .flatMap((c) => c.split(",").map((s) => s.trim()))
    );
    const prontos = pedidosKanban.filter((p) => p.status === "PRONTO").length;
    const entregues = pedidosKanban.filter((p) => p.status === "ENTREGUE").length;

    return [
      {
        nome: "Cozinha",
        detalhe: `${emPreparo.length} em preparo · ${chefsUnicos.size} cozinheiro(s)`,
      },
      {
        nome: "Atendimento",
        detalhe: `${prontos} pronto(s) para retirada`,
      },
      {
        nome: "Caixa",
        detalhe: `${entregues} mesa(s) aguardando pagamento`,
      },
    ];
  }, [pedidosKanban]);

  function handleLogout(e) {
    e.preventDefault();
    encerrarSessaoLocal();
    navigate("/login");
  }

  function handleNavegar(e, rota) {
    e.preventDefault();
    if (rota) {
      navigate(rota);
    }
  }

  if (!temAcesso) {
    return (
      <div className="vg-layout">
        <main className="vg-content">
          <section className="vg-card">
            <h3>Acesso restrito</h3>
            <p>
              Apenas perfis de <strong>Administrador</strong> ou{" "}
              <strong>Gestor de pedidos</strong> podem acessar a visão geral.
            </p>
            <button
              type="button"
              onClick={() => navigate(sessao?.rotaInicial || "/login")}
            >
              Voltar
            </button>
          </section>
        </main>
      </div>
    );
  }

  return (
    <div className="vg-layout">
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
                onClick={(e) => handleNavegar(e, item.rota)}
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

      <div className="vg-main">
        <header className="topbar">
          <span className="topbar__breadcrumb">Operação / Visão geral</span>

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

        <main className="vg-content">
          <section className="vg-banner">
            <h2>Visão geral do serviço</h2>
            <p>Os números essenciais para decidir melhor.</p>
          </section>

          <div className="vg-tabs">
            <div className="vg-tabs__left">
              <button
                type="button"
                className={`vg-tab ${abaAtiva === "pedidos" ? "vg-tab--active" : ""}`}
                onClick={() => setAbaAtiva("pedidos")}
              >
                Pedidos
              </button>
              <button
                type="button"
                className={`vg-tab ${abaAtiva === "administracao" ? "vg-tab--active" : ""}`}
                onClick={() => setAbaAtiva("administracao")}
              >
                Administração
              </button>
            </div>

            <span className="vg-badge-restrito">ACESSO RESTRITO</span>
          </div>

          <section className="vg-kpis" aria-label="Indicadores principais">
            {kpis.map((kpi) => (
              <article
                key={kpi.id}
                className={`vg-kpi-card vg-kpi-card--${kpi.variante}`}
              >
                <span className="vg-kpi-card__titulo">{kpi.titulo}</span>
                <strong className="vg-kpi-card__valor">{kpi.valor}</strong>
                <span className="vg-kpi-card__rodape">{kpi.rodape}</span>
              </article>
            ))}
          </section>

          <section className="vg-grid-meio">
            <article className="vg-card vg-ritmo">
              <header className="vg-card__header">
                <h3>Pedidos encerrados por dia</h3>
                <p>
                  {estatistica
                    ? `Período de ${formatarDiaCurto(estatistica.inicio)} a ${formatarDiaCurto(estatistica.fim)}`
                    : "Histórico consolidado do sistema"}
                </p>
              </header>

              {serieGrafico.length === 0 ? (
                <p>Nenhum pedido encerrado registrado no período.</p>
              ) : (
                <div className="vg-grafico">
                  {serieGrafico.map((item) => {
                    const alturaPercentual = Math.round((item.pedidos / maxPedidos) * 100);
                    return (
                      <div key={item.hora} className="vg-grafico__coluna">
                        <span className="vg-grafico__numero">{item.pedidos}</span>
                        <div className="vg-grafico__trilho">
                          <div
                            className={`vg-grafico__barra ${
                              item.pico ? "vg-grafico__barra--pico" : ""
                            }`}
                            style={{ height: `${alturaPercentual}%` }}
                            title={`${item.hora}: ${item.pedidos} pedido(s)`}
                          />
                        </div>
                        <span className="vg-grafico__hora">{item.hora}</span>
                      </div>
                    );
                  })}
                </div>
              )}
            </article>

            <aside className="vg-card vg-atencao">
              <header className="vg-card__header">
                <h3>Atenção ao próximo serviço</h3>
              </header>

              <div className="vg-atencao__lista">
                {alertasServico.map((alerta) => (
                  <div key={alerta.id} className="vg-atencao__item">
                    <div className="vg-atencao__texto">
                      <span className="vg-atencao__tag">{alerta.tag}</span>
                      <p>
                        {alerta.titulo}
                        <br />
                        {alerta.descricao}
                      </p>
                    </div>
                  </div>
                ))}
              </div>
            </aside>
          </section>

          <section className="vg-card vg-setores">
            <div className="vg-setores__topo">
              <h3>Por setor</h3>
              <span className="vg-tag-proposta">AO VIVO</span>
            </div>

            <div className="vg-setores__grid">
              {setores.map((setor) => (
                <div key={setor.nome} className="vg-setor-item">
                  <strong>{setor.nome}</strong>
                  <span>{setor.detalhe}</span>
                </div>
              ))}
            </div>
          </section>

          <p className="vg-rodape-nota">
            Dados sincronizados em tempo real com os módulos de Pedidos e Estoque.
          </p>
        </main>
      </div>
    </div>
  );
}