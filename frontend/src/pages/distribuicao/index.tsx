import { useEffect, useState, type FormEvent } from 'react';
import api, { getApiError } from '../../services/api';
import { aplicarMascaraMoeda, converterMoeda } from '../../utils/valorMonetario';
import { Subverbas } from './Subverbas';
import { Consumo, TabelaLimites } from './TabelaLimites';
import './distribuicao.css';

interface Periodo {
    id: number;
    nome: string;
    dataInicio: string;
    dataFim: string;
    valorTotal: number;
    utilizado: number;
}

interface Categoria {
    id: number;
    nome: string;
    descricao: string | null;
    percentual: number;
    utilizado: number;
}

interface Painel {
    periodo: Periodo | null;
    categorias: Categoria[];
}

const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const numero = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 2 });
const data = new Intl.DateTimeFormat('pt-BR', { timeZone: 'UTC' });
const percentual = (valor: number) => numero.format(valor) + '%';
const centesimos = (valor: string) => Math.round((Number(valor.replace(',', '.')) || 0) * 100);
const calcularTeto = (base: number, limite: number) =>
    Math.round(Math.round(base * 100) * Math.round(limite * 100) / 10000) / 100;

export function Distribuicao() {
    const [painel, setPainel] = useState<Painel>();
    const [limites, setLimites] = useState<Record<number, string>>({});
    const [valorBase, setValorBase] = useState('');
    const [editandoBase, setEditandoBase] = useState(false);
    const [categoriaAberta, setCategoriaAberta] = useState<number>();
    const [novaCategoria, setNovaCategoria] = useState(false);
    const [ocupado, setOcupado] = useState(false);
    const [erro, setErro] = useState('');
    const [aviso, setAviso] = useState('');
    const [revisao, setRevisao] = useState(0);

    function carregar(dados: Painel) {
        setPainel(dados);
        setLimites(Object.fromEntries(dados.categorias.map((categoria) => [
            categoria.id, numero.format(categoria.percentual),
        ])));
    }

    useEffect(() => {
        const controller = new AbortController();
        void api.get<Painel>('/distribuicao', { signal: controller.signal })
            .then(({ data }) => carregar(data))
            .catch((falha: unknown) => {
                if (!controller.signal.aborted) {
                    setErro(getApiError(falha, 'Não foi possível carregar a distribuição.'));
                }
            });
        return () => controller.abort();
    }, [revisao]);

    const periodo = painel?.periodo;
    const categorias = painel?.categorias ?? [];
    const categoriaSelecionada = categorias.find((categoria) => categoria.id === categoriaAberta);
    const soma = categorias.reduce((total, categoria) => total + centesimos(limites[categoria.id] ?? ''), 0);
    const completo = soma === 10000;
    const alterado = categorias.some((categoria) =>
        centesimos(limites[categoria.id] ?? '') !== Math.round(categoria.percentual * 100));

    async function executar(acao: () => Promise<void>, fallback: string) {
        setOcupado(true);
        setErro('');
        setAviso('');
        try {
            await acao();
        } catch (falha) {
            setErro(getApiError(falha, fallback));
        } finally {
            setOcupado(false);
        }
    }

    function criarPeriodo(evento: FormEvent<HTMLFormElement>) {
        evento.preventDefault();
        const campos = new FormData(evento.currentTarget);
        void executar(async () => {
            const { data } = await api.post<Painel>('/distribuicao/periodos', {
                nome: campos.get('nome'),
                dataInicio: campos.get('dataInicio'),
                dataFim: campos.get('dataFim'),
                valorTotal: converterMoeda(valorBase),
            });
            carregar(data);
            setAviso('Orçamento base definido. Agora distribua os limites por categoria.');
        }, 'Não foi possível definir o orçamento base.');
    }

    function criarCategoria(evento: FormEvent<HTMLFormElement>) {
        evento.preventDefault();
        const campos = new FormData(evento.currentTarget);
        void executar(async () => {
            const { data: categoria } = await api.post<Categoria>('/distribuicao/categorias', {
                nome: campos.get('nome'),
                descricao: campos.get('descricao'),
            });
            setPainel((atual) => atual && {
                ...atual,
                categorias: [...atual.categorias, categoria].sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR')),
            });
            setLimites((atuais) => ({ ...atuais, [categoria.id]: '0' }));
            setCategoriaAberta(categoria.id);
            setNovaCategoria(false);
            setAviso('Categoria criada. Defina seu limite na tabela.');
        }, 'Não foi possível criar a categoria.');
    }

    function excluirCategoria(categoria: Categoria) {
        if (!window.confirm(`Excluir a categoria ${categoria.nome} das opções de distribuição?`)) return;
        void executar(async () => {
            await api.delete(`/distribuicao/categorias/${categoria.id}`);
            setPainel((atual) => atual && {
                ...atual, categorias: atual.categorias.filter((item) => item.id !== categoria.id),
            });
            setCategoriaAberta(undefined);
            setAviso('Categoria excluída da distribuição.');
        }, 'Não foi possível excluir a categoria.');
    }

    function alterarValorBase(evento: FormEvent<HTMLFormElement>) {
        evento.preventDefault();
        if (!periodo) return;
        const campos = new FormData(evento.currentTarget);
        void executar(async () => {
            const { data } = await api.patch<Painel>(`/distribuicao/periodos/${periodo.id}/valor-base`, {
                nome: campos.get('nome'),
                valorTotal: converterMoeda(valorBase),
            });
            setPainel(data);
            setEditandoBase(false);
            setAviso('Orçamento base atualizado.');
        }, 'Não foi possível alterar o orçamento base.');
    }

    function salvar() {
        if (!periodo || !completo || ocupado) return;
        void executar(async () => {
            const { data } = await api.put<Painel>(`/distribuicao/periodos/${periodo.id}`,
                categorias.map((categoria) => ({
                    categoriaId: categoria.id,
                    percentual: centesimos(limites[categoria.id] ?? '') / 100,
                })),
            );
            carregar(data);
            setAviso('Distribuição salva.');
        }, 'Não foi possível salvar a distribuição.');
    }

    return (
        <section className="distribuicao">
            <header className="app-page-header distribuicao-header">
                <div>
                    <h1>Distribuição do orçamento</h1>
                    <p className="page-header-breadcrumb">Defina limites por categoria e acompanhe a utilização do valor reservado.</p>
                </div>
                {periodo && <button className="page-header-action" type="button"
                    disabled={ocupado || !completo || !alterado} onClick={salvar}>
                    {ocupado ? 'Aguarde…' : 'Salvar distribuição'}
                </button>}
            </header>

            <div className="distribuicao-body">
                {erro && <div className="distribuicao-card distribuicao-feedback" role="alert">
                    <p>{erro}</p>
                    {!painel && <button type="button" onClick={() => {
                        setErro('');
                        setRevisao((atual) => atual + 1);
                    }}>Tentar novamente</button>}
                </div>}
                {aviso && <p className="distribuicao-card distribuicao-feedback" role="status">{aviso}</p>}
                {!painel && !erro && <p role="status">Carregando distribuição…</p>}

                {painel && !periodo && (
                    <form className="distribuicao-card distribuicao-form" onSubmit={criarPeriodo}>
                        <h2>Definir orçamento base</h2>
                        <p>Cadastre o período e o valor que será dividido entre as categorias.</p>
                        <fieldset disabled={ocupado}>
                            <label>Nome do período<input name="nome" maxLength={25} required /></label>
                            <label>Valor total (R$)<input inputMode="numeric" required value={valorBase}
                                onChange={(evento) => setValorBase(aplicarMascaraMoeda(evento.target.value, 9))} /></label>
                            <label>Data inicial<input name="dataInicio" type="date" required /></label>
                            <label>Data final<input name="dataFim" type="date" required /></label>
                        </fieldset>
                        <button className="distribuicao-primary" type="submit" disabled={ocupado}>Definir orçamento</button>
                    </form>
                )}

                {periodo && <>
                    <div className="distribuicao-indicadores">
                        <article className="distribuicao-card">
                            <h2>Orçamento base</h2>
                            <strong>{moeda.format(periodo.valorTotal)}</strong>
                            <p>{periodo.nome} · {data.format(new Date(periodo.dataInicio))} a {data.format(new Date(periodo.dataFim))}</p>
                            <button className="distribuicao-editar-base" type="button" aria-expanded={editandoBase}
                                disabled={ocupado} onClick={() => {
                                    setValorBase(aplicarMascaraMoeda(periodo.valorTotal.toFixed(2), 9));
                                    setEditandoBase((aberto) => !aberto);
                                }}>Alterar orçamento base</button>
                        </article>
                        <article className="distribuicao-card">
                            <h2>Percentual distribuído</h2>
                            <strong>{percentual(soma / 100)}</strong>
                            <p>{completo ? 'Alocação completa' : soma > 10000 ? 'Acima de 100%' : 'Alocação incompleta'}</p>
                        </article>
                        <article className="distribuicao-card">
                            <h2>Saldo ainda disponível</h2>
                            <strong>{moeda.format(periodo.valorTotal - periodo.utilizado)}</strong>
                            <p>{moeda.format(periodo.utilizado)} já utilizados</p>
                        </article>
                    </div>

                    {editandoBase && <form className="distribuicao-card distribuicao-form" onSubmit={alterarValorBase}>
                        <h2>Alterar orçamento base</h2>
                        <p>Os tetos por categoria serão recalculados e as reservas existentes manterão seu valor em reais.</p>
                        <fieldset disabled={ocupado}>
                            <label>Nome do orçamento<input name="nome" defaultValue={periodo.nome} maxLength={25} required /></label>
                            <label>Novo valor total (R$)<input inputMode="numeric" required value={valorBase}
                                onChange={(evento) => setValorBase(aplicarMascaraMoeda(evento.target.value, 9))} /></label>
                        </fieldset>
                        <div className="distribuicao-form-acoes">
                            <button type="button" disabled={ocupado} onClick={() => setEditandoBase(false)}>Cancelar</button>
                            <button className="distribuicao-primary" type="submit" disabled={ocupado}>Salvar orçamento base</button>
                        </div>
                    </form>}

                    <section className="distribuicao-card">
                        <div className="distribuicao-cabecalho">
                            <div><h2>Limites por categoria</h2><p>Edite o percentual de cada item.</p></div>
                            <button type="button" aria-expanded={novaCategoria} disabled={ocupado}
                                onClick={() => setNovaCategoria((aberta) => !aberta)}>+ Nova categoria</button>
                        </div>
                        {novaCategoria && <form className="distribuicao-form distribuicao-nova-categoria" onSubmit={criarCategoria}>
                            <fieldset disabled={ocupado}>
                                <label>Nome<input name="nome" maxLength={15} required /></label>
                                <label>Descrição<input name="descricao" /></label>
                            </fieldset>
                            <button className="distribuicao-primary" type="submit" disabled={ocupado}>Criar categoria</button>
                        </form>}
                        {categorias.length === 0 ? <p>Cadastre uma categoria para começar.</p> :
                            <TabelaLimites nome="Limites por categoria">
                                {categorias.map((categoria) => {
                                    const limite = limites[categoria.id] ?? '';
                                    const teto = calcularTeto(periodo.valorTotal, centesimos(limite) / 100);
                                    return <tr key={categoria.id}>
                                        <th scope="row"><strong>{categoria.nome}</strong>
                                            {categoria.descricao && <small>{categoria.descricao}</small>}
                                        </th>
                                        <td><label className="distribuicao-limite">
                                            <input aria-label={`Limite de ${categoria.nome} em percentual`}
                                                inputMode="decimal" value={limite} disabled={ocupado}
                                                onChange={(evento) => {
                                                    const valor = evento.target.value;
                                                    if (/^\d{0,3}([,.]\d{0,2})?$/.test(valor)
                                                        && centesimos(valor) <= 10000) {
                                                        setLimites((atuais) => ({ ...atuais, [categoria.id]: valor }));
                                                    }
                                                }} /><span aria-hidden="true">%</span>
                                        </label></td>
                                        <td>{moeda.format(teto)}</td>
                                        <td>{moeda.format(categoria.utilizado)}</td>
                                        <td><strong>{moeda.format(teto - categoria.utilizado)}</strong></td>
                                        <Consumo nome={categoria.nome} teto={teto} utilizado={categoria.utilizado} />
                                    </tr>;
                                })}
                            </TabelaLimites>}
                    </section>

                    {categorias.length > 0 && <section className="distribuicao-card distribuicao-gerenciar">
                        <h2>Gerenciar categorias</h2>
                        <label>
                            Categoria
                            <select value={categoriaAberta ?? ''} disabled={ocupado} onChange={(evento) =>
                                setCategoriaAberta(Number(evento.currentTarget.value) || undefined)}>
                                <option value="">Selecione uma categoria</option>
                                {categorias.map((categoria) => <option key={categoria.id} value={categoria.id}>{categoria.nome}</option>)}
                            </select>
                        </label>
                        {categoriaSelecionada && <div className="distribuicao-gerenciar-acoes">
                            {categoriaSelecionada.percentual > 0 && <p>Para excluir, zere o limite e salve a redistribuição.</p>}
                            {categoriaSelecionada.percentual === 0 && <p>Defina e salve um limite para criar subcategorias.</p>}
                            <button type="button" disabled={ocupado || categoriaSelecionada.percentual > 0}
                                onClick={() => excluirCategoria(categoriaSelecionada)}>Excluir categoria</button>
                        </div>}
                    </section>}

                    {categoriaSelecionada && categoriaSelecionada.percentual > 0 && (
                        <Subverbas key={`${periodo.id}-${categoriaSelecionada.id}`}
                            periodoId={periodo.id} categoriaId={categoriaSelecionada.id}
                            categoriaNome={categoriaSelecionada.nome}
                            teto={calcularTeto(periodo.valorTotal, categoriaSelecionada.percentual)}
                            distribuicaoAlterada={alterado || ocupado} />
                    )}

                    <aside className={`distribuicao-card distribuicao-total${completo ? ' distribuicao-completo' : ''}`} aria-live="polite">
                        <strong>{percentual(soma / 100)} distribuído</strong>
                        <p>A soma dos limites deve ser de 100%. Cada teto é calculado a partir do orçamento base.</p>
                    </aside>
                </>}
            </div>
        </section>
    );
}
