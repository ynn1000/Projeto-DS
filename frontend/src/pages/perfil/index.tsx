import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { getApiError } from '../../services/api';
import { usuarioService } from '../../services/UsuarioService';
import type { PerfilUsuario } from '../../types/usuario';
import './perfil.css';

const formatadorData = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'long' });
const formatadorNumero = new Intl.NumberFormat('pt-BR');

const cursos: Record<PerfilUsuario['curso'], string> = {
    CCOMP: 'Ciência da Computação',
    ENGCOMP: 'Engenharia da Computação',
    DESIGN: 'Design',
    OUTRO: 'Outro',
};

function formatarData(valor: string) {
    const data = new Date(valor);
    return Number.isNaN(data.getTime()) ? 'Não informado' : formatadorData.format(data);
}

function formatarSemestre(valor: string) {
    const resultado = /^(\d{4})(\d)$/.exec(valor);
    return resultado ? `${resultado[1]}.${resultado[2]}` : valor || 'Não informado';
}

export function Perfil() {
    const navegar = useNavigate();
    const [perfil, setPerfil] = useState<PerfilUsuario | null>(null);
    const [erro, setErro] = useState('');
    const [tentativa, setTentativa] = useState(0);

    function sair() {
        localStorage.removeItem('session');
        navegar('/auth/login', { replace: true });
    }

    useEffect(() => {
        let ativo = true;
        void usuarioService.consultarMeuPerfil()
            .then((dados) => { if (ativo) setPerfil(dados); })
            .catch((error: unknown) => {
                if (ativo) setErro(getApiError(error, 'Não foi possível carregar seu perfil.'));
            });
        return () => { ativo = false; };
    }, [tentativa]);

    return (
        <>
            <header className="app-page-header">
                <div>
                    <h1>Meu perfil</h1>
                    <p className="page-header-breadcrumb">Hut8 / Minha conta / Perfil</p>
                </div>
                <button type="button" className="page-header-action perfil-sair" onClick={sair}>Sair</button>
            </header>

            <div className="perfil-conteudo" aria-busy={!perfil && !erro}>
                {erro ? (
                    <section className="perfil-card perfil-erro">
                        <p role="alert">{erro}</p>
                        <button type="button" onClick={() => {
                            setErro('');
                            setPerfil(null);
                            setTentativa((atual) => atual + 1);
                        }}>Tentar novamente</button>
                    </section>
                ) : perfil === null ? (
                    <p className="perfil-card" role="status">Carregando seu perfil…</p>
                ) : (
                    <>
                        <section className="perfil-card perfil-resumo">
                            <div>
                                <p className="perfil-etiqueta">Conta pessoal</p>
                                <h2>{perfil.nome}</h2>
                                <p>{perfil.email}</p>
                            </div>
                            <span className={perfil.ativo ? 'perfil-status perfil-ativo' : 'perfil-status'}>
                                {perfil.ativo ? 'Conta ativa' : 'Conta inativa'}
                            </span>
                        </section>

                        <section className="perfil-card perfil-solicitacoes">
                            <div>
                                <p className="perfil-etiqueta">Atividade</p>
                                <h2>Solicitações realizadas</h2>
                            </div>
                            <strong>{formatadorNumero.format(perfil.totalSolicitacoes)}</strong>
                            <Link to="/app/orcamentos">Ver minhas solicitações</Link>
                        </section>

                        <section className="perfil-card">
                            <h2>Informações da conta</h2>
                            <dl className="perfil-detalhes">
                                <div><dt>Matrícula</dt><dd>{perfil.matricula || 'Não informada'}</dd></div>
                                <div><dt>Curso</dt><dd>{cursos[perfil.curso] ?? perfil.curso}</dd></div>
                                <div><dt>Semestre de ingresso</dt><dd>{formatarSemestre(perfil.semestreIngresso)}</dd></div>
                                <div><dt>Tipo de acesso</dt><dd>{perfil.role === 'ADMIN' ? 'Administrador' : 'Colaborador'}</dd></div>
                                <div><dt>Membro desde</dt><dd>{formatarData(perfil.dataCriacao)}</dd></div>
                            </dl>
                        </section>
                        <p className="perfil-nota">Estas informações são visíveis apenas para você nesta página.</p>
                    </>
                )}
            </div>
        </>
    );
}
