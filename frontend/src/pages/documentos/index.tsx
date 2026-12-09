import { contratoService } from '../../services/contratoService';
import { ArquivoComprovante } from '../../components/Comprovante';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import axios from 'axios';
import { getApiError } from '../../services/api';
import { documentoService } from '../../services/documentoService';
import type { Documento, DocumentoTipo } from '../../types/documento';
import { nomesTipo, arquivoDocumento, formatarData, formatarValor } from './formatos';
import './documentos.css';

type Filtro = DocumentoTipo | 'TODOS';
const filtros: { tipo: Filtro; nome: string }[] = [
    { tipo: 'TODOS', nome: 'Todos' },
    { tipo: 'NOTA_FISCAL', nome: 'Notas fiscais' },
    { tipo: 'CONTRATO', nome: 'Contratos' },
    { tipo: 'RECIBO', nome: 'Recibos' },
    { tipo: 'COMPROVANTE_PAGAMENTO', nome: 'Comprovantes de pagamento' },
];

type Consulta =
    | { estado: 'carregando' }
    | { estado: 'erro'; mensagem: string; acessoNegado: boolean }
    | { estado: 'sucesso'; documentos: Documento[] };

function Arquivo({ doc }: { doc: Documento }) {
    if (doc.arquivoRef.startsWith('upload:')) {
        return <ArquivoComprovante id={doc.origemId} referencia={doc.arquivoRef}
            download={doc.tipo === 'CONTRATO' ? contratoService.baixarArquivo : undefined} />;
    }
    const { nome, link } = arquivoDocumento(doc);
    if (link) {
        return (
            <a className="documentos-nome" href={link} title={nome} target="_blank" rel="noopener noreferrer">
                {nome}
            </a>
        );
    }

    const ref = doc.arquivoRef.trim();
    const local = /^(?:[a-z]:[\\/]|\\\\|\/(?!\/))/i.test(ref)
        || /^[^:/\\?#]+\.[a-z0-9]+$/i.test(ref);
    return (
        <>
            <span className="documentos-nome" title={nome}>{nome}</span>
            {local ? (
                <details className="documentos-secundario">
                    <summary>Referência local</summary>
                    <span className="documentos-caminho">{ref}</span>
                </details>
            ) : <span className="documentos-secundario">Link indisponível</span>}
        </>
    );
}

function LinhaDocumento({ doc }: { doc: Documento }) {
    const contrato = doc.tipo === 'CONTRATO';
    const detalhe = contrato ? doc.clienteNome : `Parcela ${doc.numeroPrestacao ?? '—'}`;
    const avulsa = doc.contratoId == null;
    const destino = avulsa ? '/app/transacoes' : `/app/contratos/${doc.contratoId}`;
    const titulo = avulsa ? doc.transacaoDescricao || 'Transação' : doc.projetoNome || 'Contrato';
    const vinculo = avulsa ? `Transação #${doc.transacaoId}` : `Contrato #${doc.contratoId} · ${detalhe}`;

    return (
        <tr>
            <td>
                <Arquivo doc={doc} />
                <span className="documentos-secundario">{nomesTipo[doc.tipo]}</span>
            </td>
            <td>
                <Link className="documentos-vinculo" to={destino}>
                    <span className="documentos-projeto" title={titulo}>{titulo}</span>
                    <span className="documentos-secundario" title={vinculo}>{vinculo}</span>
                </Link>
            </td>
            <td title={contrato ? 'Data de início do contrato' : 'Data do documento'}>
                {contrato && <span className="documentos-sr">Data de início do contrato </span>}
                {formatarData(doc.data)}
            </td>
            <td title={contrato ? 'Valor total do contrato' : undefined}>
                {contrato && <span className="documentos-sr">Valor total do contrato </span>}
                {formatarValor(doc.valor)}
                {doc.valorDaParcela && <span className="documentos-secundario">Valor da parcela</span>}
            </td>
        </tr>
    );
}

function Lista({ documentos, filtro }: { documentos: Documento[]; filtro: Filtro }) {
    const linhas = filtro === 'TODOS' ? documentos : documentos.filter(doc => doc.tipo === filtro);
    if (!linhas.length) {
        return (
            <p className="documentos-estado" role="status">
                {documentos.length ? 'Nenhum documento para este filtro.' : 'Nenhum documento disponível.'}
            </p>
        );
    }

    return (
        <div className="documentos-rolagem" role="region" aria-label="Documentos" tabIndex={0}>
            <table className="documentos-tabela" aria-label="Documentos">
                <thead>
                    <tr>
                        <th scope="col">Documento</th>
                        <th scope="col">Vinculado a</th>
                        <th scope="col">Data</th>
                        <th scope="col">Valor</th>
                    </tr>
                </thead>
                <tbody>
                    {linhas.map(doc => <LinhaDocumento key={doc.tipo + ':' + doc.origemId} doc={doc} />)}
                </tbody>
            </table>
        </div>
    );
}

export function Documentos() {
    const [filtro, setFiltro] = useState<Filtro>('TODOS');
    const [consulta, setConsulta] = useState<Consulta>({ estado: 'carregando' });
    const [tentativa, setTentativa] = useState(0);

    useEffect(() => {
        const controller = new AbortController();
        const { signal } = controller;
        documentoService.listar(signal).then(documentos => {
            if (!signal.aborted) setConsulta({ estado: 'sucesso', documentos });
        }).catch((erro: unknown) => {
            if (signal.aborted || axios.isCancel(erro)) return;
            setConsulta({
                estado: 'erro',
                acessoNegado: axios.isAxiosError(erro) && erro.response?.status === 403,
                mensagem: getApiError(erro, 'Não foi possível carregar os documentos.'),
            });
        });
        return () => controller.abort();
    }, [tentativa]);

    function tentarNovamente() {
        setConsulta({ estado: 'carregando' });
        setTentativa(anterior => anterior + 1);
    }

    return (
        <div className="documentos-pagina">
            <header className="app-page-header">
                <div>
                    <h1>Documentos</h1>
                    <p className="page-header-breadcrumb">Hut8 / Financeiro / Documentos</p>
                </div>
            </header>
            <section className="documentos-cartao" aria-labelledby="documentos-titulo">
                <h2 id="documentos-titulo">Arquivo de documentos</h2>
                <div className="documentos-filtros" role="group" aria-label="Filtrar por tipo">
                    {filtros.map(({ tipo, nome }) => (
                        <button key={tipo} type="button" aria-pressed={filtro === tipo} onClick={() => setFiltro(tipo)}>
                            {nome}
                        </button>
                    ))}
                </div>
                {consulta.estado === 'carregando' && <p className="documentos-estado" role="status">Carregando documentos...</p>}
                {consulta.estado === 'erro' && (
                    <div className="documentos-estado documentos-erro" role="alert">
                        {consulta.acessoNegado && <strong>Acesso negado. </strong>}
                        {consulta.mensagem}
                        {!consulta.acessoNegado && <button type="button" onClick={tentarNovamente}>Tentar novamente</button>}
                    </div>
                )}
                {consulta.estado === 'sucesso' && <Lista documentos={consulta.documentos} filtro={filtro} />}
            </section>
        </div>
    );
}
