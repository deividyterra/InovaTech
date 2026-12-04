import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  atualizarIngrediente,
  cadastrarIngrediente,
  excluirIngrediente,
  listarIngredientes,
} from "../../services/estoque.api";
import { encerrarSessaoLocal, obterSessaoAtual } from "../../services/sessao";
import "./EstoquePage.css";

/* ========================
   CONSTANTES
======================== */

const PERFIS_PERMITIDOS = ["ADMINISTRADOR", "GESTOR_PEDIDOS", "CHEF_COZINHA"];

const MENU_BASE = [
  { label: "Pedidos", icon: "pedidos", rota: "/pedidos" },
  { label: "Cardápio", icon: "cardapio", rota: "/cardapio" },
  { label: "Visão geral", icon: "visao", rota: "/visao-geral", apenasAdmin: true },
  { label: "Estoque", icon: "estoque", rota: "/estoque", ativo: true },
  { label: "Usuários", icon: "usuarios", rota: "/usuarios", apenasAdmin: true },
];

const UNIDADES = [
  { value: "kg", label: "Quilograma (kg)" },
  { value: "g", label: "Grama (g)" },
  { value: "L", label: "Litro (L)" },
  { value: "ml", label: "Mililitro (ml)" },
  { value: "un", label: "Unidade (un)" },
];

const POR_PAGINA = 5;

const FORM_INICIAL = {
  nome: "",
  unidade: "kg",
  saldo: "",
  minimo: "",
};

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

function IconeLapis() {
  return (
    <svg
      className="est-modal__lapis"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M12 20h9" />
      <path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z" />
    </svg>
  );
}

function calcularStatus(saldo, minimo) {
  if (Number(saldo) <= 0) {
    return { key: "esgotado", label: "Esgotado", cor: "red" };
  }
  if (Number(saldo) < Number(minimo)) {
    return { key: "baixo", label: "Baixo", cor: "yellow" };
  }
  return { key: "regular", label: "Regular", cor: "green" };
}

