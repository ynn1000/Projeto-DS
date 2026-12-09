import type { ComprovanteTipo } from './transacao';

export type DocumentoTipo = ComprovanteTipo | 'CONTRATO';

export interface Documento {
    tipo: DocumentoTipo;
    origemId: number;
    arquivoRef: string;
    contratoId: number | null;
    projetoNome: string | null;
    clienteNome: string | null;
    transacaoId: number | null;
    transacaoDescricao: string | null;
    prestacaoId: number | null;
    numeroPrestacao: number | null;
    numeroNotaFiscal: string | null;
    data: string | null;
    valor: number;
    valorDaParcela: boolean;
}
