import { createBrowserRouter, Navigate, RouterProvider } from 'react-router-dom';
import { Login } from './pages/login';
import { Dashboard } from './pages/dashboard';
import { Distribuicao } from './pages/distribuicao';
import { Metas } from './pages/metas';
import { MeuPainel } from './pages/meu_painel';
import { Equipe } from './pages/equipe'
import { AppLayout, InicioApp } from './layouts/AppLayout/AppLayout';
import { ContratoDetalhes, Contratos } from './pages/contratos';
import { Documentos } from './pages/documentos';
import { Orcamentos } from './pages/solicitar_orcamento/Orcamentos';
import { OrcamentoDetalhes } from './pages/solicitar_orcamento/OrcamentoDetalhes';
import { SolicitarOrcamento } from './pages/solicitar_orcamento';
import { NovaTransacao, Transacoes } from './pages/transacoes'
import { Perfil } from './pages/perfil';

const router = createBrowserRouter([
    { path: '/', element: <Navigate to="/auth/login" replace /> },
    { path: '/auth/login', element: <Login /> },
    {
        path: '/app',
        element: <AppLayout />,
        children: [
            { index: true, element: <InicioApp /> },
            { path: 'geral', element: <Dashboard /> },
            { path: 'meu-painel', element: <MeuPainel /> },
            {
                path: 'transacoes',
                children: [
                    { index: true, element: <Transacoes /> },
                    { path: 'nova', element: <NovaTransacao /> },
                ],
            },
            { path: 'documentos', element: <Documentos /> },
            { path: 'contratos', element: <Contratos /> },
            { path: 'contratos/:id', element: <ContratoDetalhes /> },
            {
                path: 'orcamentos',
                children: [
                    { index: true, element: <Orcamentos /> },
                    { path: 'solicitar', element: <SolicitarOrcamento /> },
                    { path: ':id', element: <OrcamentoDetalhes /> },
                ],
            },
            { path: 'distribuicao', element: <Distribuicao /> },
            { path: 'metas', element: <Metas /> },
            { path: 'equipe', element: <Equipe /> },
            { path: 'perfil', element: <Perfil /> },
        ],
    },
]);

export function App() {
    return <RouterProvider router={router} />;
}
