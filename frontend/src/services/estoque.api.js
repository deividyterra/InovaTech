const BASE_URL = "/api/ingrediente";
const MINIMOS_STORAGE_KEY = "padrebueno_estoque_minimos";

function getAuthHeaders() {
  const token = localStorage.getItem("token");
  return {
    "Content-Type": "application/json",
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
  };
}

async function tratarResposta(response) {
  if (response.status === 204) return null;

  const texto = await response.text();
  let dados = null;
  try {
    dados = texto ? JSON.parse(texto) : null;
  } catch {
    dados = texto;
  }

  if (!response.ok) {
    if (response.status === 401) {
      throw new Error("Sessão expirada. Faça login novamente para continuar.");
    }
    if (response.status === 403) {
      throw new Error("Apenas administradores podem gerenciar o estoque.");
    }

    const mensagem =
      // Erros de validação por campo vêm primeiro: o "message" do Spring é genérico
      // ("Validation failed for object=...") e esconde o motivo real.
      (Array.isArray(dados?.errors) &&
        [...new Set(dados.errors.map((e) => e?.defaultMessage).filter(Boolean))].join(" · ")) ||
      dados?.message ||
      dados?.erro ||
      `Erro ${response.status} ao comunicar com o servidor.`;
    throw new Error(mensagem);
  }

  return dados;
}

/* ========================
   PERSISTÊNCIA LOCAL DE ESTOQUE MÍNIMO
   (enquanto a entidade Ingrediente no Java não possui coluna minimo)
======================== */

function lerMinimosLocais() {
  try {
    const bruto = localStorage.getItem(MINIMOS_STORAGE_KEY);
    return bruto ? JSON.parse(bruto) : {};
  } catch {
    return {};
  }
}

function salvarMinimoLocal(id, minimo) {
  const mapa = lerMinimosLocais();
  mapa[String(id)] = Number(minimo);
  localStorage.setItem(MINIMOS_STORAGE_KEY, JSON.stringify(mapa));
}

function removerMinimoLocal(id) {
  const mapa = lerMinimosLocais();
  delete mapa[String(id)];
  localStorage.setItem(MINIMOS_STORAGE_KEY, JSON.stringify(mapa));
}

/* ========================
   NORMALIZAÇÃO BACK -> FRONT
======================== */

function formatarUnidadeFront(unidadeApi) {
  const u = String(unidadeApi || "KG").toUpperCase();
  if (u === "L") return "L";
  return u.toLowerCase(); // "kg", "g", "ml", "un"
}

function normalizarIngrediente(item) {
  const minimos = lerMinimosLocais();
  const minimoSalvo = minimos[String(item.id)];

  return {
    id: item.id,
    nome: item.nome,
    unidade: formatarUnidadeFront(item.unidadeMedida),
    saldo: Number(item.quantidadeEstoque ?? 0),
    minimo: typeof minimoSalvo === "number" && !Number.isNaN(minimoSalvo) ? minimoSalvo : 2,
    atualizadoEm: item.atualizadoEm || null,
  };
}

/* ========================
   ENDPOINTS (/api/ingrediente)
======================== */

export async function listarIngredientes() {
  const res = await fetch(BASE_URL, {
    method: "GET",
    headers: getAuthHeaders(),
  });
  const lista = await tratarResposta(res);
  return Array.isArray(lista) ? lista.map(normalizarIngrediente) : [];
}

export async function cadastrarIngrediente({ nome, unidade, saldo = 0, minimo = 2 }) {
  const unidadeApi = String(unidade || "KG").trim().toUpperCase();

  // 1. O back-end cria o ingrediente inicialmente com quantidadeEstoque = 0
  const resCadastro = await fetch(`${BASE_URL}/cadastro`, {
    method: "POST",
    headers: getAuthHeaders(),
    body: JSON.stringify({
      nome: nome.trim(),
      unidadeMedida: unidadeApi,
    }),
  });
  let criado = await tratarResposta(resCadastro);

  // 2. Se o usuário já informou saldo inicial > 0, atualiza o estoque logo em seguida
  const saldoNum = Number(saldo) || 0;
  if (saldoNum > 0 && criado?.id) {
    const resAtualiza = await fetch(`${BASE_URL}/${criado.id}`, {
      method: "PUT",
      headers: getAuthHeaders(),
      body: JSON.stringify({
        nome: nome.trim(),
        unidadeMedida: unidadeApi,
        quantidadeEstoque: saldoNum,
      }),
    });
    criado = await tratarResposta(resAtualiza);
  }

  if (criado?.id) {
    salvarMinimoLocal(criado.id, Number(minimo) || 0);
  }

  return normalizarIngrediente(criado);
}

export async function atualizarIngrediente(id, { nome, unidade, saldo, minimo }) {
  const unidadeApi = String(unidade || "KG").trim().toUpperCase();

  const res = await fetch(`${BASE_URL}/${id}`, {
    method: "PUT",
    headers: getAuthHeaders(),
    body: JSON.stringify({
      nome: nome.trim(),
      unidadeMedida: unidadeApi,
      quantidadeEstoque: Number(saldo) || 0,
    }),
  });

  const atualizado = await tratarResposta(res);

  if (typeof minimo === "number" && !Number.isNaN(minimo)) {
    salvarMinimoLocal(id, minimo);
  }

  return normalizarIngrediente(atualizado);
}

export async function excluirIngrediente(id) {
  const res = await fetch(`${BASE_URL}/${id}`, {
    method: "DELETE",
    headers: getAuthHeaders(),
  });
  await tratarResposta(res);
  removerMinimoLocal(id);
  return true;
}