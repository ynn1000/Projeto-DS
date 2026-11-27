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
    const [metaCriada, setMetaCriada] = useState(false);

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

    async function criarMeta(event: FormEvent<HTMLFormElement>) {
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
            await api.post('/metas', { nome, dataInicio, dataFim, valorMeta });
            setFormularioAberto(false);
            setMetaCriada(true);
            atualizar();
        } catch (error) {
            setErroCadastro(getApiError(error, 'Não foi possível cadastrar a meta.'));
        } finally {
            setSalvando(false);
        }
    }

    return (
        <section className="metas-page">
            <header className="metas-header">
                <div>
                    <h1>Metas financeiras</h1>
                    <p>Acompanhe as receitas registradas no período de cada meta.</p>
                </div>
                {painel?.podeCriar && !formularioAberto && (
                    <button className="metas-primary" type="button" onClick={() => {
                        setMetaCriada(false);
                        setValorDigitado('');
                        setErroCadastro('');
                        setFormularioAberto(true);
                    }}>+ Nova meta</button>
                )}
            </header>

            {formularioAberto && (
                <form className="metas-form" onSubmit={criarMeta} aria-labelledby="nova-meta">
                    <h2 id="nova-meta">Nova meta</h2>
                    <fieldset disabled={salvando}>
                        <label>Nome<input name="nome" maxLength={120} required /></label>
                        <label>Valor da meta (R$)
                            <input name="valorMeta" type="text" inputMode="numeric" placeholder="0,00" required
                                value={valorDigitado}
                                onChange={(event) => setValorDigitado(aplicarMascaraMoeda(event.currentTarget.value, 9))}
                            />
                        </label>
                        <label>Data inicial<input name="dataInicio" type="date" required /></label>
                        <label>Data final<input name="dataFim" type="date" required /></label>
                    </fieldset>
                    {erroCadastro && <p className="metas-error" role="alert">{erroCadastro}</p>}
                    <div className="metas-actions">
                        <button type="button" disabled={salvando} onClick={() => setFormularioAberto(false)}>Cancelar</button>
                        <button className="metas-primary" type="submit" disabled={salvando}>{salvando ? 'Salvando…' : 'Salvar meta'}</button>
                    </div>
                </form>
            )}

            {metaCriada && <p role="status">Meta cadastrada com sucesso.</p>}
            {erroLista && (
                <div className="metas-feedback">
                    <p className="metas-error" role="alert">{erroLista}</p>
                    <button type="button" onClick={atualizar}>Tentar novamente</button>
                </div>
            )}
            {!painel && !erroLista && <p role="status">Carregando metas…</p>}
            {painel?.metas.length === 0 && <p className="metas-feedback">Nenhuma meta cadastrada.</p>}
            <div className="metas-grid">
                {painel?.metas.map((meta) => {
                    const progresso = meta.valorRealizado / meta.valorMeta;
                    return (
                        <article className="metas-card" key={meta.id}>
                            <h2>{meta.nome}</h2>
                            <p>{data.format(new Date(meta.dataInicio))} a {data.format(new Date(meta.dataFim))}</p>
                            <dl>
                                <div><dt>Realizado</dt><dd>{moeda.format(meta.valorRealizado)}</dd></div>
                                <div><dt>Meta</dt><dd>{moeda.format(meta.valorMeta)}</dd></div>
                            </dl>
                            <progress aria-label={`Progresso de ${meta.nome}`} max={1} value={Math.min(progresso, 1)} />
                            <p className="metas-progress">{porcentagem.format(progresso)} da meta</p>
                        </article>
                    );
                })}
            </div>
        </section>
    );
}
