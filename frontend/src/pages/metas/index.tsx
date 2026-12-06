import { useEffect, useState, type FormEvent } from 'react';
import api, { getApiError } from '../../services/api';
import { aplicarMascaraMoeda, converterMoeda } from '../../utils/valorMonetario';
import './metas.css';

interface Meta {
    id: number;
    nome: string;
    dataInicio: string;
    dataFim: string;
    valorMeta: number;
    valorRealizado: number;
}

interface PainelMetas {
    metas: Meta[];
    podeCriar: boolean;
}

const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const data = new Intl.DateTimeFormat('pt-BR', { timeZone: 'UTC' });
const porcentagem = new Intl.NumberFormat('pt-BR', { style: 'percent', maximumFractionDigits: 1 });

export function Metas() {
    const [painel, setPainel] = useState<PainelMetas>();
    const [revisao, setRevisao] = useState(0);
    const [erroLista, setErroLista] = useState('');
    const [formularioAberto, setFormularioAberto] = useState(false);
    const [valorDigitado, setValorDigitado] = useState('');
    const [salvando, setSalvando] = useState(false);
    const [erroCadastro, setErroCadastro] = useState('');
    const [mensagem, setMensagem] = useState('');
    const [metaEmEdicao, setMetaEmEdicao] = useState<Meta>();
    const [historicoAberto, setHistoricoAberto] = useState(false);
    const [metaSelecionada, setMetaSelecionada] = useState<number>();

    const metas = painel?.metas ?? [];
    const hoje = new Date();
    const dia = [hoje.getFullYear(), hoje.getMonth() + 1, hoje.getDate()]
        .map((parte) => String(parte).padStart(2, '0')).join('-');
    const destaque = metas.find((meta) => meta.id === metaSelecionada)
        ?? metas.find((meta) => meta.dataInicio <= dia && dia <= meta.dataFim)
        ?? metas.at(-1);
    const progresso = destaque ? destaque.valorRealizado / destaque.valorMeta : 0;

    function abrirFormulario(meta?: Meta) {
        setMensagem('');
        setErroCadastro('');
        setMetaEmEdicao(meta);
        setValorDigitado(meta ? moeda.format(meta.valorMeta).replace(/^R\$\s*/, '') : '');
        setFormularioAberto(true);
    }

    useEffect(() => {
        const controller = new AbortController();
        api.get<PainelMetas>('/metas', { signal: controller.signal })
            .then(({ data }) => setPainel(data))
            .catch((error: unknown) => {
                if (!controller.signal.aborted) {
                    setErroLista(getApiError(error, 'Não foi possível carregar as metas.'));
                }
            });
        return () => controller.abort();
    }, [revisao]);

    function atualizar() {
        setErroLista('');
        setRevisao((atual) => atual + 1);
    }

    async function salvarMeta(event: FormEvent<HTMLFormElement>) {
        event.preventDefault();
        const campos = new FormData(event.currentTarget);
        const nome = String(campos.get('nome')).trim();
        const dataInicio = String(campos.get('dataInicio'));
        const dataFim = String(campos.get('dataFim'));

        if (!nome || dataFim < dataInicio) {
            setErroCadastro(!nome ? 'Informe o nome da meta.' : 'A data final deve ser igual ou posterior à inicial.');
            return;
        }

        const valorMeta = converterMoeda(valorDigitado);
        if (valorMeta <= 0) {
            setErroCadastro('Informe um valor maior que zero.');
            return;
        }

        setErroCadastro('');
        setSalvando(true);
        try {
            const dados = { nome, dataInicio, dataFim, valorMeta };
            if (metaEmEdicao) {
                await api.put(`/metas/${metaEmEdicao.id}`, dados);
            } else {
                await api.post('/metas', dados);
                setMetaSelecionada(undefined);
            }
            setFormularioAberto(false);
            setMensagem(metaEmEdicao ? 'Meta atualizada com sucesso.' : 'Meta cadastrada com sucesso.');
            atualizar();
        } catch (error) {
            setErroCadastro(getApiError(error, 'Não foi possível salvar a meta.'));
        } finally {
            setSalvando(false);
        }
    }

    return (
        <section className="metas-page">
            <header className="app-page-header metas-header">
                <div>
                    <h1>Metas financeiras</h1>
                    <p className="page-header-breadcrumb">
                        Hut8 / {painel?.podeCriar ? 'Diretor / ' : ''}Acompanhamento de metas
                    </p>
                </div>
                {painel?.podeCriar && !formularioAberto && (
                    <button className="page-header-action metas-primary" type="button"
                        onClick={() => abrirFormulario()}>+ Definir meta</button>
                )}
            </header>

            <div className="metas-body">
                {formularioAberto && (
                    <form className="metas-form" onSubmit={salvarMeta} aria-labelledby="nova-meta">
                        <h2 id="nova-meta">{metaEmEdicao ? 'Alterar meta financeira' : 'Definir meta'}</h2>
                        <fieldset disabled={salvando}>
                            <label>Nome<input name="nome" defaultValue={metaEmEdicao?.nome} maxLength={120} required /></label>
                            <label>Valor da meta (R$)
                                <input name="valorMeta" type="text" inputMode="numeric" placeholder="0,00" required
                                    value={valorDigitado}
                                    onChange={(event) => setValorDigitado(aplicarMascaraMoeda(event.currentTarget.value, 9))}
                                />
                            </label>
                            <label>Data inicial<input name="dataInicio" defaultValue={metaEmEdicao?.dataInicio} type="date" required /></label>
                            <label>Data final<input name="dataFim" defaultValue={metaEmEdicao?.dataFim} type="date" required /></label>
                        </fieldset>
                        {erroCadastro && <p className="metas-error" role="alert">{erroCadastro}</p>}
                        <div className="metas-actions">
                            <button type="button" disabled={salvando} onClick={() => setFormularioAberto(false)}>Cancelar</button>
                            <button className="metas-primary" type="submit" disabled={salvando}>{salvando ? 'Salvando…' : 'Salvar meta'}</button>
                        </div>
                    </form>
                )}

                {mensagem && <p className="metas-feedback" role="status">{mensagem}</p>}
                {erroLista && (
                    <div className="metas-feedback">
                        <p className="metas-error" role="alert">{erroLista}</p>
                        <button type="button" onClick={atualizar}>Tentar novamente</button>
                    </div>
                )}
                {!painel && !erroLista && <p role="status">Carregando metas…</p>}
                {painel?.metas.length === 0 && <p className="metas-feedback">Nenhuma meta cadastrada.</p>}
                {destaque && (
                    <>
                        <article className="metas-card metas-destaque">
                            <h2>{destaque.nome}</h2>
                            <strong className="metas-valor">{moeda.format(destaque.valorMeta)}</strong>
                            <p>Valor de referência da meta</p>
                            <progress aria-label={`Progresso de ${destaque.nome}`} max={1}
                                value={Math.min(Math.max(progresso, 0), 1)} />
                            <div className="metas-progress">
                                <strong>{porcentagem.format(progresso)} realizado</strong>
                                <span>{moeda.format(destaque.valorRealizado)} arrecadados</span>
                            </div>
                        </article>

                        <div className="metas-grid">
                            <section className="metas-card metas-indicadores">
                                <h2>Indicadores</h2>
                                <dl>
                                    <div><dt>Objetivo</dt><dd>{moeda.format(destaque.valorMeta)}</dd></div>
                                    <div><dt>Arrecadado</dt><dd>{moeda.format(destaque.valorRealizado)}</dd></div>
                                    <div><dt>Falta arrecadar</dt><dd>{moeda.format(Math.max(0, destaque.valorMeta - destaque.valorRealizado))}</dd></div>
                                </dl>
                            </section>
                            <section className="metas-card metas-gerenciar">
                                <h2>{painel?.podeCriar ? 'Gerenciar meta' : 'Acompanhar meta'}</h2>
                                <p>Período de {data.format(new Date(destaque.dataInicio))} a {data.format(new Date(destaque.dataFim))}.</p>
                                <div className="metas-gerenciar-acoes">
                                    {painel?.podeCriar && (
                                        <button className="metas-primary" type="button" disabled={formularioAberto}
                                            onClick={() => abrirFormulario(destaque)}>Alterar meta financeira</button>
                                    )}
                                    <button type="button" aria-expanded={historicoAberto} aria-controls="metas-historico"
                                        onClick={() => setHistoricoAberto((aberto) => !aberto)}>
                                        {historicoAberto ? 'Ocultar histórico' : 'Consultar histórico'}
                                    </button>
                                </div>
                            </section>
                        </div>
                        <section className="metas-card metas-historico" id="metas-historico" hidden={!historicoAberto}>
                            <h2>Histórico de metas</h2>
                            <ul>
                                {[...metas].reverse().map((meta) => (
                                    <li key={meta.id}>
                                            <button type="button" aria-pressed={meta.id === destaque.id}
                                                disabled={formularioAberto}
                                                onClick={() => setMetaSelecionada(meta.id)}>
                                            <strong>{meta.nome}</strong>
                                            <span>{data.format(new Date(meta.dataInicio))} a {data.format(new Date(meta.dataFim))}</span>
                                            <span>{moeda.format(meta.valorMeta)}</span>
                                        </button>
                                    </li>
                                ))}
                            </ul>
                        </section>
                    </>
                )}
            </div>
        </section>
    );
}
