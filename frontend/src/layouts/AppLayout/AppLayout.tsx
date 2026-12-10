import { useEffect, useState } from "react";
import { Navigate, Outlet, useOutletContext } from "react-router-dom";
import { Sidebar } from "../../components/Sidebar/Sidebar";
import { getApiError } from "../../services/api";
import { orcamentoService } from "../../services/orcamentoService";
import type { RoleUsuario } from "../../types/usuario";
import "./AppLayout.css";

export function InicioApp() {
    const perfil = useOutletContext<RoleUsuario>();
    return <Navigate to={perfil === 'ADMIN' ? '/app/geral' : '/app/meu-painel'} replace />;
}

export function AppLayout() {
    const [perfil, setPerfil] = useState<RoleUsuario>();
    const [erro, setErro] = useState('');
    const [tentativa, setTentativa] = useState(0);
    const logado = Boolean(localStorage.getItem('session'));

    useEffect(() => {
        if (!logado) return;

        let ativo = true;
        void orcamentoService.consultarPerfil()
            .then((role) => { if (ativo) setPerfil(role); })
            .catch((error: unknown) => {
                if (ativo) setErro(getApiError(error, 'Não foi possível consultar seu perfil.'));
            });
        return () => { ativo = false; };
    }, [logado, tentativa]);

    if (!logado) return <Navigate to="/auth/login" replace />;

    return (
        <div className="app-layout">
            {perfil && <Sidebar perfil={perfil} />}

            <main className="app-content" aria-busy={!perfil && !erro}>
                {perfil ? <Outlet context={perfil} /> : (
                    <div className="app-session-status">
                        {erro ? (
                            <div>
                                <p role="alert">{erro}</p>
                                <button type="button" onClick={() => {
                                    setErro('');
                                    setTentativa((atual) => atual + 1);
                                }}>Tentar novamente</button>
                            </div>
                        ) : <p role="status">Carregando seu perfil…</p>}
                    </div>
                )}
            </main>
        </div>
    );
}