function formatarQuantidade(valor, unidade) {
  const num = Number(valor);
  const formatado = Number.isInteger(num)
    ? String(num)
    : num.toLocaleString("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 3 });
  return `${formatado} ${unidade}`;
}

function parseNumero(texto) {
  if (typeof texto === "number") return texto;
  const limpo = String(texto).replace(",", ".").trim();
  if (limpo === "") return NaN;
  return Number(limpo);
}

/* ========================
   PÁGINA
======================== */

export default function EstoquePage() {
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

  const menuVisivel = useMemo(() => {
    if (usuario.perfil === "ADMINISTRADOR") return MENU_BASE;
    return MENU_BASE.filter((item) => !item.apenasAdmin);
  }, [usuario.perfil]);

  const [ingredientes, setIngredientes] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [salvando, setSalvando] = useState(false);

  const [busca, setBusca] = useState("");
  const [filtroStatus, setFiltroStatus] = useState("todos");
  const [pagina, setPagina] = useState(1);

  // Formulário lateral (Cadastrar ingrediente)
  const [form, setForm] = useState(FORM_INICIAL);

  // Pop-up de feedback: null | { tipo: "sucesso" | "erro", titulo: string, descricao: string }
  const [modalFeedback, setModalFeedback] = useState(null);

  // Modal CRUD do ingrediente: null | { modo: "visualizar" | "editar" | "excluir", item }
  const [modalItem, setModalItem] = useState(null);
  const [formEdicao, setFormEdicao] = useState({
    nome: "",
    unidade: "kg",
    saldo: "",
    minimo: "",
  });

  const carregarEstoque = useCallback(async () => {
    setCarregando(true);
    try {
      const lista = await listarIngredientes();
      setIngredientes(lista);
    } catch (err) {
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao carregar estoque.",
        descricao:
          err.message ||
          "Não foi possível buscar os ingredientes no servidor. Verifique sua conexão.",
      });
    } finally {
      setCarregando(false);
    }
  }, []);

  useEffect(() => {
    if (!temAcesso) return;
    carregarEstoque();
  }, [temAcesso, carregarEstoque]);

  const totalCadastrados = ingredientes.length;
  const totalAbaixoMinimo = ingredientes.filter(
    (i) => calcularStatus(i.saldo, i.minimo).key === "baixo"
  ).length;
  const esgotados = ingredientes.filter(
    (i) => calcularStatus(i.saldo, i.minimo).key === "esgotado"
  );

  const filtrados = useMemo(() => {
    const termo = busca.trim().toLowerCase();
    return ingredientes.filter((item) => {
      const status = calcularStatus(item.saldo, item.minimo).key;
      const bateBusca = !termo || item.nome.toLowerCase().includes(termo);
      const bateStatus = filtroStatus === "todos" || status === filtroStatus;
      return bateBusca && bateStatus;
    });
  }, [ingredientes, busca, filtroStatus]);

  const totalPaginas = Math.max(1, Math.ceil(filtrados.length / POR_PAGINA));
  const paginaAtual = Math.min(pagina, totalPaginas);
  const visiveis = filtrados.slice(
    (paginaAtual - 1) * POR_PAGINA,
    paginaAtual * POR_PAGINA
  );

  function handleLogout(e) {
    e.preventDefault();
    encerrarSessaoLocal();
    navigate("/login");
  }

  function handleChange(e) {
    const { name, value } = e.target;
    setForm((f) => ({ ...f, [name]: value }));
  }

  function handleEdicaoChange(e) {
    const { name, value } = e.target;
    setFormEdicao((f) => ({ ...f, [name]: value }));
  }

  function abrirModalItem(modo, item) {
    setFormEdicao({
      nome: item.nome,
      unidade: item.unidade,
      saldo: String(item.saldo).replace(".", ","),
      minimo: String(item.minimo).replace(".", ","),
    });
    setModalItem({ modo, item });
  }

  async function handleSalvarNovo(e) {
    e.preventDefault();
    if (salvando) return;

    const nomeLimpo = form.nome.trim();
    const saldoNum = form.saldo.trim() === "" ? 0 : parseNumero(form.saldo);
    const minimoNum = form.minimo.trim() === "" ? 0 : parseNumero(form.minimo);

    const jaExiste = ingredientes.some(
      (i) => i.nome.toLowerCase() === nomeLimpo.toLowerCase()
    );

    if (
      nomeLimpo.length < 2 ||
      Number.isNaN(saldoNum) ||
      saldoNum < 0 ||
      Number.isNaN(minimoNum) ||
      minimoNum < 0 ||
      jaExiste
    ) {
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao atualizar estoque.",
        descricao: jaExiste
          ? `O ingrediente "${nomeLimpo}" já está cadastrado no estoque.`
          : "Confira se as informações estão coerentes e tente novamente. Se o problema persistir, consulte um técnico.",
      });
      return;
    }

    setSalvando(true);
    try {
      const novo = await cadastrarIngrediente({
        nome: nomeLimpo,
        unidade: form.unidade,
        saldo: saldoNum,
        minimo: minimoNum,
      });

      setIngredientes((lista) =>
        [...lista, novo].sort((a, b) => a.nome.localeCompare(b.nome, "pt-BR"))
      );
      setForm(FORM_INICIAL);
      setPagina(1);
      setModalFeedback({
        tipo: "sucesso",
        titulo: "Estoque atualizado com sucesso!",
        descricao: `O ingrediente "${novo.nome}" foi registrado e a disponibilidade do cardápio foi sincronizada.`,
      });
    } catch (err) {
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao atualizar estoque.",
        descricao:
          err.message ||
          "Confira se as informações estão coerentes e tente novamente.",
      });
    } finally {
      setSalvando(false);
    }
  }

  async function handleSalvarEdicao(e) {
    e.preventDefault();
    if (!modalItem || salvando) return;

    const nomeLimpo = formEdicao.nome.trim();
    const saldoNum = parseNumero(formEdicao.saldo);
    const minimoNum = parseNumero(formEdicao.minimo);

    if (
      nomeLimpo.length < 2 ||
      Number.isNaN(saldoNum) ||
      saldoNum < 0 ||
      Number.isNaN(minimoNum) ||
      minimoNum < 0
    ) {
      setModalFeedback({
        tipo: "erro",
        titulo: "Dados inválidos.",
        descricao:
          "Verifique o nome, a quantidade atual e o estoque mínimo antes de salvar.",
      });
      return;
    }

    setSalvando(true);
    try {
      const atualizado = await atualizarIngrediente(modalItem.item.id, {
        nome: nomeLimpo,
        unidade: formEdicao.unidade,
        saldo: saldoNum,
        minimo: minimoNum,
      });

      setIngredientes((lista) =>
        lista
          .map((i) => (i.id === atualizado.id ? atualizado : i))
          .sort((a, b) => a.nome.localeCompare(b.nome, "pt-BR"))
      );
      setModalItem(null);
      setModalFeedback({
        tipo: "sucesso",
        titulo: "Estoque atualizado com sucesso!",
        descricao: `As quantidades de "${atualizado.nome}" foram atualizadas para toda a operação.`,
      });
    } catch (err) {
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao atualizar estoque.",
        descricao:
          err.message ||
          "Não foi possível salvar as alterações deste ingrediente.",
      });
    } finally {
      setSalvando(false);
    }
  }

  async function handleConfirmarExclusao() {
    if (!modalItem || salvando) return;
    const removido = modalItem.item;

    setSalvando(true);
    try {
      await excluirIngrediente(removido.id);
      setIngredientes((lista) => lista.filter((i) => i.id !== removido.id));
      setModalItem(null);
      setModalFeedback({
        tipo: "sucesso",
        titulo: "Ingrediente removido do estoque!",
        descricao: `"${removido.nome}" foi excluído da lista de insumos da cozinha.`,
      });
    } catch (err) {
      setModalItem(null);
      setModalFeedback({
        tipo: "erro",
        titulo: "Não foi possível excluir.",
        descricao:
          err.message ||
          "Verifique se o ingrediente está vinculado a algum prato do cardápio.",
      });
    } finally {
      setSalvando(false);
    }
  }

  if (!temAcesso) {
    return (
      <div className="est-layout">
        <main className="est-content">
          <section className="est-card">
            <h4>Acesso restrito</h4>
            <p>
              Você não tem permissão para acessar o módulo de{" "}
              <strong>Estoque</strong>.
            </p>
            <button
              type="button"
              className="est-btn-salvar"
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
    <div className="est-layout">
      {modalFeedback && (
        <div
          className="est-overlay est-overlay--topo"
          role="dialog"
          aria-modal="true"
          onClick={() => setModalFeedback(null)}
        >
          <div
            className={`est-popup est-popup--${modalFeedback.tipo}`}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="est-popup__corpo">
              <span className="est-popup__tag">
                {modalFeedback.tipo === "sucesso" ? "ESTOQUE ATUALIZADO" : "OPS..."}
              </span>
              <h3 className="est-popup__titulo">{modalFeedback.titulo}</h3>
              <p className="est-popup__descricao">{modalFeedback.descricao}</p>
            </div>
            <button
              type="button"
              className="est-popup__rodape"
              onClick={() => setModalFeedback(null)}
            >
              <span>Voltar para Estoque</span>
              <span>→</span>
            </button>
          </div>
        </div>
      )}

      {modalItem && (
        <div
          className="est-overlay est-overlay--centro"
          role="dialog"
          aria-modal="true"
          onClick={() => !salvando && setModalItem(null)}
        >
          <form
            className={`est-modal est-modal--${modalItem.modo}`}
            onClick={(e) => e.stopPropagation()}
            onSubmit={handleSalvarEdicao}
            noValidate
          >
            <button
              type="button"
              className="est-modal__fechar"
              aria-label="Fechar modal"
              disabled={salvando}
              onClick={() => setModalItem(null)}
            >
              ×
            </button>

            <h3 className="est-modal__titulo">
              {modalItem.modo === "visualizar" && "Dados do ingrediente"}
              {modalItem.modo === "editar" && "Editar ingrediente"}
              {modalItem.modo === "excluir" && "Deseja excluir este ingrediente?"}
            </h3>

            <div className="est-modal__campos">
              <label className="est-campo">
                <span>Nome do ingrediente</span>
                <div className="est-modal__input-wrap">
                  <input
                    type="text"
                    name="nome"
                    className="est-input"
                    value={formEdicao.nome}
                    onChange={handleEdicaoChange}
                    readOnly={modalItem.modo !== "editar"}
                    disabled={salvando}
                  />
                  {modalItem.modo === "editar" && <IconeLapis />}
                </div>
              </label>

              {modalItem.modo !== "excluir" && (
                <label className="est-campo">
                  <span>Unidade de medida</span>
                  <div className="est-modal__input-wrap">
                    {modalItem.modo === "editar" ? (
                      <>
                        <select
                          name="unidade"
                          className="est-input est-input--select-lapis"
                          value={formEdicao.unidade}
                          onChange={handleEdicaoChange}
                          disabled={salvando}
                        >
                          {UNIDADES.map((u) => (
                            <option key={u.value} value={u.value}>
                              {u.label}
                            </option>
                          ))}
                        </select>
                        <IconeLapis />
                      </>
                    ) : (
                      <input
                        type="text"
                        className="est-input"
                        value={
                          UNIDADES.find((u) => u.value === formEdicao.unidade)?.label ||
                          formEdicao.unidade
                        }
                        readOnly
                      />
                    )}
                  </div>
                </label>
              )}

              <label className="est-campo">
                <span>Quantidade atual</span>
                <div className="est-modal__input-wrap">
                  <input
                    type="text"
                    name="saldo"
                    className="est-input"
                    value={
                      modalItem.modo === "editar"
                        ? formEdicao.saldo
                        : `${formEdicao.saldo} ${formEdicao.unidade}`
                    }
                    onChange={handleEdicaoChange}
                    readOnly={modalItem.modo !== "editar"}
                    disabled={salvando}
                  />
                  {modalItem.modo === "editar" && <IconeLapis />}
                </div>
              </label>

              <label className="est-campo">
                <span>Estoque mínimo</span>
                <div className="est-modal__input-wrap">
                  <input
                    type="text"
                    name="minimo"
                    className="est-input"
                    value={
                      modalItem.modo === "editar"
                        ? formEdicao.minimo
                        : `${formEdicao.minimo} ${formEdicao.unidade}`
                    }
                    onChange={handleEdicaoChange}
                    readOnly={modalItem.modo !== "editar"}
                    disabled={salvando}
                  />
                  {modalItem.modo === "editar" && <IconeLapis />}
                </div>
              </label>

              <label className="est-campo">
                <span>Status · calculado pelo sistema</span>
                <input
                  type="text"
                  className="est-input"
                  value={
                    calcularStatus(
                      parseNumero(formEdicao.saldo) ?? 0,
                      parseNumero(formEdicao.minimo) ?? 0
                    ).label
                  }
                  readOnly
                />
              </label>
            </div>

            {modalItem.modo === "visualizar" && (
              <div className="est-modal__acoes">
                <button
                  type="button"
                  className="est-modal__btn est-modal__btn--verde"
                  onClick={() => setModalItem((m) => ({ ...m, modo: "editar" }))}
                >
                  Editar ingrediente
                </button>
                <button
                  type="button"
                  className="est-modal__btn est-modal__btn--vermelho"
                  onClick={() => setModalItem((m) => ({ ...m, modo: "excluir" }))}
                >
                  Excluir ingrediente
                </button>
              </div>
            )}

            {modalItem.modo === "editar" && (
              <div className="est-modal__acoes">
                <button
                  type="button"
                  className="est-modal__btn est-modal__btn--vermelho"
                  disabled={salvando}
                  onClick={() => setModalItem(null)}
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  className="est-modal__btn est-modal__btn--verde"
                  disabled={salvando}
                >
                  {salvando ? "Salvando..." : "Salvar"}
                </button>
              </div>
            )}

            {modalItem.modo === "excluir" && (
              <div className="est-modal__acoes">
                <button
                  type="button"
                  className="est-modal__btn est-modal__btn--verde"
                  disabled={salvando}
                  onClick={() => setModalItem(null)}
                >
                  Cancelar
                </button>
                <button
                  type="button"
                  className="est-modal__btn est-modal__btn--vermelho"
                  disabled={salvando}
                  onClick={handleConfirmarExclusao}
                >
                  {salvando ? "Excluindo..." : "Excluir"}
                </button>
              </div>
            )}
          </form>
        </div>
      )}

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
                  navigate(item.rota);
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

      <div className="est-main">
        <header className="topbar">
          <span className="topbar__breadcrumb">Operação / Estoque</span>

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

        <main className="est-content">
          <section className="est-banner">
            <h4>Estoque da cozinha</h4>
            <p>Ingredientes e disponibilidade, sempre conectados.</p>
          </section>

          <section className="est-kpis" aria-label="Resumo do estoque">
            <article className="est-kpi est-kpi--green">
              <strong className="est-kpi__numero">
                {String(totalCadastrados).padStart(2, "0")}
              </strong>
              <span>Ingredientes cadastrados</span>
            </article>

            <article className="est-kpi est-kpi--yellow">
              <strong className="est-kpi__numero">
                {String(totalAbaixoMinimo).padStart(2, "0")}
              </strong>
              <span>Abaixo do mínimo</span>
            </article>

            <article className="est-kpi est-kpi--red">
              <strong className="est-kpi__numero">
                {String(esgotados.length).padStart(2, "0")}
              </strong>
              <span>Sem estoque</span>
            </article>
          </section>

          <div className="est-grid">
            <section className="est-card est-lista">
              <div className="est-lista__filtros">
                <input
                  type="text"
                  className="est-input"
                  placeholder="Buscar ingrediente"
                  value={busca}
                  onChange={(e) => {
                    setBusca(e.target.value);
                    setPagina(1);
                  }}
                />
                <select
                  className="est-input"
                  value={filtroStatus}
                  onChange={(e) => {
                    setFiltroStatus(e.target.value);
                    setPagina(1);
                  }}
                >
                  <option value="todos">Status: todos</option>
                  <option value="regular">Regular</option>
                  <option value="baixo">Baixo</option>
                  <option value="esgotado">Esgotado</option>
                </select>
              </div>

              <table className="est-tabela">
                <thead>
                  <tr>
                    <th>Ingrediente</th>
                    <th>Saldo</th>
                    <th>Mínimo</th>
                    <th>Status</th>
                    <th>Ações</th>
                  </tr>
                </thead>
                <tbody>
                  {carregando ? (
                    <tr>
                      <td colSpan="5" className="est-tabela__vazio">
                        Carregando ingredientes do estoque...
                      </td>
                    </tr>
                  ) : (
                    <>
                      {visiveis.map((item) => {
                        const st = calcularStatus(item.saldo, item.minimo);
                        return (
                          <tr key={item.id}>
                            <td>
                              <strong
                                className="est-tabela__nome"
                                onClick={() => abrirModalItem("visualizar", item)}
                              >
                                {item.nome}
                              </strong>
                            </td>
                            <td>{formatarQuantidade(item.saldo, item.unidade)}</td>
                            <td>{formatarQuantidade(item.minimo, item.unidade)}</td>
                            <td>
                              <span className={`est-badge est-badge--${st.cor}`}>
                                {st.label}
                              </span>
                            </td>
                            <td>
                              <div className="est-acoes">
                                <button
                                  type="button"
                                  className="est-acao est-acao--editar"
                                  onClick={() => abrirModalItem("editar", item)}
                                >
                                  Editar
                                </button>
                                <span className="est-acoes__sep">/</span>
                                <button
                                  type="button"
                                  className="est-acao est-acao--excluir"
                                  onClick={() => abrirModalItem("excluir", item)}
                                >
                                  Excluir
                                </button>
                              </div>
                            </td>
                          </tr>
                        );
                      })}

                      {visiveis.length === 0 && (
                        <tr>
                          <td colSpan="5" className="est-tabela__vazio">
                            Nenhum ingrediente encontrado.
                          </td>
                        </tr>
                      )}
                    </>
                  )}
                </tbody>
              </table>

              <div className="est-paginacao">
                <span>
                  Exibindo {visiveis.length} de {filtrados.length} ingredientes
                </span>

                {totalPaginas > 1 && (
                  <div className="est-paginacao__controles">
                    <button
                      type="button"
                      className="est-paginacao__btn"
                      disabled={paginaAtual <= 1}
                      onClick={() => setPagina(paginaAtual - 1)}
                    >
                      ← Anterior
                    </button>
                    <span>
                      {paginaAtual} / {totalPaginas}
                    </span>
                    <button
                      type="button"
                      className="est-paginacao__btn"
                      disabled={paginaAtual >= totalPaginas}
                      onClick={() => setPagina(paginaAtual + 1)}
                    >
                      Próxima →
                    </button>
                  </div>
                )}
              </div>
            </section>

            <form className="est-form" onSubmit={handleSalvarNovo} noValidate>
              <h3>Cadastrar ingrediente</h3>

              <label className="est-campo">
                <span>Nome do ingrediente</span>
                <input
                  type="text"
                  name="nome"
                  className="est-input"
                  placeholder="Ex.: cogumelo fresco"
                  value={form.nome}
                  onChange={handleChange}
                  disabled={salvando}
                />
              </label>

              <label className="est-campo">
                <span>Unidade de medida</span>
                <select
                  name="unidade"
                  className="est-input"
                  value={form.unidade}
                  onChange={handleChange}
                  disabled={salvando}
                >
                  {UNIDADES.map((u) => (
                    <option key={u.value} value={u.value}>
                      {u.label}
                    </option>
                  ))}
                </select>
              </label>

              <label className="est-campo">
                <span>Quantidade atual</span>
                <input
                  type="text"
                  name="saldo"
                  className="est-input"
                  placeholder="0,00"
                  value={form.saldo}
                  onChange={handleChange}
                  disabled={salvando}
                />
              </label>

              <label className="est-campo">
                <span>Estoque mínimo</span>
                <input
                  type="text"
                  name="minimo"
                  className="est-input"
                  placeholder="0,00"
                  value={form.minimo}
                  onChange={handleChange}
                  disabled={salvando}
                />
              </label>

              <button type="submit" className="est-btn-salvar" disabled={salvando}>
                {salvando ? "Salvando..." : "Salvar ingrediente"}
              </button>
            </form>
          </div>

          {esgotados.length > 0 && (
            <div className="est-alerta-rodape">
              <strong>
                {esgotados.map((e) => e.nome).join(", ")} sem estoque: pratos que
                dependem dele ficam indisponíveis para novos pedidos.
              </strong>
              <span>
                A reposição atualiza a disponibilidade do cardápio para todos os perfis.
              </span>
            </div>
          )}
        </main>
      </div>
    </div>
  );
}