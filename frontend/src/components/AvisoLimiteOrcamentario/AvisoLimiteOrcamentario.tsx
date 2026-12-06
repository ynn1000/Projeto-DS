import { useEffect, useState } from 'react';
import api from '../../services/api';

interface Limite {
    tipo: string;
    nome: string;
    periodo: string;
    restante: number;
}

interface Props {
    categoriaId: string;
    subverbaId: string;
    data: string;
    valorCentavos: number;
}

const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

export function AvisoLimiteOrcamentario({ categoriaId, subverbaId, data, valorCentavos }: Props) {
    const chave = `${categoriaId}/${subverbaId}/${data}`;
    const [resultado, setResultado] = useState<{ chave: string; limites?: Limite[] }>();

    useEffect(() => {
        if (!categoriaId || !data) return;
        const controller = new AbortController();
        void api.get<Limite[]>('/transacoes/limites-orcamentarios', {
            params: { categoriaId, subverbaId: subverbaId || undefined, data },
            signal: controller.signal,
        }).then(
            ({ data: limites }) => {
                if (!controller.signal.aborted) setResultado({ chave, limites });
            },
            () => {
                if (!controller.signal.aborted) setResultado({ chave });
            },
        );
        return () => controller.abort();
    }, [categoriaId, subverbaId, data, chave]);

    if (!categoriaId || !data || valorCentavos <= 0 || resultado?.chave !== chave) return null;
    if (!resultado.limites) {
        return <p className="aviso-limite-orcamentario" role="status">Não foi possível consultar os limites do orçamento.</p>;
    }

    const excedidos = resultado.limites.flatMap((limite) => {
        const excesso = valorCentavos - Math.round(limite.restante * 100);
        return excesso > 0 ? [{ ...limite, excesso }] : [];
    });
    if (!excedidos.length) return null;

    return (
        <div className="aviso-limite-orcamentario" role="status">
            <strong>Esta despesa ultrapassa o orçamento.</strong>
            <ul>
                {excedidos.map(({ tipo, nome, periodo, excesso }, indice) => (
                    <li key={indice}>{tipo} {nome} · {periodo}: {moeda.format(excesso / 100)} acima do teto após este lançamento.</li>
                ))}
            </ul>
        </div>
    );
}
