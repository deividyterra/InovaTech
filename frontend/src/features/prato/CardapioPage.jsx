import { useMemo, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import "./CardapioPage.css";

/* ========================
   DADOS MOCK (trocar por cardapio.api.js)
======================== */

const MENU = [
  { label: "Pedidos", icon: "pedidos", rota: "/pedidos" },
  { label: "Cardápio", icon: "cardapio", rota: "/cardapio", ativo: true },
  { label: "Visão geral", icon: "visao", rota: "/visao-geral" },
  { label: "Estoque", icon: "estoque", rota: "/estoque" },
  { label: "Usuários", icon: "usuarios", rota: "/usuarios" },
];

const INGREDIENTES_ESTOQUE = [
  { id: 1, nome: "Arroz arbóreo", unidade: "kg", saldo: 8 },
  { id: 2, nome: "Cogumelo fresco", unidade: "kg", saldo: 0.8 },
  { id: 3, nome: "Parmesão", unidade: "kg", saldo: 1.2 },
  { id: 4, nome: "Filé mignon", unidade: "kg", saldo: 6.5 },
  { id: 5, nome: "Salmão", unidade: "kg", saldo: 4 },
  { id: 6, nome: "Folhas verdes", unidade: "kg", saldo: 3 },
  { id: 7, nome: "Tomate", unidade: "kg", saldo: 0 },
  { id: 8, nome: "Azeite extravirgem", unidade: "L", saldo: 5 },
];

const PRATOS_INICIAIS = [
  {
    id: 1,
    nome: "Risoto de cogumelos",
    preco: 48.0,
    disponivel: true,
    imagem:
      "https://images.unsplash.com/photo-1633964913295-ceb43826e7c9?auto=format&fit=crop&w=600&q=80",
    receita: [
      { id: 1, nome: "Arroz arbóreo", quantidade: "0,12", unidade: "kg" },
      { id: 2, nome: "Cogumelo fresco", quantidade: "0,10", unidade: "kg" },
      { id: 3, nome: "Parmesão", quantidade: "0,03", unidade: "kg" },
    ],
  },
  {
    id: 2,
    nome: "Filé ao molho madeira",
    preco: 64.0,
    disponivel: true,
    imagem:
      "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=600&q=80",
    receita: [
      { id: 4, nome: "Filé mignon", quantidade: "0,22", unidade: "kg" },
      { id: 8, nome: "Azeite extravirgem", quantidade: "0,02", unidade: "L" },
    ],
  },
  {
    id: 3,
    nome: "Salmão grelhado",
    preco: 58.0,
    disponivel: true,
    imagem:
      "https://images.unsplash.com/photo-1467003909585-2f8a72700288?auto=format&fit=crop&w=600&q=80",
    receita: [
      { id: 5, nome: "Salmão", quantidade: "0,20", unidade: "kg" },
      { id: 6, nome: "Folhas verdes", quantidade: "0,08", unidade: "kg" },
    ],
  },
  {
    id: 4,
    nome: "Salada da casa",
    preco: 28.0,
    disponivel: true,
    imagem:
      "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=600&q=80",
    receita: [
      { id: 6, nome: "Folhas verdes", quantidade: "0,15", unidade: "kg" },
      { id: 8, nome: "Azeite extravirgem", quantidade: "0,02", unidade: "L" },
    ],
  },
  {
    id: 5,
    nome: "Bruschetta de tomate",
    preco: 24.0,
    disponivel: false,
    imagem:
      "https://images.unsplash.com/photo-1572695157366-5e585ab2b69f?auto=format&fit=crop&w=600&q=80",
    receita: [
      { id: 7, nome: "Tomate", quantidade: "0,12", unidade: "kg" },
      { id: 8, nome: "Azeite extravirgem", quantidade: "0,02", unidade: "L" },
    ],
  },
];

const IMAGEM_PADRAO_PRATO =
  "https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=600&q=80";

const RECEITA_INICIAL_FORM = [
  { id: 1, nome: "Arroz arbóreo", quantidade: "0,12", unidade: "kg" },
  { id: 2, nome: "Cogumelo fresco", quantidade: "0,10", unidade: "kg" },
  { id: 3, nome: "Parmesão", quantidade: "0,03", unidade: "kg" },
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

function verificarDisponibilidade(receita) {
  if (!receita || receita.length === 0) return true;
  return receita.every((item) => {
    const noEstoque = INGREDIENTES_ESTOQUE.find((e) => e.id === item.id);
    if (!noEstoque) return true;
    const qtdNecessaria = Number(String(item.quantidade).replace(",", ".")) || 0;
    return noEstoque.saldo > 0 && noEstoque.saldo >= qtdNecessaria;
  });
}

/* ========================
   PÁGINA
======================== */

export default function CardapioPage() {
  const navigate = useNavigate();
  const inputFotoRef = useRef(null);

  const [pratos, setPratos] = useState(PRATOS_INICIAIS);
  const [abaFiltro, setAbaFiltro] = useState("todos");

  // Formulário lateral (Novo prato)
  const [nomePrato, setNomePrato] = useState("");
  const [precoPrato, setPrecoPrato] = useState("");
  const [ingredienteSelecionado, setIngredienteSelecionado] = useState("");
  const [receitaForm, setReceitaForm] = useState(RECEITA_INICIAL_FORM);

  // Pop-up de feedback
  const [modalFeedback, setModalFeedback] = useState(null);

  // Modal CRUD: null | { modo: "visualizar" | "editar" | "excluir", prato }
  const [modalPrato, setModalPrato] = useState(null);
  const [editandoIngId, setEditandoIngId] = useState(null);
  const [adicionandoIngModal, setAdicionandoIngModal] = useState(false);
  const [formEdicao, setFormEdicao] = useState({
    nome: "",
    preco: "",
    imagem: "",
    disponivel: true,
    receita: [],
  });

  const totalDisponiveis = pratos.filter((p) => p.disponivel).length;
  const totalIndisponiveis = pratos.filter((p) => !p.disponivel).length;

  const pratosFiltrados = useMemo(() => {
    if (abaFiltro === "disponiveis") return pratos.filter((p) => p.disponivel);
    if (abaFiltro === "indisponiveis") return pratos.filter((p) => !p.disponivel);
    return pratos;
  }, [pratos, abaFiltro]);

  function handleLogout(e) {
    e.preventDefault();
    localStorage.removeItem("token");
    localStorage.removeItem("usuario");
    navigate("/login");
  }

  function handleAdicionarIngrediente(idStr) {
    setIngredienteSelecionado("");
    const id = Number(idStr);
    if (!id) return;

    const base = INGREDIENTES_ESTOQUE.find((i) => i.id === id);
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

  function handleSalvarNovoPrato(e) {
    e.preventDefault();

    const nomeLimpo = nomePrato.trim();
    const precoNum = parsePreco(precoPrato);

    if (
      nomeLimpo.length < 3 ||
      Number.isNaN(precoNum) ||
      precoNum <= 0 ||
      receitaForm.length === 0
    ) {
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao cadastrar novo prato.",
        descricao:
          "Ocorreu um erro ao tentar registrar um novo prato. Confira se todos os ingredientes já estão cadastrados. Se o problema persistir, consulte um técnico.",
      });
      return;
    }

    const disponivel = verificarDisponibilidade(receitaForm);
    const novoPrato = {
      id: Date.now(),
      nome: nomeLimpo,
      preco: precoNum,
      disponivel,
      imagem: IMAGEM_PADRAO_PRATO,
      receita: receitaForm,
    };

    setPratos((lista) => [novoPrato, ...lista]);
    setNomePrato("");
    setPrecoPrato("");
    setReceitaForm([]);
    setModalFeedback({
      tipo: "sucesso",
      titulo: "Novo prato adicionado com sucesso!",
      descricao:
        "Novo prato adicionado ao cardápio com sucesso. Você pode alterar a qualquer momento.",
    });
  }

  function abrirModalPrato(modo, prato) {
    setFormEdicao({
      nome: prato.nome,
      preco: `R$ ${prato.preco.toFixed(2).replace(".", ",")}`,
      imagem: prato.imagem,
      disponivel: prato.disponivel,
      receita: prato.receita.map((r) => ({ ...r })),
    });
    setEditandoIngId(null);
    setAdicionandoIngModal(false);
    setModalPrato({ modo, prato });
  }

  function handleUploadFoto(e) {
    const arquivo = e.target.files?.[0];
    if (!arquivo) return;
    const urlPreview = URL.createObjectURL(arquivo);
    setFormEdicao((f) => ({ ...f, imagem: urlPreview }));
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

    const base = INGREDIENTES_ESTOQUE.find((i) => i.id === id);
    if (!base || formEdicao.receita.some((r) => r.id === id)) return;

    setFormEdicao((f) => ({
      ...f,
      receita: [
        ...f.receita,
        { id: base.id, nome: base.nome, quantidade: "0,10", unidade: base.unidade },
      ],
    }));
  }

  function handleSalvarEdicao(e) {
    e.preventDefault();
    if (!modalPrato) return;

    const nomeLimpo = formEdicao.nome.trim();
    const precoNum = parsePreco(formEdicao.preco);

    if (nomeLimpo.length < 3 || Number.isNaN(precoNum) || precoNum <= 0) {
      setModalPrato(null);
      setModalFeedback({
        tipo: "erro",
        titulo: "Erro ao atualizar prato.",
        descricao: "Confira o nome e o valor de venda do prato e tente novamente.",
      });
      return;
    }

    setPratos((lista) =>
      lista.map((p) =>
        p.id === modalPrato.prato.id
          ? {
              ...p,
              nome: nomeLimpo,
              preco: precoNum,
              imagem: formEdicao.imagem,
              disponivel: formEdicao.disponivel,
              receita: formEdicao.receita,
            }
          : p
      )
    );
    setModalPrato(null);
    setModalFeedback({
      tipo: "sucesso",
      titulo: "Prato atualizado com sucesso!",
      descricao: `As informações de "${nomeLimpo}" foram atualizadas no cardápio da casa.`,
    });
  }

  function handleConfirmarExclusao() {
    if (!modalPrato) return;
    const removido = modalPrato.prato;
    setPratos((lista) => lista.filter((p) => p.id !== removido.id));
    setModalPrato(null);
    setModalFeedback({
      tipo: "sucesso",
      titulo: "Prato removido do cardápio!",
      descricao: `"${removido.nome}" foi excluído da lista de pratos disponíveis.`,
    });
  }

  return (
    <div className="crd-layout">
      {/* ===== POP-UP DE FEEDBACK ===== */}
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

      {/* ===== MODAL CRUD: VISUALIZAR / EDITAR / EXCLUIR PRATO ===== */}
      {modalPrato && (
        <div
          className="crd-overlay"
          role="dialog"
          aria-modal="true"
          onClick={() => setModalPrato(null)}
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
              onClick={() => setModalPrato(null)}
            >
              ×
            </button>

            <h3 className="crd-modal__titulo">
              {modalPrato.modo === "visualizar" && "Dados do prato"}
              {modalPrato.modo === "editar" && "Editar dados do prato"}
              {modalPrato.modo === "excluir" && "Excluir prato"}
            </h3>

            {/* Input oculto para upload de foto */}
            <input
              ref={inputFotoRef}
              type="file"
              accept="image/*"
              className="crd-input-file-oculto"
              onChange={handleUploadFoto}
            />

            {/* Foto centralizada com badge de status */}
            <div className="crd-modal__foto-box">
              <div className="crd-modal__foto-wrap">
                <img
                  src={formEdicao.imagem}
                  alt={formEdicao.nome}
                  className="crd-modal__foto"
                />
                {modalPrato.modo === "editar" ? (
                  <button
                    type="button"
                    className={`crd-card__status crd-card__status--clicavel ${
                      formEdicao.disponivel
                        ? "crd-card__status--disponivel"
                        : "crd-card__status--indisponivel"
                    }`}
                    onClick={() =>
                      setFormEdicao((f) => ({ ...f, disponivel: !f.disponivel }))
                    }
                    title="Clique para alternar disponibilidade"
                  >
                    {formEdicao.disponivel ? "Disponível ▾" : "Indisponível ▾"}
                  </button>
                ) : (
                  <span
                    className={`crd-card__status ${
                      formEdicao.disponivel
                        ? "crd-card__status--disponivel"
                        : "crd-card__status--indisponivel"
                    }`}
                  >
                    {formEdicao.disponivel ? "Disponível" : "Indisponível"}
                  </span>
                )}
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
                  />
                  {modalPrato.modo === "editar" && <IconeLapis />}
                </div>
              </label>

              {/* Composição por porção */}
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
                        {INGREDIENTES_ESTOQUE.map((ing) => (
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

            {modalPrato.modo === "visualizar" && (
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
                  onClick={() => inputFotoRef.current?.click()}
                >
                  Upload da foto
                </button>
                <button
                  type="button"
                  className="crd-modal__btn crd-modal__btn--vermelho"
                  onClick={() => setModalPrato(null)}
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  className="crd-modal__btn crd-modal__btn--verde"
                >
                  Salvar
                </button>
              </div>
            )}

            {modalPrato.modo === "excluir" && (
              <div className="crd-modal__acoes">
                <button
                  type="button"
                  className="crd-modal__btn crd-modal__btn--verde"
                  onClick={() => setModalPrato(null)}
                >
                  Cancelar
                </button>
                <button
                  type="button"
                  className="crd-modal__btn crd-modal__btn--vermelho"
                  onClick={handleConfirmarExclusao}
                >
                  Excluir
                </button>
              </div>
            )}
          </form>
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
            {MENU.map((item) => (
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
          <span>Administrador</span>
          <a href="/login" onClick={handleLogout}>
            Sair da conta
          </a>
        </div>
      </aside>

      {/* ===== CONTEÚDO PRINCIPAL ===== */}
      <div className="crd-main">
        <header className="topbar">
          <span className="topbar__breadcrumb">Operação / Cardápio</span>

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

        <main className="crd-content">
          {/* Banner superior */}
          <section className="crd-banner">
            <h4>Cardápio da casa</h4>
            <p>Pratos e receitas. Edição exclusiva da administração.</p>
          </section>

          {/* Barra de abas + selo Edição Restrita */}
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

          {/* Grid principal: Cards de pratos à esquerda + Novo prato à direita */}
          <div className="crd-grid">
            <section className="crd-lista-secao">
              <h3 className="crd-subtitulo">Pratos cadastrados</h3>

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

                    <strong className="crd-card__nome">{prato.nome}</strong>

                    <div
                      className="crd-card__rodape"
                      onClick={(e) => e.stopPropagation()}
                    >
                      <span className="crd-card__preco">
                        {formatarPreco(prato.preco)}
                      </span>
                      <div className="crd-card__acoes">
                        <button
                          type="button"
                          className="crd-acao"
                          onClick={() => abrirModalPrato("editar", prato)}
                        >
                          Editar
                        </button>
                        <span>/</span>
                        <button
                          type="button"
                          className="crd-acao"
                          onClick={() => abrirModalPrato("excluir", prato)}
                        >
                          Excluir
                        </button>
                      </div>
                    </div>
                  </article>
                ))}
              </div>
            </section>

            {/* Formulário lateral: Novo prato */}
            <form className="crd-form" onSubmit={handleSalvarNovoPrato} noValidate>
              <h3>Novo prato</h3>

              <label className="crd-campo">
                <span>Nome do prato</span>
                <input
                  type="text"
                  className="crd-input"
                  placeholder="Digite o nome"
                  value={nomePrato}
                  onChange={(e) => setNomePrato(e.target.value)}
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
                />
              </label>

              <label className="crd-campo">
                <span>Ingredientes do estoque</span>
                <select
                  className="crd-input"
                  value={ingredienteSelecionado}
                  onChange={(e) => handleAdicionarIngrediente(e.target.value)}
                >
                  <option value="">Selecionar ingrediente cadastrado</option>
                  {INGREDIENTES_ESTOQUE.map((ing) => (
                    <option key={ing.id} value={ing.id}>
                      {ing.nome} ({ing.unidade})
                    </option>
                  ))}
                </select>
              </label>

              <div className="crd-composicao">
                <span className="crd-composicao__titulo">COMPOSIÇÃO POR PORÇÃO</span>

                {receitaForm.length === 0 ? (
                  <p className="crd-composicao__vazio">
                    Nenhum ingrediente adicionado à receita.
                  </p>
                ) : (
                  <ul className="crd-composicao__lista">
                    {receitaForm.map((item) => (
                      <li key={item.id} className="crd-composicao__item">
                        <span className="crd-composicao__nome">{item.nome}</span>
                        <div className="crd-composicao__direita">
                          <input
                            type="text"
                            className="crd-composicao__qtd"
                            value={item.quantidade}
                            aria-label={`Quantidade de ${item.nome}`}
                            onChange={(e) =>
                              handleAtualizarQtdReceita(item.id, e.target.value)
                            }
                          />
                          <span className="crd-composicao__un">{item.unidade}</span>
                          <button
                            type="button"
                            className="crd-composicao__remover"
                            onClick={() => handleRemoverIngrediente(item.id)}
                          >
                            Remover
                          </button>
                        </div>
                      </li>
                    ))}
                  </ul>
                )}
              </div>

              <p className="crd-form__dica">
                Não encontrou um ingrediente?{" "}
                <button
                  type="button"
                  className="crd-form__link-estoque"
                  onClick={() => navigate("/estoque")}
                >
                  Cadastre-o no estoque
                </button>{" "}
                antes de adicioná-lo à receita.
              </p>

              <button type="submit" className="crd-btn-salvar">
                Salvar prato
              </button>
            </form>
          </div>

          <p className="crd-rodape-nota">
            Disponibilidade calculada pelos ingredientes da receita. A equipe não pode
            selecionar pratos indisponíveis.
          </p>
        </main>
      </div>
    </div>
  );
}