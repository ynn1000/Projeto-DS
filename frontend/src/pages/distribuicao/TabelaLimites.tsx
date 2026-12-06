import type { ReactNode } from 'react';

const formatarPercentual = new Intl.NumberFormat('pt-BR', { style: 'percent', maximumFractionDigits: 2 });

export function TabelaLimites({ nome, children }: { nome: string; children: ReactNode }) {
    return (
        <div className="distribuicao-tabela" role="region" aria-label={nome} tabIndex={0}>
            <table>
                <thead><tr>
                    <th scope="col">Categoria</th><th scope="col">Limite</th>
                    <th scope="col">Teto (R$)</th><th scope="col">Utilizado</th>
                    <th scope="col">Restante</th><th scope="col">Consumo</th>
                </tr></thead>
                <tbody>{children}</tbody>
            </table>
        </div>
    );
}

export function Consumo({ nome, teto, utilizado }: { nome: string; teto: number; utilizado: number }) {
    const taxa = teto > 0 ? utilizado / teto : 0;
    const semLimite = teto <= 0 && utilizado > 0;

    return (
        <td className={`distribuicao-consumo${utilizado > teto ? ' distribuicao-consumo-excedido' : ''}`}>
            <progress aria-label={`Consumo de ${nome}`} max={1}
                value={semLimite ? 1 : Math.min(Math.max(taxa, 0), 1)} />
            <small>{semLimite ? 'Sem limite definido' : `${formatarPercentual.format(taxa)} usado`}</small>
        </td>
    );
}
