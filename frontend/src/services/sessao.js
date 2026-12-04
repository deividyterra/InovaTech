const ROTAS_POR_PERFIL = {
  ADMINISTRADOR: "/usuarios",
  ADMIN: "/usuarios",
  GESTOR_PEDIDOS: "/pedidos",
  GARCOM: "/garcom-pedidos",
  CHEF_COZINHA: "/cozinha-tv",
  CAIXA: "/pedidos",
};

const LABELS_PERFIL = {
  ADMINISTRADOR: "Administrador",
  ADMIN: "Administrador",
  GESTOR_PEDIDOS: "Gestor de pedidos",
  GARCOM: "Garçom",
  CHEF_COZINHA: "Chef de cozinha",
  CAIXA: "Caixa",
};

function decodificarPayloadJwt(token) {
  try {
    const partePayload = token.split(".")[1];
    if (!partePayload) return null;
    const base64 = partePayload.replace(/-/g, "+").replace(/_/g, "/");
    const json = decodeURIComponent(
      atob(base64)
        .split("")
        .map((c) => "%" + ("00" + c.charCodeAt(0).toString(16)).slice(-2))
        .join("")
    );
    return JSON.parse(json);
  } catch {
    return null;
  }
}

function extrairPerfilPayload(payload) {
  const bruto =
    payload.perfil ||
    payload.role ||
    (Array.isArray(payload.roles) ? payload.roles[0] : "") ||
    (Array.isArray(payload.authorities) ? payload.authorities[0] : "");

  const normalizado = String(bruto || "")
    .replace(/^ROLE_/i, "")
    .trim()
    .toUpperCase();

  return normalizado === "ADMIN" ? "ADMINISTRADOR" : normalizado;
}

export function obterSessaoAtual() {
  const token = localStorage.getItem("token");
  if (!token) return null;

  const payload = decodificarPayloadJwt(token);
  if (!payload) return null;

  if (payload.exp && Date.now() >= payload.exp * 1000) {
    encerrarSessaoLocal();
    return null;
  }

  const perfil = extrairPerfilPayload(payload);
  if (!perfil) return null;

  let usuarioExtra = {};
  try {
    usuarioExtra = JSON.parse(localStorage.getItem("usuario") || "{}");
  } catch {
    usuarioExtra = {};
  }

  const idToken = payload.sub ? Number(payload.sub) : null;
  const mesmoUsuario =
    !idToken || !usuarioExtra?.id || Number(usuarioExtra.id) === idToken;
  const dadosUsuario = mesmoUsuario ? usuarioExtra : {};

  return {
    id: idToken || dadosUsuario.id || null,
    perfil,
    cargoLabel: LABELS_PERFIL[perfil] || perfil,
    nome: dadosUsuario.nome || payload.nome || LABELS_PERFIL[perfil] || "Usuário",
    email: dadosUsuario.email || payload.email || "",
    rotaInicial: ROTAS_POR_PERFIL[perfil] || "/login",
  };
}

export function encerrarSessaoLocal() {
  localStorage.removeItem("token");
  localStorage.removeItem("usuario");
}