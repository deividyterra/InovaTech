import { BrowserRouter, Routes, Route, Navigate, useLocation } from "react-router-dom";
import { obterSessaoAtual } from "../../services/sessao";
import LoginPage from "../../features/auth/LoginPage";
import UsuariosPage from "../../features/usuario/UsuariosPage";
import VisaoGeralPage from "../../features/estatisticas/VisaoGeralPage";
import PedidosKanbanPage from "../../features/pedidos/PedidosKanbanPage";
import EstoquePage from "../../features/estoque/EstoquePage";
import CardapioPage from "../../features/prato/CardapioPage";
import GarcomPedidosPage from "../../features/atendimento/GarcomPedidosPage";
import CozinhaTvPage from "../../features/cozinha/CozinhaTvPage";

function RotaProtegida({ perfisPermitidos, children }) {
  const location = useLocation();
  const sessao = obterSessaoAtual();

  if (!sessao) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }

  if (Array.isArray(perfisPermitidos) && perfisPermitidos.length > 0) {
    if (!perfisPermitidos.includes(sessao.perfil)) {
      const destino =
        sessao.rotaInicial && sessao.rotaInicial !== location.pathname
          ? sessao.rotaInicial
          : "/login";
      return <Navigate to={destino} replace />;
    }
  }

  return children;
}

function RotaPublicaLogin() {
  const sessao = obterSessaoAtual();

  if (sessao?.rotaInicial && sessao.rotaInicial !== "/login") {
    return <Navigate to={sessao.rotaInicial} replace />;
  }

  return <LoginPage />;
}

function RotaRaiz() {
  const sessao = obterSessaoAtual();
  return <Navigate to={sessao?.rotaInicial || "/login"} replace />;
}

export function AppRoutes() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<RotaRaiz />} />
        <Route path="/login" element={<RotaPublicaLogin />} />

        <Route
          path="/usuarios"
          element={
            <RotaProtegida perfisPermitidos={["ADMINISTRADOR"]}>
              <UsuariosPage />
            </RotaProtegida>
          }
        />

        <Route
          path="/visao-geral"
          element={
            <RotaProtegida perfisPermitidos={["ADMINISTRADOR", "GESTOR_PEDIDOS"]}>
              <VisaoGeralPage />
            </RotaProtegida>
          }
        />

        <Route
          path="/pedidos"
          element={
            <RotaProtegida
              perfisPermitidos={["ADMINISTRADOR", "GESTOR_PEDIDOS", "CAIXA"]}
            >
              <PedidosKanbanPage />
            </RotaProtegida>
          }
        />

        <Route
          path="/estoque"
          element={
            <RotaProtegida
              perfisPermitidos={["ADMINISTRADOR", "GESTOR_PEDIDOS", "CHEF_COZINHA"]}
            >
              <EstoquePage />
            </RotaProtegida>
          }
        />

        <Route
          path="/cardapio"
          element={
            <RotaProtegida
              perfisPermitidos={[
                "ADMINISTRADOR",
                "GESTOR_PEDIDOS",
                "GARCOM",
                "CHEF_COZINHA",
              ]}
            >
              <CardapioPage />
            </RotaProtegida>
          }
        />

        <Route
          path="/garcom-pedidos"
          element={
            <RotaProtegida perfisPermitidos={["ADMINISTRADOR", "GARCOM"]}>
              <GarcomPedidosPage />
            </RotaProtegida>
          }
        />

        <Route
          path="/cozinha-tv"
          element={
            <RotaProtegida perfisPermitidos={["ADMINISTRADOR", "CHEF_COZINHA"]}>
              <CozinhaTvPage />
            </RotaProtegida>
          }
        />

        <Route
          path="/dashboard"
          element={
            <RotaProtegida>
              <h1>Dashboard Principal</h1>
            </RotaProtegida>
          }
        />

        <Route path="*" element={<RotaRaiz />} />
      </Routes>
    </BrowserRouter>
  );
}