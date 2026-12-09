import type { Documento } from '../../types/documento';

export const nomesTipo: Record<Documento['tipo'], string> = {
    CONTRATO: 'Contrato',
    NOTA_FISCAL: 'Nota fiscal',
    RECIBO: 'Recibo',
    COMPROVANTE_PAGAMENTO: 'Comprovante de pagamento',
    OUTRO: 'Outro',
};

type Referencia = Pick<Documento, 'tipo' | 'origemId' | 'arquivoRef' | 'numeroNotaFiscal'>;

const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

function urlHttp(ref: string): URL | null {
    if (!/^https?:\/\/[^/\\?#\s]/i.test(ref) || /[\\\s]/.test(ref)) return null;
    if (/%(?![0-9a-f]{2})/i.test(ref) || /\p{Cc}/u.test(ref)) return null;
    try {
        const url = new URL(ref);
        if (url.username || url.password) return null;
        return (url.protocol === 'https:' || url.protocol === 'http:') && url.host ? url : null;
    } catch {
        return null;
    }
}

function nomeLocal(ref: string): string {
    const caminhoWindows = /^[a-z]:[\\/]/i.test(ref);
    if (!caminhoWindows && /^[a-z][a-z\d+.-]*:/i.test(ref)) return '';
    return ref.split(/[?#]/, 1)[0].split(/[\\/]/).at(-1) ?? '';
}

function decodificar(nome: string): string {
    try {
        return decodeURIComponent(nome).trim();
    } catch {
        return nome.trim();
    }
}

function nomeAlternativo(doc: Referencia): string {
    if (doc.tipo !== 'NOTA_FISCAL') return `${nomesTipo[doc.tipo]} #${doc.origemId}`;
    const numero = doc.numeroNotaFiscal?.trim();
    return numero ? `Nota fiscal nº ${numero}` : `Nota fiscal #${doc.origemId}`;
}

export function arquivoDocumento(doc: Referencia): { nome: string; link: string | null } {
    const ref = doc.arquivoRef.trim();
    const url = urlHttp(ref);
    const segmento = url ? url.pathname.split('/').at(-1) ?? '' : nomeLocal(ref);
    const nome = decodificar(segmento);
    return {
        nome: nome && nome !== '.' && nome !== '..' ? nome : nomeAlternativo(doc),
        link: url ? ref : null,
    };
}

export function formatarData(data: string | null): string {
    if (!data) return '—';
    const [ano, mes, dia] = data.split('-');
    return `${dia}/${mes}/${ano.slice(-2)}`;
}

export function formatarValor(valor: number): string {
    return moeda.format(valor);
}
