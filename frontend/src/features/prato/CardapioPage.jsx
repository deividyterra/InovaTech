import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { listarIngredientes } from "../../services/estoque.api";
import {
  atualizarPrato,
  cadastrarPrato,
  converterArquivoParaDataUrl,
  excluirPrato,
  IMAGEM_PADRAO_PRATO,
  listarPratosCardapio,
  salvarFotoPratoLocal,
} from "../../services/pratos.api";
import { encerrarSessaoLocal, obterSessaoAtual } from "../../services/sessao";
import "./CardapioPage.css";

/* ========================
   CONSTANTES
======================== */

const PERFIS_PERMITIDOS = ["ADMINISTRADOR", "GESTOR_PEDIDOS", "CHEF_COZINHA"];

const MENU_BASE = [
  { label: "Pedidos", icon: "pedidos", rota: "/pedidos" },
  { label: "Cardápio", icon: "cardapio", rota: "/cardapio", ativo: true },
  { label: "Visão geral", icon: "visao", rota: "/visao-geral", apenasAdmin: true },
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

function IconeLapis() {
  return (
    <svg
      className="crd-modal__lapis"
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

function formatarPreco(valor) {
  return Number(valor).toLocaleString("pt-BR", {
    style: "currency",
    currency: "BRL",
  });
}

function parsePreco(texto) {
  const limpo = String(texto).replace("R$", "").replace(/\./g, "").replace(",", ".").trim();
  if (!limpo) return NaN;
  return Number(limpo);
}

function parseQuantidade(texto) {
  const limpo = String(texto ?? "").replace(",", ".").trim();
  if (!limpo) return NaN;
  return Number(limpo);
}

/* ========================
   PÁGINA
======================== */

export default function CardapioPage() {
  const navigate = useNavigate();
  const inputFotoRef = useRef(null);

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
  const podeEditarCardapio = usuario.perfil === "ADMINISTRADOR";

  const menuVisivel = useMemo(() => {
    if (usuario.perfil === "ADMINISTRADOR") return MENU_BASE;
    return MENU_BASE.filter((item) => !item.apenasAdmin);
  }, [usuario.perfil]);

  const [pratos, setPratos] = useState([]);
  const [ingredientesEstoque, setIngredientesEstoque] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [salvando, setSalvando] = useState(false);

  const [abaFiltro, setAbaFiltro] = useState("todos");

  // Formulário lateral (Novo prato)
  const [nomePrato, setNomePrato] = useState("");
  const [precoPrato, setPrecoPrato] = useState("");
  const [ingredienteSelecionado, setIngredienteSelecionado] = useState("");
  const [receitaForm, setReceitaForm] = useState([]);

  // Pop-up de feedback
  const [modalFeedback, setModalFeedback] = useState(null);

  // Modal CRUD: null | { modo: "visualizar" | "editar" | "excluir", prato }
  const [modalPrato, setModalPrato] = useState(null);
  const [editandoIngId, setEditandoIngId] = useState(null);
  const [adicionandoIngModal, setAdicionandoIngModal] = useState(false);
  const [formEdicao, setFormEdicao] = useState({
    nome: "",
    descricao: "",
    preco: "",
    imagem: "",
    disponivel: true,
    receita: [],
  });

  const carregarDados = useCallback(async () => {
    setCarregando(true);
    try {
      const [listaPratos, listaIngredientes] = await Promise.all([
        listarPratosCardapio(),
        listarIngredientes().catch(() => []),
      ]);
      setPratos(listaPratos);
      setIngredientesEstoque(listaIngredientes);
    } catch (err) {
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao carregar cardápio.",
        descricao:
          err.message ||
          "Não foi possível sincronizar os pratos e ingredientes com o servidor.",
      });
    } finally {
      setCarregando(false);
    }
  }, []);

  useEffect(() => {
    if (!temAcesso) return;
    carregarDados();
  }, [temAcesso, carregarDados]);

  const totalDisponiveis = pratos.filter((p) => p.disponivel).length;
  const totalIndisponiveis = pratos.filter((p) => !p.disponivel).length;

  const pratosFiltrados = useMemo(() => {
    if (abaFiltro === "disponiveis") return pratos.filter((p) => p.disponivel);
    if (abaFiltro === "indisponiveis") return pratos.filter((p) => !p.disponivel);
    return pratos;
  }, [pratos, abaFiltro]);

  function handleLogout(e) {
    e.preventDefault();
    encerrarSessaoLocal();
    navigate("/login");
  }

  function handleAdicionarIngrediente(idStr) {
    setIngredienteSelecionado("");
    const id = Number(idStr);
    if (!id) return;

    const base = ingredientesEstoque.find((i) => i.id === id);
    if (!base || receitaForm.some((r) => r.id === id)) return;

    setReceitaForm((lista) => [
      ...lista,
      { id: base.id, nome: base.nome, quantidade: "0,10", unidade: base.unidade },
    ]);
  }

  function handleAtualizarQtdReceita(id, novaQtd) {
    setReceitaForm((lista) =>
      lista.map((r) => (r.id === id ? { ...r, quantidade: novaQtd } : r))
    );
  }

  function handleRemoverIngrediente(id) {
    setReceitaForm((lista) => lista.filter((r) => r.id !== id));
  }

  async function handleSalvarNovoPrato(e) {
    e.preventDefault();
    if (!podeEditarCardapio || salvando) return;

    const nomeLimpo = nomePrato.trim();
    const precoNum = parsePreco(precoPrato);
    const quantidadesValidas =
      receitaForm.length > 0 &&
      receitaForm.every((r) => {
        const q = parseQuantidade(r.quantidade);
        return !Number.isNaN(q) && q > 0;
      });

    if (
      nomeLimpo.length < 3 ||
      Number.isNaN(precoNum) ||
      precoNum <= 0 ||
      !quantidadesValidas
    ) {
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao cadastrar novo prato.",
        descricao:
          "Confira o nome, o preço de venda e garanta que todos os ingredientes tenham quantidade maior que zero.",
      });
      return;
    }

    setSalvando(true);
    try {
      await cadastrarPrato({
        nome: nomeLimpo,
        preco: precoNum,
        receita: receitaForm,
        imagem: IMAGEM_PADRAO_PRATO,
      });

      const listaAtualizada = await listarPratosCardapio();
      setPratos(listaAtualizada);
      setNomePrato("");
      setPrecoPrato("");
      setReceitaForm([]);
      setModalFeedback({
        tipo: "sucesso",
        titulo: "Novo prato adicionado com sucesso!",
        descricao:
          "Novo prato adicionado ao cardápio com sucesso. Você pode alterar a qualquer momento.",
      });
    } catch (err) {
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao cadastrar novo prato.",
        descricao:
          err.message ||
          "Ocorreu um erro ao tentar registrar um novo prato. Confira se o nome já não existe.",
      });
    } finally {
      setSalvando(false);
    }
  }

  function abrirModalPrato(modo, prato) {
    const modoEfetivo = !podeEditarCardapio && modo !== "visualizar" ? "visualizar" : modo;
    setFormEdicao({
      nome: prato.nome,
      descricao: prato.descricao || "",
      preco: `R$ ${prato.preco.toFixed(2).replace(".", ",")}`,
      imagem: prato.imagem,
      disponivel: prato.disponivel,
      receita: prato.receita.map((r) => ({ ...r })),
    });
    setEditandoIngId(null);
    setAdicionandoIngModal(false);
    setModalPrato({ modo: modoEfetivo, prato });
  }

  async function handleUploadFoto(e) {
    const arquivo = e.target.files?.[0];
    if (!arquivo || !modalPrato || !podeEditarCardapio) return;

    try {
      const dataUrl = await converterArquivoParaDataUrl(arquivo);
      salvarFotoPratoLocal(modalPrato.prato.id, dataUrl);
      setFormEdicao((f) => ({ ...f, imagem: dataUrl }));
      setPratos((lista) =>
        lista.map((p) =>
          p.id === modalPrato.prato.id ? { ...p, imagem: dataUrl } : p
        )
      );
    } catch (err) {
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao carregar foto.",
        descricao: err.message || "Não foi possível processar a imagem escolhida.",
      });
    } finally {
      e.target.value = "";
    }
  }

  function handleModalQtdIngrediente(id, novaQtd) {
    setFormEdicao((f) => ({
      ...f,
      receita: f.receita.map((r) =>
        r.id === id ? { ...r, quantidade: novaQtd } : r
      ),
    }));
  }

  function handleModalRemoverIngrediente(id) {
    setFormEdicao((f) => ({
      ...f,
      receita: f.receita.filter((r) => r.id !== id),
    }));
  }

  function handleModalAdicionarIngrediente(idStr) {
    setAdicionandoIngModal(false);
    const id = Number(idStr);
    if (!id) return;

    const base = ingredientesEstoque.find((i) => i.id === id);
    if (!base || formEdicao.receita.some((r) => r.id === id)) return;

    setFormEdicao((f) => ({
      ...f,
      receita: [
        ...f.receita,
        { id: base.id, nome: base.nome, quantidade: "0,10", unidade: base.unidade },
      ],
    }));
  }

  async function handleSalvarEdicao(e) {
    e.preventDefault();
    if (!modalPrato || !podeEditarCardapio || salvando) return;

    const nomeLimpo = formEdicao.nome.trim();
    const precoNum = parsePreco(formEdicao.preco);
    const quantidadesValidas =
      formEdicao.receita.length > 0 &&
      formEdicao.receita.every((r) => {
        const q = parseQuantidade(r.quantidade);
        return !Number.isNaN(q) && q > 0;
      });

    if (
      nomeLimpo.length < 3 ||
      Number.isNaN(precoNum) ||
      precoNum <= 0 ||
      !quantidadesValidas
    ) {
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao atualizar prato.",
        descricao:
          "Confira o nome, o preço de venda e garanta pelo menos um ingrediente com quantidade válida.",
      });
      return;
    }

    setSalvando(true);
    try {
      await atualizarPrato(modalPrato.prato.id, {
        nome: nomeLimpo,
        descricao: formEdicao.descricao,
        preco: precoNum,
        receita: formEdicao.receita,
        imagem: formEdicao.imagem,
      });

      const listaAtualizada = await listarPratosCardapio();
      setPratos(listaAtualizada);
      setModalPrato(null);
      setModalFeedback({
        tipo: "sucesso",
        titulo: "Prato atualizado com sucesso!",
        descricao: `As informações de "${nomeLimpo}" foram atualizadas no cardápio da casa.`,
      });
    } catch (err) {
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao atualizar prato.",
        descricao:
          err.message || "Não foi possível salvar as alterações deste prato.",
      });
    } finally {
      setSalvando(false);
    }
  }

  async function handleConfirmarExclusao() {
    if (!modalPrato || !podeEditarCardapio || salvando) return;
    const removido = modalPrato.prato;

    setSalvando(true);
    try {
      await excluirPrato(removido.id);
      setPratos((lista) => lista.filter((p) => p.id !== removido.id));
      setModalPrato(null);
      setModalFeedback({
        tipo: "sucesso",
        titulo: "Prato removido do cardápio!",
        descricao: `"${removido.nome}" foi excluído da lista de pratos disponíveis.`,
      });
    } catch (err) {
      setModalPrato(null);
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao excluir prato.",
        descricao:
          err.message || "Não foi possível excluir este prato no momento.",
      });
    } finally {
      setSalvando(false);
    }
  }

  if (!temAcesso) {
    return (
      <div className="crd-layout">
        <main className="crd-content">
          <section className="crd-card">
            <h4>Acesso restrito</h4>
            <p>
              Você não tem permissão para acessar o módulo de{" "}
              <strong>Cardápio</strong>.
            </p>
            <button
              type="button"
              className="crd-btn-salvar"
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
    <div className="crd-layout">
      {modalFeedback && (
        <div
          className="crd-overlay crd-overlay--topo"
          role="dialog"
          aria-modal="true"
          onClick={() => setModalFeedback(null)}
        >
          <div
            className={`crd-popup crd-popup--${modalFeedback.tipo}`}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="crd-popup__corpo">
              <span className="crd-popup__tag">
                {modalFeedback.tipo === "sucesso" ? "CARDÁPIO ATUALIZADO" : "OPS..."}
              </span>
              <h3 className="crd-popup__titulo">{modalFeedback.titulo}</h3>
              <p className="crd-popup__descricao">{modalFeedback.descricao}</p>
            </div>
            <button
              type="button"
              className="crd-popup__rodape"
              onClick={() => setModalFeedback(null)}
            >
              <span>Voltar para Cardápio</span>
              <span>→</span>
            </button>
          </div>
        </div>
      )}

      {modalPrato && (
        <div
          className="crd-overlay"
          role="dialog"
          aria-modal="true"
          onClick={() => !salvando && setModalPrato(null)}
        >
          <form
            className={`crd-modal crd-modal--${modalPrato.modo}`}
            onClick={(e) => e.stopPropagation()}
            onSubmit={handleSalvarEdicao}
            noValidate
          >
            <button
              type="button"
              className="crd-modal__fechar"
              aria-label="Fechar modal"
              disabled={salvando}
              onClick={() => setModalPrato(null)}
            >
              ×
            </button>

            <h3 className="crd-modal__titulo">
              {modalPrato.modo === "visualizar" && "Dados do prato"}
              {modalPrato.modo === "editar" && "Editar dados do prato"}
              {modalPrato.modo === "excluir" && "Excluir prato"}
            </h3>

            <input
              ref={inputFotoRef}
              type="file"
              accept="image/*"
              className="crd-input-file-oculto"
              onChange={handleUploadFoto}
            />

            <div className="crd-modal__foto-box">
              <div className="crd-modal__foto-wrap">
                <img
                  src={formEdicao.imagem}
                  alt={formEdicao.nome}
                  className="crd-modal__foto"
                />
                <span
                  className={`crd-card__status ${
                    formEdicao.disponivel
                      ? "crd-card__status--disponivel"
                      : "crd-card__status--indisponivel"
                  }`}
                  title="Disponibilidade calculada automaticamente pelo saldo dos ingredientes no estoque"
                >
                  {formEdicao.disponivel ? "Disponível" : "Indisponível"}
                </span>
              </div>
            </div>

            <div className="crd-modal__campos">
              <label className="crd-campo">
                <span>Nome do prato</span>
                <div className="crd-modal__input-wrap">
                  <input
                    type="text"
                    className="crd-input"
                    value={formEdicao.nome}
                    onChange={(e) =>
                      setFormEdicao((f) => ({ ...f, nome: e.target.value }))
                    }
                    readOnly={modalPrato.modo !== "editar"}
                    disabled={salvando}
                  />
                  {modalPrato.modo === "editar" && <IconeLapis />}
                </div>
              </label>

              <label className="crd-campo">
                <span>Preço de venda</span>
                <div className="crd-modal__input-wrap">
                  <input
                    type="text"
                    className="crd-input"
                    value={formEdicao.preco}
                    onChange={(e) =>
                      setFormEdicao((f) => ({ ...f, preco: e.target.value }))
                    }
                    readOnly={modalPrato.modo !== "editar"}
                    disabled={salvando}
                  />
                  {modalPrato.modo === "editar" && <IconeLapis />}
                </div>
              </label>

              <div className="crd-modal__composicao">
                <span className="crd-modal__composicao-titulo">
                  COMPOSIÇÃO POR PORÇÃO
                </span>

                <ul className="crd-modal__composicao-lista">
                  {formEdicao.receita.map((ing) => (
                    <li key={ing.id} className="crd-modal__composicao-item">
                      <span className="crd-modal__composicao-nome">{ing.nome}</span>

                      <div className="crd-modal__composicao-direita">
                        {modalPrato.modo === "editar" && editandoIngId === ing.id ? (
                          <input
                            type="text"
                            className="crd-composicao__qtd"
                            value={ing.quantidade}
                            autoFocus
                            onBlur={() => setEditandoIngId(null)}
                            onChange={(e) =>
                              handleModalQtdIngrediente(ing.id, e.target.value)
                            }
                          />
                        ) : (
                          <span className="crd-modal__composicao-qtd">
                            {ing.quantidade} {ing.unidade}
                          </span>
                        )}

                        {modalPrato.modo === "editar" && (
                          <div className="crd-modal__composicao-acoes">
                            <button
                              type="button"
                              onClick={() =>
                                setEditandoIngId(
                                  editandoIngId === ing.id ? null : ing.id
                                )
                              }
                            >
                              Editar
                            </button>
                            <span>/</span>
                            <button
                              type="button"
                              onClick={() => handleModalRemoverIngrediente(ing.id)}
                            >
                              Remover
                            </button>
                          </div>
                        )}
                      </div>
                    </li>
                  ))}
                </ul>

                {modalPrato.modo === "editar" && (
                  <div className="crd-modal__add-wrap">
                    {adicionandoIngModal ? (
                      <select
                        className="crd-input crd-input--compacto"
                        defaultValue=""
                        onChange={(e) =>
                          handleModalAdicionarIngrediente(e.target.value)
                        }
                      >
                        <option value="">Selecionar ingrediente...</option>
                        {ingredientesEstoque.map((ing) => (
                          <option key={ing.id} value={ing.id}>
                            {ing.nome} ({ing.unidade})
                          </option>
                        ))}
                      </select>
                    ) : (
                      <button
                        type="button"
                        className="crd-modal__add-btn"
                        onClick={() => setAdicionandoIngModal(true)}
                      >
                        Adicionar novo ingrediente +
                      </button>
                    )}
                  </div>
                )}
              </div>
            </div>

            {modalPrato.modo === "visualizar" && podeEditarCardapio && (
              <div className="crd-modal__acoes">
                <button
                  type="button"
                  className="crd-modal__btn crd-modal__btn--roxo"
                  onClick={() => inputFotoRef.current?.click()}
                >
                  Upload da foto
                </button>
                <button
                  type="button"
                  className="crd-modal__btn crd-modal__btn--verde"
                  onClick={() => setModalPrato((m) => ({ ...m, modo: "editar" }))}
                >
                  Editar prato
                </button>
                <button
                  type="button"
                  className="crd-modal__btn crd-modal__btn--vermelho"
                  onClick={() => setModalPrato((m) => ({ ...m, modo: "excluir" }))}
                >
                  Excluir prato
                </button>
              </div>
            )}

            {modalPrato.modo === "editar" && (
              <div className="crd-modal__acoes">
                <button
                  type="button"
                  className="crd-modal__btn crd-modal__btn--roxo"
                  disabled={salvando}
                  onClick={() => inputFotoRef.current?.click()}
                >
                  Upload da foto
                </button>
                <button
                  type="button"
                  className="crd-modal__btn crd-modal__btn--vermelho"
                  disabled={salvando}
                  onClick={() => setModalPrato(null)}
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  className="crd-modal__btn crd-modal__btn--verde"
                  disabled={salvando}
                >
                  {salvando ? "Salvando..." : "Salvar"}
                </button>
              </div>
            )}

            {modalPrato.modo === "excluir" && (
              <div className="crd-modal__acoes">
                <button
                  type="button"
                  className="crd-modal__btn crd-modal__btn--verde"
                  disabled={salvando}
                  onClick={() => setModalPrato(null)}
                >
                  Cancelar
                </button>
                <button
                  type="button"
                  className="crd-modal__btn crd-modal__btn--vermelho"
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

      <div className="crd-main">
        <header className="topbar">
          <span className="topbar__breadcrumb">Operação / Cardápio</span>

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

        <main className="crd-content">
          <section className="crd-banner">
            <h4>Cardápio da casa</h4>
            <p>Pratos e receitas. Edição exclusiva da administração.</p>
          </section>

          <div className="crd-filtros">
            <div className="crd-tabs">
              <button
                type="button"
                className={`crd-tab ${abaFiltro === "todos" ? "crd-tab--ativa" : ""}`}
                onClick={() => setAbaFiltro("todos")}
              >
                Todos os pratos · {pratos.length}
              </button>
              <button
                type="button"
                className={`crd-tab ${
                  abaFiltro === "disponiveis" ? "crd-tab--ativa" : ""
                }`}
                onClick={() => setAbaFiltro("disponiveis")}
              >
                Disponíveis · {totalDisponiveis}
              </button>
              <button
                type="button"
                className={`crd-tab ${
                  abaFiltro === "indisponiveis" ? "crd-tab--ativa" : ""
                }`}
                onClick={() => setAbaFiltro("indisponiveis")}
              >
                Indisponíveis · {totalIndisponiveis}
              </button>
            </div>

            <span className="crd-badge-restrita">EDIÇÃO RESTRITA</span>
          </div>

          <div className="crd-grid">
            <section className="crd-lista-secao">
              <h3 className="crd-subtitulo">Pratos cadastrados</h3>

              {carregando ? (
                <p>Carregando pratos do cardápio...</p>
              ) : pratosFiltrados.length === 0 ? (
                <p>Nenhum prato cadastrado neste filtro.</p>
              ) : (
                <div className="crd-cards-grid">
                  {pratosFiltrados.map((prato) => (
                    <article
                      key={prato.id}
                      className="crd-card"
                      onClick={() => abrirModalPrato("visualizar", prato)}
                    >
                      <div className="crd-card__foto-wrap">
                        <img
                          src={prato.imagem}
                          alt={prato.nome}
                          className="crd-card__foto"
                        />
                        <span
                          className={`crd-card__status ${
                            prato.disponivel
                              ? "crd-card__status--disponivel"
                              : "crd-card__status--indisponivel"
                          }`}
                        >
                          {prato.disponivel ? "Disponível" : "Indisponível"}
                        </span>
                      </div>

                      <div className="crd-card__corpo">
                        <div className="crd-card__topo">
                          <h4 className="crd-card__nome">{prato.nome}</h4>
                          <strong className="crd-card__preco">
                            {formatarPreco(prato.preco)}
                          </strong>
                        </div>

                        <p className="crd-card__receita">
                          {prato.receita
                            .map((r) => `${r.nome} ${r.quantidade} ${r.unidade}`)
                            .join(" · ")}
                        </p>
                      </div>
                    </article>
                  ))}
                </div>
              )}
            </section>

            {podeEditarCardapio && (
              <form className="crd-form" onSubmit={handleSalvarNovoPrato} noValidate>
                <h3>Novo prato</h3>

                <label className="crd-campo">
                  <span>Nome do prato</span>
                  <input
                    type="text"
                    className="crd-input"
                    placeholder="Ex.: risoto de cogumelos"
                    value={nomePrato}
                    onChange={(e) => setNomePrato(e.target.value)}
                    disabled={salvando}
                  />
                </label>

                <label className="crd-campo">
                  <span>Preço de venda</span>
                  <input
                    type="text"
                    className="crd-input"
                    placeholder="R$ 0,00"
                    value={precoPrato}
                    onChange={(e) => setPrecoPrato(e.target.value)}
                    disabled={salvando}
                  />
                </label>

                <div className="crd-composicao">
                  <span className="crd-composicao__titulo">COMPOSIÇÃO POR PORÇÃO</span>

                  <label className="crd-campo">
                    <span>Adicionar ingrediente</span>
                    <select
                      className="crd-input"
                      value={ingredienteSelecionado}
                      onChange={(e) => handleAdicionarIngrediente(e.target.value)}
                      disabled={salvando}
                    >
                      <option value="">Selecionar ingrediente do estoque...</option>
                      {ingredientesEstoque.map((ing) => (
                        <option key={ing.id} value={ing.id}>
                          {ing.nome} ({ing.unidade})
                        </option>
                      ))}
                    </select>
                  </label>

                  {receitaForm.length > 0 && (
                    <ul className="crd-composicao__lista">
                      {receitaForm.map((item) => (
                        <li key={item.id} className="crd-composicao__item">
                          <span className="crd-composicao__nome">{item.nome}</span>
                          <div className="crd-composicao__controles">
                            <input
                              type="text"
                              className="crd-composicao__qtd"
                              value={item.quantidade}
                              onChange={(e) =>
                                handleAtualizarQtdReceita(item.id, e.target.value)
                              }
                              disabled={salvando}
                            />
                            <span className="crd-composicao__un">{item.unidade}</span>
                            <button
                              type="button"
                              className="crd-composicao__remover"
                              aria-label={`Remover ${item.nome}`}
                              onClick={() => handleRemoverIngrediente(item.id)}
                              disabled={salvando}
                            >
                              ×
                            </button>
                          </div>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>

                <button type="submit" className="crd-btn-salvar" disabled={salvando}>
                  {salvando ? "Salvando..." : "Salvar prato"}
                </button>
              </form>
            )}
          </div>
        </main>
      </div>
    </div>
  );
}