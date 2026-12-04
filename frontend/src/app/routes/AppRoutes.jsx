import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import LoginPage from '../../features/auth/LoginPage';
import UsuariosPage from '../../features/usuario/UsuariosPage';
import VisaoGeralPage from '../../features/estatisticas/VisaoGeralPage';
import PedidosKanbanPage from '../../features/pedidos/PedidosKanbanPage';
import EstoquePage from '../../features/estoque/EstoquePage';
import CardapioPage from '../../features/prato/CardapioPage';
import GarcomPedidosPage from "../../features/atendimento/GarcomPedidosPage";
import CozinhaTvPage from "../../features/cozinha/CozinhaTvPage";

export function AppRoutes() {
  return (
    <BrowserRouter>
      <Routes>
        {/* Rota inicial, redireciona para /login por enquanto */}
        <Route path="/" element={<Navigate to="/login" replace />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/usuarios" element={<UsuariosPage />} />
        <Route path="/visao-geral" element={<VisaoGeralPage />} />
        <Route path="/pedidos" element={<PedidosKanbanPage />} />
        <Route path="/estoque" element={<EstoquePage />} />
        <Route path="/cardapio" element={<CardapioPage />} />
        <Route path="/garcom-pedidos" element={<GarcomPedidosPage />} />
        <Route path="/cozinha-tv" element={<CozinhaTvPage />} />

        {/* telas provisórias até criarmos os componentes reais dentro de features/ */}
        <Route path="/dashboard" element={<h1>Dashboard Principal</h1>} />
        
        {/* rota coringa para URLs inexistentes, página em construção ainda */}
        <Route path="*" element={<h1>404 - Página não encontrada</h1>} />
      </Routes>
    </BrowserRouter>
  );
}