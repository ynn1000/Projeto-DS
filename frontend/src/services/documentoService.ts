import api from './api';
import type { Documento } from '../types/documento';

export const documentoService = {
    async listar(signal?: AbortSignal): Promise<Documento[]> {
        const response = await api.get<Documento[]>('/documentos', { signal });
        return response.data;
    },
};
