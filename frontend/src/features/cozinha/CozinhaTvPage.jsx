import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  assinarEventosTempoReal,
  consultarKanbanPedidos,
} from "../../services/pedidos.api";
import { encerrarSessaoLocal, obterSessaoAtual } from "../../services/sessao";
import "./CozinhaTvPage.css";

/* ========================
   CONSTANTES
======================== */

const PERFIS_PERMITIDOS = ["ADMINISTRADOR", "CHEF_COZINHA"];

const FRASES_CABECALHO = [
  "Uma boa operação.",
  "Uma ótima experiência.",
];

const ITENS_POR_COLUNA = 2;
const INTERVALO_ROTACAO_MS = 30000; // 30 segundos

/* ========================
   AUXILIARES
======================== */

function formatarTimer(segundos) {
  const min = String(Math.floor(segundos / 60)).padStart(2, "0");
  const seg = String(segundos % 60).padStart(2, "0");
  return `${min}:${seg}`;
}

function formatarHoraAtual() {
  const agora = new Date();
  const h = String(agora.getHours()).padStart(2, "0");
  const m = String(agora.getMinutes()).padStart(2, "0");
  return `${h}:${m}`;
}

function formatarContador(qtd) {
  return String(qtd).padStart(2, "0");
}

function obterItensVisiveisColuna(itens, indicePagina) {
  if (itens.length <= ITENS_POR_COLUNA) return itens;

  const totalPaginas = Math.ceil(itens.length / ITENS_POR_COLUNA);
  const paginaEfetiva = indicePagina % totalPaginas;
  const inicio = paginaEfetiva * ITENS_POR_COLUNA;
  const fatia = itens.slice(inicio, inicio + ITENS_POR_COLUNA);

  return fatia.length > 0 ? fatia : itens.slice(0, ITENS_POR_COLUNA);
}

function adaptarPedidoParaTv(p) {
  let coluna = null;
  if (p.status === "A_CONFIRMAR") coluna = "confirmar";
  else if (p.status === "EM_PREPARO") coluna = "preparo";
  else if (p.status === "PRONTO") coluna = "pronto";

  if (!coluna) return null;

  const observacoes = (p.itens || [])
    .map((i) => i.observacao)
    .filter(Boolean)
    .join(" · ");

  const totalSeg = Math.max(0, Number(p.tempoEsperaSegundos || 0));
  const minutosDecorridos = Math.floor(totalSeg / 60);

  return {
    id: p.idNumerico || p.id,
    coluna,
    pratoNome: p.prato,
    observacao: observacoes ? `Obs: ${observacoes}` : "",
    mesa: p.mesa,
    cliente: p.cliente,
    garcom: (p.garcom || "Atendimento").split(" ")[0],
    cozinheiro: p.cozinheiro || null,
    segundosRestantes: coluna === "confirmar" ? Math.max(0, 120 - totalSeg) : 0,
    minutosPreparo: minutosDecorridos,
    minutosPronto: minutosDecorridos,
    imagem: p.imagem,
  };
}

/* ========================
   PÁGINA
======================== */

