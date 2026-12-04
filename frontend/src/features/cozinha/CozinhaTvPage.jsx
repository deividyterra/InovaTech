import { useEffect, useMemo, useState } from "react";
import "./CozinhaTvPage.css";

/* ========================
   DADOS MOCK (trocar por pedidos.api.js / websocket)
======================== */

const PEDIDOS_COZINHA_INICIAIS = [
  // Coluna 1: A confirmar (2 itens -> mantém os mesmos nas 2 páginas)
  {
    id: 1048,
    coluna: "confirmar",
    pratoNome: "Risoto de cogumelos",
    observacao: "",
    mesa: "Mesa 08",
    cliente: "Ana Lima",
    garcom: "Clara",
    cozinheiro: null,
    segundosRestantes: 42,
    imagem:
      "https://images.unsplash.com/photo-1633964913295-ceb43826e7c9?auto=format&fit=crop&w=600&q=80",
  },
  {
    id: 1049,
    coluna: "confirmar",
    pratoNome: "Salada da casa",
    observacao: "",
    mesa: "Mesa 02",
    cliente: "Bruno Luz",
    garcom: "Clara",
    cozinheiro: null,
    segundosRestantes: 75,
    imagem:
      "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=600&q=80",
  },

  // Coluna 2: Em preparo (4 itens -> página 1 mostra 2, página 2 mostra os outros 2)
  {
    id: 1045,
    coluna: "preparo",
    pratoNome: "Risoto de cogumelos",
    observacao: "",
    mesa: "Mesa 09",
    cliente: "Nina Cruz",
    garcom: "Pedro",
    cozinheiro: "André Lima",
    minutosPreparo: 9,
    imagem:
      "https://images.unsplash.com/photo-1633964913295-ceb43826e7c9?auto=format&fit=crop&w=600&q=80",
  },
  {
    id: 1043,
    coluna: "preparo",
    pratoNome: "Filé ao molho madeira",
    observacao: "",
    mesa: "Mesa 04",
    cliente: "João Melo",
    garcom: "Pedro",
    cozinheiro: "Beatriz Oliveira",
    minutosPreparo: 12,
    imagem:
      "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=600&q=80",
  },
  {
    id: 1013,
    coluna: "preparo",
    pratoNome: "Filé com Fritas",
    observacao: "Obs: Sem alface e tomate",
    mesa: "Mesa 07",
    cliente: "Alice Araújo",
    garcom: "Pedro",
    cozinheiro: "André Lima",
    minutosPreparo: 4,
    imagem:
      "https://images.unsplash.com/photo-1600891964092-4316c288032e?auto=format&fit=crop&w=600&q=80",
  },
  {
    id: 1022,
    coluna: "preparo",
    pratoNome: "Prato Executivo 1",
    observacao: "",
    mesa: "Mesa 07",
    cliente: "Letícia Campos",
    garcom: "Clara",
    cozinheiro: "Beatriz Oliveira",
    minutosPreparo: 4,
    imagem:
      "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=600&q=80",
  },

  // Coluna 3: Pronto para retirada (3 itens -> página 1 mostra 2, página 2 mostra o 3º)
  {
    id: 1041,
    coluna: "pronto",
    pratoNome: "Salmão grelhado",
    observacao: "",
    mesa: "Mesa 12",
    cliente: "Sofia Reis",
    garcom: "Clara",
    cozinheiro: "André Lima",
    minutosPronto: 2,
    imagem:
      "https://images.unsplash.com/photo-1467003909585-2f8a72700288?auto=format&fit=crop&w=600&q=80",
  },
  {
    id: 1042,
    coluna: "pronto",
    pratoNome: "Salada da casa",
    observacao: "",
    mesa: "Mesa 05",
    cliente: "Elisa Moura",
    garcom: "Pedro",
    cozinheiro: "Beatriz Oliveira",
    minutosPronto: 1,
    imagem:
      "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=600&q=80",
  },
  {
    id: 1020,
    coluna: "pronto",
    pratoNome: "Strogonoff de Frango",
    observacao: "",
    mesa: "Mesa 01",
    cliente: "Gabriela Ribeiro",
    garcom: "Clara",
    cozinheiro: "Beatriz Oliveira",
    minutosPronto: 0,
    imagem:
      "https://images.unsplash.com/photo-1604908176997-125f25cc6f3d?auto=format&fit=crop&w=600&q=80",
  },
];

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

/* ========================
   PÁGINA
======================== */

export default function CozinhaTvPage() {
  const [pedidos, setPedidos] = useState(PEDIDOS_COZINHA_INICIAIS);
  const [indiceSlide, setIndiceSlide] = useState(0); // alterna a cada 30s (0 <-> 1)
  const [horaAtual, setHoraAtual] = useState(() => formatarHoraAtual());

  // Rotação automática a cada 30 segundos
  useEffect(() => {
    const timerRotacao = setInterval(() => {
      setIndiceSlide((prev) => (prev === 0 ? 1 : 0));
    }, INTERVALO_ROTACAO_MS);

    return () => clearInterval(timerRotacao);
  }, []);

  // Atualização do relógio e contagem regressiva de 1s
  useEffect(() => {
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
  }, []);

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
              Ao vivo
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