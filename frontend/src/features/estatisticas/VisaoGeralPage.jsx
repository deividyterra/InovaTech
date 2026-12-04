import { useState } from "react";
import { useNavigate } from "react-router-dom";
import "./VisaoGeralPage.css";

/* ========================
   DADOS INICIAIS (MOCK)
======================== */

const MENU = [
  { label: "Pedidos", icon: "pedidos", rota: "/pedidos" },
  { label: "Cardápio", icon: "cardapio", rota: "/cardapio" },
  { label: "Visão geral", icon: "visao", rota: "/visao-geral", ativo: true },
  { label: "Estoque", icon: "estoque", rota: "/estoque" },
  { label: "Usuários", icon: "usuarios", rota: "/usuarios" },
];

const KPIS = [
  {
    id: "pedidos-turno",
    titulo: "Pedidos no turno",
    valor: "48",
    rodape: "11 ainda em aberto",
    variante: "verde-claro",
  },
  {
    id: "recebido-caixa",
    titulo: "Recebido no caixa",
    valor: "R$ 2.460",
    rodape: "36 pedidos pagos",
    variante: "verde-escuro",
  },
  {
    id: "preparo-medio",
    titulo: "Preparo médio",
    valor: "18 min",
    rodape: "Acompanhe a cozinha",
    variante: "amarelo",
  },
  {
    id: "ingredientes-alerta",
    titulo: "Ingredientes em alerta",
    valor: "04",
    rodape: "Revise o estoque",
    variante: "rosa",
  },
];

const RITMO_SERVICO = [
  { hora: "11h", pedidos: 4 },
  { hora: "12h", pedidos: 9 },
  { hora: "13h", pedidos: 15, pico: true },
  { hora: "14h", pedidos: 12 },
  { hora: "15h", pedidos: 6 },
  { hora: "16h", pedidos: 3 },
];

const ALERTAS_SERVICO = [
  {
    id: "01",
    tag: "01 / ESTOQUE",
    titulo: "Cogumelos abaixo do mínimo.",
    descricao: "Reponha para manter o risoto disponível.",
    imagem:
      "https://images.unsplash.com/photo-1633964913295-ceb43826e7c9?auto=format&fit=crop&w=160&q=80",
  },
  {
    id: "02",
    tag: "02 / ATENDIMENTO",
    titulo: "3 pedidos prontos aguardando retirada.",
    descricao: "Priorize a saída com os garçons.",
  },
];

const SETORES = [
  {
    nome: "Cozinha",
    detalhe: "4 em preparo · 2 cozinheiros",
  },
  {
    nome: "Atendimento",
    detalhe: "3 prontos para retirada",
  },
  {
    nome: "Caixa",
    detalhe: "3 mesas aguardando pagamento",
  },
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
   PÁGINA
======================== */

export default function VisaoGeralPage() {
  const navigate = useNavigate();
  const [abaAtiva, setAbaAtiva] = useState("administracao");

  const maxPedidos = Math.max(...RITMO_SERVICO.map((item) => item.pedidos), 1);

  function handleLogout(e) {
    e.preventDefault();
    localStorage.removeItem("token");
    navigate("/login");
  }

  function handleNavegar(e, rota) {
    e.preventDefault();
    if (rota) {
      navigate(rota);
    }
  }

  return (
    <div className="vg-layout">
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
            {MENU.map((item) => (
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
          <span>Administrador</span>
          <a href="/login" onClick={handleLogout}>
            Sair da conta
          </a>
        </div>
      </aside>

      {/* ===== CONTEÚDO PRINCIPAL ===== */}
      <div className="vg-main">
        <header className="topbar">
          <span className="topbar__breadcrumb">Operação / Visão geral</span>

          <div className="topbar__right">
            <span className="topbar__sync">
              <i className="topbar__dot" />
              Sincronizado agora
            </span>
            <div className="topbar__user">
              <strong>Marina Costa</strong>
              <span>Administrador</span>
            </div>
          </div>
        </header>

        <main className="vg-content">
          {/* Banner superior */}
          <section className="vg-banner">
            <h2>Visão geral do serviço</h2>
            <p>Os números essenciais para decidir melhor.</p>
          </section>

          {/* Barra de abas + Badge de acesso */}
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

          {/* 4 Cards de KPIs */}
          <section className="vg-kpis" aria-label="Indicadores principais">
            {KPIS.map((kpi) => (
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

          {/* Seção intermediária: Ritmo do serviço + Atenção ao próximo serviço */}
          <section className="vg-grid-meio">
            {/* Gráfico de barras */}
            <article className="vg-card vg-ritmo">
              <header className="vg-card__header">
                <h3>Ritmo do serviço</h3>
                <p>Pedidos por horário · exemplo de visualização</p>
              </header>

              <div className="vg-grafico">
                {RITMO_SERVICO.map((item) => {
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
                          title={`${item.hora}: ${item.pedidos} pedidos`}
                        />
                      </div>
                      <span className="vg-grafico__hora">{item.hora}</span>
                    </div>
                  );
                })}
              </div>
            </article>

            {/* Card lateral de alertas */}
            <aside className="vg-card vg-atencao">
              <header className="vg-card__header">
                <h3>Atenção ao próximo serviço</h3>
              </header>

              <div className="vg-atencao__lista">
                {ALERTAS_SERVICO.map((alerta) => (
                  <div key={alerta.id} className="vg-atencao__item">
                    {alerta.imagem && (
                      <img
                        src={alerta.imagem}
                        alt={alerta.titulo}
                        className="vg-atencao__thumb"
                      />
                    )}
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

          {/* Seção inferior: Por setor */}
          <section className="vg-card vg-setores">
            <div className="vg-setores__topo">
              <h3>Por setor</h3>
              <span className="vg-tag-proposta">PROPOSTA ADICIONAL</span>
            </div>

            <div className="vg-setores__grid">
              {SETORES.map((setor) => (
                <div key={setor.nome} className="vg-setor-item">
                  <strong>{setor.nome}</strong>
                  <span>{setor.detalhe}</span>
                </div>
              ))}
            </div>
          </section>

          <p className="vg-rodape-nota">
            O indicador genérico de &ldquo;status&rdquo; ainda precisa de definição; não foi
            apresentado como métrica validada.
          </p>
        </main>
      </div>
    </div>
  );
}