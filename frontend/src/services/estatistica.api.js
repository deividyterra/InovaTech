const BASE_URL = "/api/estatistica";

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
      throw new Error("Apenas administradores podem consultar as estatísticas.");
    }

    const mensagem =
      dados?.message ||
      dados?.erro ||
      `Erro ${response.status} ao carregar estatísticas.`;
    throw new Error(mensagem);
  }

  return dados;
}

/**
 * Consulta GET /api/estatistica?inicio=YYYY-MM-DD&fim=YYYY-MM-DD
 */
export async function consultarEstatisticas({ inicio, fim } = {}) {
  const params = new URLSearchParams();
  if (inicio) params.set("inicio", inicio);
  if (fim) params.set("fim", fim);

  const query = params.toString();
  const url = query ? `${BASE_URL}?${query}` : BASE_URL;

  const res = await fetch(url, {
    method: "GET",
    headers: getAuthHeaders(),
  });

  return tratarResposta(res);
}