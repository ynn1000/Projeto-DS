import { useEffect, useState, type FormEvent } from 'react';
import api, { getApiError } from '../../services/api';
import { Consumo, TabelaLimites } from './TabelaLimites';

interface Subverba {
    id: number;
    nome: string;
    valorReservado: number;
    valorUtilizado: number;
    saldoSubverba: number;
}

interface Props {
    periodoId: number;
    categoriaId: number;
    categoriaNome: string;
    teto: number;
    distribuicaoAlterada: boolean;
}

const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const formatarPercentual = new Intl.NumberFormat('pt-BR', { style: 'percent', maximumFractionDigits: 2 });

export function Subverbas({ periodoId, categoriaId, categoriaNome, teto, distribuicaoAlterada }: Props) {
    const [subverbas, setSubverbas] = useState<Subverba[]>();
    const [percentual, setPercentual] = useState('');
    const [erro, setErro] = useState('');
    const [aviso, setAviso] = useState('');
    const [salvando, setSalvando] = useState(false);
    const [revisao, setRevisao] = useState(0);
    const rota = `/orcamentos/${periodoId}/verbas/${categoriaId}/subverbas`;

    useEffect(() => {
        const controller = new AbortController();
        void api.get<Subverba[]>(rota, { signal: controller.signal })
            .then(({ data }) => setSubverbas(data))
            .catch((falha: unknown) => {
                if (!controller.signal.aborted) setErro(getApiError(falha, 'Não foi possível carregar as subcategorias.'));
            });
        return () => controller.abort();
    }, [rota, revisao]);

    const taxa = Number(percentual.replace(',', '.'));
    const reserva = Math.round(Math.round(teto * 100) * Math.round(taxa * 100) / 10000);
    const reservado = subverbas?.reduce((total, item) => total + Math.round(item.valorReservado * 100), 0) ?? 0;
    const livre = Math.max(0, Math.round(teto * 100) - reservado);
    const podeReservar = taxa > 0 && taxa <= 100 && reserva > 0 && reserva <= livre;

    async function criar(evento: FormEvent<HTMLFormElement>) {
        evento.preventDefault();
        if (!podeReservar || distribuicaoAlterada || salvando) return;

        const formulario = evento.currentTarget;
        const campos = new FormData(formulario);
        setErro('');
        setAviso('');
        setSalvando(true);
        try {
            const { data } = await api.post<Subverba>(rota, {
                nome: campos.get('nome'),
                percentual: taxa,
                valorReservado: reserva / 100,
            });
            setSubverbas((lista) => [...(lista ?? []), data].sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR')));
            formulario.reset();
            setPercentual('');
            setAviso('Subcategoria criada.');
        } catch (falha) {
            setErro(getApiError(falha, 'Não foi possível criar a subcategoria.'));
        } finally {
            setSalvando(false);
        }
    }

    return (
        <section className="distribuicao-card distribuicao-subverbas" aria-labelledby="subverbas-titulo">
            <div className="distribuicao-cabecalho">
                <div>
                    <h2 id="subverbas-titulo">Subcategorias de {categoriaNome}</h2>
                    <p>Teto da categoria: {moeda.format(teto)}.</p>
                    {subverbas && <p>Valor disponível para reservar: {moeda.format(livre / 100)}.</p>}
                </div>
            </div>

            {erro && <p className="distribuicao-erro" role="alert">{erro}</p>}
            {aviso && <p role="status">{aviso}</p>}
            {!subverbas && !erro && <p role="status">Carregando subcategorias…</p>}
            {!subverbas && erro && <button type="button" onClick={() => {
                setErro('');
                setRevisao((atual) => atual + 1);
            }}>Tentar novamente</button>}
            {subverbas?.length === 0 && <p>Nenhuma subcategoria cadastrada.</p>}
            {subverbas && subverbas.length > 0 && (
                <TabelaLimites nome={`Limites das subcategorias de ${categoriaNome}`}>
                    {subverbas.map((item) => (
                        <tr key={item.id}>
                            <th scope="row"><strong>{item.nome}</strong></th>
                            <td>{formatarPercentual.format(teto > 0 ? item.valorReservado / teto : 0)}</td>
                            <td>{moeda.format(item.valorReservado)}</td>
                            <td>{moeda.format(item.valorUtilizado)}</td>
                            <td><strong>{moeda.format(item.saldoSubverba)}</strong></td>
                            <Consumo nome={item.nome} teto={item.valorReservado} utilizado={item.valorUtilizado} />
                        </tr>
                    ))}
                </TabelaLimites>
            )}

            {subverbas && (
                <form className="distribuicao-form" onSubmit={criar}>
                    <h3>Nova subcategoria</h3>
                    {distribuicaoAlterada && <p>Salve os limites da distribuição antes de reservar uma subverba.</p>}
                    <fieldset disabled={salvando || distribuicaoAlterada}>
                        <label>Nome<input name="nome" maxLength={80} required /></label>
                        <label>Percentual do teto da categoria
                            <input inputMode="decimal" value={percentual} required
                                onChange={(evento) => {
                                    const valor = evento.currentTarget.value;
                                    if (/^\d{0,3}([,.]\d{0,2})?$/.test(valor)) setPercentual(valor);
                                }} />
                        </label>
                    </fieldset>
                    {Number.isFinite(reserva) && reserva > 0 && <p>Valor a reservar: {moeda.format(reserva / 100)}.</p>}
                    {reserva > livre && <p className="distribuicao-erro">O valor excede o disponível nesta categoria.</p>}
                    <button className="distribuicao-primary" type="submit"
                        disabled={salvando || distribuicaoAlterada || !podeReservar}>
                        {salvando ? 'Salvando…' : 'Criar subcategoria'}
                    </button>
                </form>
            )}
        </section>
    );
}
