import { useRef, useState } from 'react';
import { transacaoService } from '../../services/transacaoService';
import './comprovante.css';

interface CampoProps {
    titulo?: string;
    arquivo: File | null;
    selecionar: (arquivo: File | null) => void;
    desabilitado: boolean;
}

export function CampoComprovante({ arquivo, selecionar, desabilitado, titulo = 'Arquivo do comprovante' }: CampoProps) {
    const entrada = useRef<HTMLInputElement>(null);
    const [erro, setErro] = useState('');

    function escolher(item: File) {
        let mensagem = '';
        if (!item.size) mensagem = 'O arquivo está vazio.';
        else if (item.size > 10 * 1024 * 1024) mensagem = 'O arquivo ultrapassa 10 MB.';
        else if (!/\.(pdf|jpe?g|png|webp)$/i.test(item.name)) mensagem = 'Formato de arquivo inválido.';
        setErro(mensagem);
        selecionar(mensagem ? null : item);
    }

    return (
        <div className="campo-comprovante">
            <span>{titulo}</span>
            <div className="seletor-comprovante">
                <input type="file" hidden ref={entrada} accept=".pdf,.jpeg,.jpg,.png,.webp"
                    aria-label={titulo} disabled={desabilitado}
                    onChange={event => {
                        const item = event.target.files?.[0];
                        if (item) escolher(item);
                        event.target.value = '';
                    }} />
                <button type="button" disabled={desabilitado} onClick={() => entrada.current?.click()}>
                    {arquivo ? 'Trocar arquivo' : 'Escolher arquivo'}
                </button>
                <span aria-live="polite" title={arquivo?.name}>{arquivo?.name ?? 'Nenhum arquivo selecionado'}</span>
                {arquivo && <button type="button" disabled={desabilitado} onClick={() => selecionar(null)}>Remover</button>}
            </div>
            <small>PDF, JPG, PNG ou WebP de até 10 MB.</small>
            {erro && <small role="alert">{erro} Escolha outro arquivo.</small>}
        </div>
    );
}

export function ArquivoComprovante({ id, referencia, download = transacaoService.baixarComprovante }: { id: number; referencia: string; download?: (id: number) => Promise<Blob> }) {
    const [baixando, setBaixando] = useState(false);
    const [erro, setErro] = useState(false);
    if (/^https?:\/\//i.test(referencia)) {
        return <a href={referencia} target="_blank" rel="noopener noreferrer">Abrir documento</a>;
    }
    if (!referencia.startsWith('upload:')) return <span>{referencia}</span>;
    const nome = referencia.split('/').at(-1) || 'comprovante';

    async function baixar() {
        setBaixando(true);
        setErro(false);
        try {
            const dados = await download(id);
            const link = document.createElement('a');
            link.href = URL.createObjectURL(dados);
            link.download = nome;
            link.click();
            window.setTimeout(() => URL.revokeObjectURL(link.href), 30000);
        } catch {
            setErro(true);
        } finally {
            setBaixando(false);
        }
    }

    return (
        <span className="download-comprovante">
            <button type="button" disabled={baixando} onClick={baixar} title={nome}>
                {baixando ? 'Baixando...' : 'Baixar ' + nome}
            </button>
            {erro && <small role="alert">Não foi possível baixar o arquivo.</small>}
        </span>
    );
}