export default function CozinhaTvPage() {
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

  const [pedidos, setPedidos] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [indiceSlide, setIndiceSlide] = useState(0); // alterna a cada 30s (0 <-> 1)
  const [horaAtual, setHoraAtual] = useState(() => formatarHoraAtual());

  const carregarPedidosTv = useCallback(async (silencioso = false) => {
    if (!silencioso) setCarregando(true);
    try {
      const listaKanban = await consultarKanbanPedidos();
      const adaptados = listaKanban
        .map(adaptarPedidoParaTv)
        .filter(Boolean);
      setPedidos(adaptados);
    } catch {
      // Mantém os cards atuais em tela se houver falha momentânea de rede
    } finally {
      if (!silencioso) setCarregando(false);
    }
  }, []);

  useEffect(() => {
    if (!temAcesso) return;
    carregarPedidosTv(false);

    const cancelarSse = assinarEventosTempoReal({
      onAtualizacao: () => carregarPedidosTv(true),
    });
    const intervaloSync = setInterval(() => carregarPedidosTv(true), 10000);

    return () => {
      cancelarSse();
      clearInterval(intervaloSync);
    };
  }, [temAcesso, carregarPedidosTv]);

  // Rotação automática a cada 30 segundos
  useEffect(() => {
    if (!temAcesso) return;
    const timerRotacao = setInterval(() => {
      setIndiceSlide((prev) => (prev === 0 ? 1 : 0));
    }, INTERVALO_ROTACAO_MS);

    return () => clearInterval(timerRotacao);
  }, [temAcesso]);

  // Atualização do relógio e contagem regressiva de 1s
  useEffect(() => {
    if (!temAcesso) return;
    const timerSegundos = setInterval(() => {
      setHoraAtual(formatarHoraAtual());
      setPedidos((lista) =>
        lista.map((p) => {
          if (p.coluna !== "confirmar" || p.segundosRestantes <= 0) return p;
          return { ...p, segundosRestantes: p.segundosRestantes - 1 };
        })
      );
    }, 1000);

    return () => clearInterval(timerSegundos);
  }, [temAcesso]);

  const pedidosConfirmar = useMemo(
    () => pedidos.filter((p) => p.coluna === "confirmar"),
    [pedidos]
  );

  const pedidosPreparo = useMemo(
    () => pedidos.filter((p) => p.coluna === "preparo"),
    [pedidos]
  );

  const pedidosPronto = useMemo(
    () => pedidos.filter((p) => p.coluna === "pronto"),
    [pedidos]
  );

  const visiveisConfirmar = useMemo(
    () => obterItensVisiveisColuna(pedidosConfirmar, indiceSlide),
    [pedidosConfirmar, indiceSlide]
  );

  const visiveisPreparo = useMemo(
    () => obterItensVisiveisColuna(pedidosPreparo, indiceSlide),
    [pedidosPreparo, indiceSlide]
  );

  const visiveisPronto = useMemo(
    () => obterItensVisiveisColuna(pedidosPronto, indiceSlide),
    [pedidosPronto, indiceSlide]
  );

  function handleSair() {
    encerrarSessaoLocal();
    navigate("/login");
  }

  if (!temAcesso) {
    return (
      <div className="tv-screen">
        <main className="tv-main">
          <section className="tv-col">
            <header className="tv-col__header">
              <h2>Acesso restrito</h2>
            </header>
            <div className="tv-col__cards">
              <p>
                Apenas perfis de <strong>Administrador</strong> ou{" "}
                <strong>Chef de cozinha</strong> podem visualizar o painel da cozinha.
              </p>
              <button type="button" onClick={handleSair}>
                Voltar ao login
              </button>
            </div>
          </section>
        </main>
      </div>
    );
  }

  return (
    <div className="tv-screen">
      {/* ===== CABEÇALHO SUPERIOR ===== */}
      <header className="tv-header">
        <div className="tv-header__brand">
          <h1>padre bueno</h1>
          <span>COZINHA / SERVIÇO DO ALMOÇO</span>
        </div>

        <div className="tv-header__right">
          <p key={indiceSlide} className="tv-header__frase">
            {FRASES_CABECALHO[indiceSlide]}
          </p>

          <div className="tv-header__clock-wrap">
            <strong className="tv-header__clock">{horaAtual}</strong>
            <span className="tv-header__live">
              <i className="tv-header__dot" />
              {carregando ? "Sincronizando" : "Ao vivo"}
            </span>
          </div>
        </div>
      </header>

      {/* ===== KANBAN DE 3 COLUNAS ===== */}
      <main className="tv-main">
        <div className="tv-board">
          {/* COLUNA 1: A CONFIRMAR */}
          <section className="tv-col tv-col--amarelo">
            <header className="tv-col__header">
              <h2>A confirmar</h2>
              <span className="tv-col__count">
                {formatarContador(pedidosConfirmar.length)}
              </span>
            </header>

            <div className="tv-col__cards">
              {visiveisConfirmar.map((pedido) => (
                <article key={pedido.id} className="tv-card">
                  <div className="tv-card__topo">
                    <span className="tv-card__id">#{pedido.id}</span>
                  </div>

                  <div className="tv-card__corpo">
                    <div className="tv-card__info">
                      <h3>{pedido.pratoNome}</h3>
                      {pedido.observacao && (
                        <p className="tv-card__obs">{pedido.observacao}</p>
                      )}
                      <strong className="tv-card__mesa">
                        {pedido.mesa} · {pedido.cliente}
                      </strong>
                      <div className="tv-card__metas">
                        <p>Garçom: {pedido.garcom}</p>
                        <p>Cozinha: Aguardando alocação</p>
                      </div>
                    </div>

                    <img
                      src={pedido.imagem}
                      alt={pedido.pratoNome}
                      className="tv-card__foto"
                    />
                  </div>

                  <div className="tv-card__status tv-card__status--amarelo">
                    {pedido.segundosRestantes > 0
                      ? `Confirma em ${formatarTimer(pedido.segundosRestantes)}`
                      : "Aguardando confirmação"}
                  </div>
                </article>
              ))}
            </div>
          </section>

          {/* COLUNA 2: EM PREPARO */}
          <section className="tv-col tv-col--azul">
            <header className="tv-col__header">
              <h2>Em preparo</h2>
              <span className="tv-col__count">
                {formatarContador(pedidosPreparo.length)}
              </span>
            </header>

            <div className="tv-col__cards">
              {visiveisPreparo.map((pedido) => (
                <article key={pedido.id} className="tv-card">
                  <div className="tv-card__topo">
                    <span className="tv-card__id">#{pedido.id}</span>
                    {pedido.cozinheiro && (
                      <span className="tv-card__chef-badge">
                        {pedido.cozinheiro.toUpperCase()}
                      </span>
                    )}
                  </div>

                  <div className="tv-card__corpo">
                    <div className="tv-card__info">
                      <h3>{pedido.pratoNome}</h3>
                      {pedido.observacao && (
                        <p className="tv-card__obs">{pedido.observacao}</p>
                      )}
                      <strong className="tv-card__mesa">
                        {pedido.mesa} · {pedido.cliente}
                      </strong>
                      <div className="tv-card__metas">
                        <p>Garçom: {pedido.garcom}</p>
                        <p>Cozinha: {pedido.cozinheiro || "Não alocado"}</p>
                      </div>
                    </div>

                    <img
                      src={pedido.imagem}
                      alt={pedido.pratoNome}
                      className="tv-card__foto"
                    />
                  </div>

                  <div className="tv-card__status tv-card__status--azul">
                    {pedido.minutosPreparo} min de preparo
                  </div>
                </article>
              ))}
            </div>
          </section>

          {/* COLUNA 3: PRONTO PARA RETIRADA */}
          <section className="tv-col tv-col--verde">
            <header className="tv-col__header">
              <h2>Pronto para retirada</h2>
              <span className="tv-col__count">
                {formatarContador(pedidosPronto.length)}
              </span>
            </header>

            <div className="tv-col__cards">
              {visiveisPronto.map((pedido) => (
                <article key={pedido.id} className="tv-card">
                  <div className="tv-card__topo">
                    <span className="tv-card__id">#{pedido.id}</span>
                    {pedido.cozinheiro && (
                      <span className="tv-card__chef-badge">
                        {pedido.cozinheiro.toUpperCase()}
                      </span>
                    )}
                  </div>

                  <div className="tv-card__corpo">
                    <div className="tv-card__info">
                      <h3>{pedido.pratoNome}</h3>
                      {pedido.observacao && (
                        <p className="tv-card__obs">{pedido.observacao}</p>
                      )}
                      <strong className="tv-card__mesa">
                        {pedido.mesa} · {pedido.cliente}
                      </strong>
                      <div className="tv-card__metas">
                        <p>Garçom: {pedido.garcom}</p>
                        <p>Cozinha: {pedido.cozinheiro || "Não alocado"}</p>
                      </div>
                    </div>

                    <img
                      src={pedido.imagem}
                      alt={pedido.pratoNome}
                      className="tv-card__foto"
                    />
                  </div>

                  <div className="tv-card__status tv-card__status--verde">
                    {pedido.minutosPronto === 0
                      ? "Pronto agora."
                      : `Pronto há ${pedido.minutosPronto} min`}
                  </div>
                </article>
              ))}
            </div>
          </section>
        </div>

        <footer className="tv-footer">
          <span>
            Painel de acompanhamento · o gestor aloca os pedidos e cada chef
            atualiza seus próprios itens.
          </span>
        </footer>
      </main>
    </div>
  );
}