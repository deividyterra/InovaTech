const BASE_URL = "/api/prato";
const FOTOS_STORAGE_KEY = "padrebueno_pratos_fotos";

export const IMAGEM_PADRAO_PRATO =
  "https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=600&q=80";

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
      throw new Error("Apenas administradores podem gerenciar os pratos do cardápio.");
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
   PERSISTÊNCIA LOCAL DE FOTOS DOS PRATOS
   (enquanto a entidade Prato no Java não possui coluna de imagem)
======================== */

function lerFotosLocais() {
  try {
    const bruto = localStorage.getItem(FOTOS_STORAGE_KEY);
    return bruto ? JSON.parse(bruto) : {};
  } catch {
    return {};
  }
}

export function salvarFotoPratoLocal(id, dataUrl) {
  if (!id || !dataUrl) return;
  const mapa = lerFotosLocais();
  mapa[String(id)] = dataUrl;
  localStorage.setItem(FOTOS_STORAGE_KEY, JSON.stringify(mapa));
}

function removerFotoPratoLocal(id) {
  const mapa = lerFotosLocais();
  delete mapa[String(id)];
  localStorage.setItem(FOTOS_STORAGE_KEY, JSON.stringify(mapa));
}

export function converterArquivoParaDataUrl(arquivo) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => {
      const img = new Image();
      img.onload = () => {
        const maxLargura = 640;
        const escala = Math.min(1, maxLargura / img.width);
        const canvas = document.createElement("canvas");
        canvas.width = Math.round(img.width * escala);
        canvas.height = Math.round(img.height * escala);
        const ctx = canvas.getContext("2d");
        ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
        resolve(canvas.toDataURL("image/jpeg", 0.82));
      };
      img.onerror = () => resolve(String(reader.result));
      img.src = String(reader.result);
    };
    reader.onerror = () => reject(new Error("Não foi possível ler a imagem selecionada."));
    reader.readAsDataURL(arquivo);
  });
}

/* ========================
   NORMALIZAÇÃO BACK <-> FRONT
======================== */

function formatarUnidadeFront(unidadeApi) {
  const u = String(unidadeApi || "KG").toUpperCase();
  return u === "L" ? "L" : u.toLowerCase();
}

function formatarQtdReceitaFront(qtd) {
  const num = Number(qtd ?? 0);
  if (Number.isInteger(num)) return String(num);
  return num.toLocaleString("pt-BR", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 3,
  });
}

function parseNumeroDecimal(valor) {
  if (typeof valor === "number") return valor;
  const limpo = String(valor ?? "").replace(",", ".").trim();
  const num = Number(limpo);
  return Number.isFinite(num) ? num : 0;
}

function normalizarPrato(item) {
  const fotos = lerFotosLocais();
  const receita = Array.isArray(item.ingredientes)
    ? item.ingredientes.map((ing) => ({
        id: ing.idIngrediente,
        nome: ing.nome,
        quantidade: formatarQtdReceitaFront(ing.quantidade),
        unidade: formatarUnidadeFront(ing.unidadeMedida),
      }))
    : [];

  return {
    id: item.id,
    nome: item.nome,
    descricao: item.descricao || "",
    preco: Number(item.preco ?? 0),
    disponivel: typeof item.disponivel === "boolean" ? item.disponivel : true,
    imagem: fotos[String(item.id)] || IMAGEM_PADRAO_PRATO,
    receita,
  };
}

function montarPayloadPrato({ nome, descricao = "", preco, receita }) {
  return {
    nome: nome.trim(),
    descricao: descricao?.trim() ? descricao.trim() : null,
    preco: Number(Number(preco).toFixed(2)),
    ingredientes: (receita || []).map((r) => ({
      idIngrediente: Number(r.id),
      quantidade: parseNumeroDecimal(r.quantidade),
    })),
  };
}

/* ========================
   ENDPOINTS (/api/prato)
======================== */

export async function listarPratosCardapio() {
  const res = await fetch(`${BASE_URL}/menu`, {
    method: "GET",
    headers: getAuthHeaders(),
  });
  const lista = await tratarResposta(res);
  return Array.isArray(lista) ? lista.map(normalizarPrato) : [];
}

export async function cadastrarPrato({ nome, descricao = "", preco, receita, imagem }) {
  const res = await fetch(`${BASE_URL}/cadastro`, {
    method: "POST",
    headers: getAuthHeaders(),
    body: JSON.stringify(montarPayloadPrato({ nome, descricao, preco, receita })),
  });
  const criado = await tratarResposta(res);

  if (criado?.id && imagem && imagem !== IMAGEM_PADRAO_PRATO) {
    salvarFotoPratoLocal(criado.id, imagem);
  }

  return normalizarPrato(criado);
}

export async function atualizarPrato(id, { nome, descricao = "", preco, receita, imagem }) {
  const res = await fetch(`${BASE_URL}/${id}`, {
    method: "PUT",
    headers: getAuthHeaders(),
    body: JSON.stringify(montarPayloadPrato({ nome, descricao, preco, receita })),
  });
  const atualizado = await tratarResposta(res);

  if (imagem && imagem !== IMAGEM_PADRAO_PRATO) {
    salvarFotoPratoLocal(id, imagem);
  }

  return normalizarPrato(atualizado);
}

export async function excluirPrato(id) {
  const res = await fetch(`${BASE_URL}/${id}`, {
    method: "DELETE",
    headers: getAuthHeaders(),
  });
  await tratarResposta(res);
  removerFotoPratoLocal(id);
  return true;
}