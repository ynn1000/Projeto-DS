package ds.FinHut8.documento;

import ds.FinHut8.caixa.Caixa;
import ds.FinHut8.caixa.CaixaRepository;
import ds.FinHut8.documento.dtos.DocumentoResponseDTO;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class DocumentoService {

    private final DocumentoRepository repository;
    private final CaixaRepository caixaRepository;

    public DocumentoService(DocumentoRepository repository, CaixaRepository caixaRepository) {
        this.repository = repository;
        this.caixaRepository = caixaRepository;
    }

    @Transactional(readOnly = true)
    public List<DocumentoResponseDTO> listar() {
        Integer caixaId = caixaRepository.find().map(Caixa::id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Caixa não encontrado."));
        return repository.listar(caixaId);
    }
}
