import { useEffect, useState } from 'react';
import { Link, Navigate, useOutletContext } from 'react-router-dom';
import { getApiError } from '../../services/api';
import { orcamentoService } from '../../services/orcamentoService';
import { usuarioService } from '../../services/UsuarioService';
import type { Orcamento } from '../../types/orcamento';
import type { RoleUsuario } from '../../types/usuario';
import { data } from '../solicitar_orcamento/formatos';
import './meu-painel.css';

const numeroPedidos = new Intl.NumberFormat('pt-BR');

export function MeuPainel() {
    const perfil = useOutletContext<RoleUsuario>();
    return perfil === 'USER' ? <PainelColaborador /> : <Navigate to="/app/geral" replace />;
}

function PainelColaborador() {
    const [primeiroNome, setPrimeiroNome] = useState('');
    const [pedidos, setPedidos] = useState<Orcamento[] | null>(null);
    const [erro, setErro] = useState('');
    const [tentativa, setTentativa] = useState(0);

    useEffect(() => {
        let ativo = true;
        void orcamentoService.listarMinhas()
            .then((lista) => { if (ativo) setPedidos(lista); })
            .catch((error: unknown) => {
                if (ativo) setErro(getApiError(error, 'Não foi possível carregar suas solicitações.'));
            });
        return () => { ativo = false; };
    }, [tentativa]);

    useEffect(() => {
        let ativo = true;
        void usuarioService.consultarMeuPerfil()
            .then(({ nome }) => {
                if (ativo) setPrimeiroNome(nome.trim().split(/\s+/)[0]);
            })
            .catch(() => {
                // A saudação genérica já está visível se a consulta falhar.
            });
        return () => { ativo = false; };
    }, []);

    const pendentes = pedidos?.filter(({ status }) => status === 'PENDENTE').length ?? 0;
    const emAnalise = pedidos?.filter(({ status }) => status === 'EM_ANALISE').length ?? 0;
    const aprovados = pedidos?.filter(({ status }) => status === 'APROVADO').length ?? 0;
    const ultimaAtualizacao = pedidos?.reduce((ultima, pedido) => {
        const atualizacao = Date.parse(pedido.dataDecisao ?? pedido.criadoEm);
        return Number.isFinite(atualizacao) ? Math.max(ultima, atualizacao) : ultima;
    }, -Infinity);

    return (
        <>
            <header className="app-page-header">
                <div>
                    <h1>Meu painel</h1>
                    <p className="page-header-breadcrumb">Hut8 / Colaborador / Meu painel</p>
                </div>
            </header>

            <div className="meu-painel-conteudo">
                <section className="meu-painel-cartao meu-painel-boas-vindas">
                    <h2>{primeiroNome ? `Olá, ${primeiroNome}!` : 'Olá!'}</h2>
                    <p>Acompanhe suas solicitações de orçamento e o andamento dos seus pedidos.</p>
                </section>

                {erro ? (
                    <div className="meu-painel-cartao meu-painel-erro">
                        <p role="alert">{erro}</p>
                        <button className="meu-painel-acao" type="button" onClick={() => {
                            setErro('');
                            setTentativa((atual) => atual + 1);
                        }}>Tentar novamente</button>
                    </div>
                ) : pedidos === null ? (
                    <p className="meu-painel-cartao" role="status">Carregando solicitações…</p>
                ) : (
                    <div className="meu-painel-indicadores">
                        <section className="meu-painel-cartao meu-painel-indicador">
                            <h2>Minhas solicitações</h2>
                            <p className="meu-painel-numero">{numeroPedidos.format(pedidos.length)}</p>
                            <p>{emAnalise} em análise · {aprovados} {aprovados === 1 ? 'aprovada' : 'aprovadas'}</p>
                        </section>
                        <section className="meu-painel-cartao meu-painel-indicador">
                            <h2>Pedidos aguardando análise</h2>
                            <p className="meu-painel-numero">{numeroPedidos.format(pendentes)}</p>
                            {ultimaAtualizacao !== undefined && Number.isFinite(ultimaAtualizacao) && (
                                <p>Última atualização em {data.format(ultimaAtualizacao)}</p>
                            )}
                        </section>
                    </div>
                )}

                <section className="meu-painel-cartao meu-painel-atalhos">
                    <h2>O que você deseja fazer?</h2>
                    <div className="meu-painel-acoes">
                        <Link className="meu-painel-acao meu-painel-acao-principal" to="/app/orcamentos/solicitar">Nova solicitação</Link>
                        <Link className="meu-painel-acao" to="/app/orcamentos">Ver minhas solicitações</Link>
                    </div>
                </section>
            </div>
        </>
    );
}
