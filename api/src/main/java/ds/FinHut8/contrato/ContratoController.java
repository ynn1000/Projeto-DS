package ds.FinHut8.contrato;

import ds.FinHut8.contrato.dtos.ContratoCreateDTO;
import ds.FinHut8.contrato.dtos.ContratoResponseDTO;
import ds.FinHut8.contrato.dtos.ContratoStatusUpdateDTO;
import ds.FinHut8.contrato.dtos.ContratoUpdateDTO;
import ds.FinHut8.contrato.dtos.PrestacaoCreateDTO;
import ds.FinHut8.contrato.enums.StatusContrato;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/contratos")
@PreAuthorize("hasRole('ADMIN')")
public class ContratoController {

    private final ContratoService service;

    public ContratoController(ContratoService service) {
        this.service = service;
    }

    @GetMapping
    public List<ContratoResponseDTO> listar(
            @RequestParam(required = false) Integer projetoId,
            @RequestParam(required = false) String clienteNome,
            @RequestParam(required = false) StatusContrato status) {
        return service.listar(projetoId, clienteNome, status);
    }

    @GetMapping("/{id}")
    public ContratoResponseDTO buscarPorId(@PathVariable Integer id) {
        return service.buscarPorId(id);
    }

    @GetMapping("/{id}/prestacoes")
    public List<PrestacaoContratoDTO> listarPrestacoes(@PathVariable Integer id) {
        return service.listarPrestacoes(id);
    }

    @PostMapping("/{id}/prestacoes")
    public ResponseEntity<PrestacaoContratoDTO> criarPrestacao(@PathVariable Integer id, @RequestBody PrestacaoCreateDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.criarPrestacao(id, dto));
    }

    @PutMapping("/{id}/prestacoes/{prestacaoId}")
    public PrestacaoContratoDTO atualizarPrestacao(@PathVariable Integer id, @PathVariable Integer prestacaoId,
                                                    @RequestBody PrestacaoCreateDTO dto) {
        return service.atualizarPrestacao(id, prestacaoId, dto);
    }

    @PatchMapping("/{id}/prestacoes/{prestacaoId}/cancelamento")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelarPrestacao(@PathVariable Integer id, @PathVariable Integer prestacaoId) {
        service.cancelarPrestacao(id, prestacaoId);
    }

    @GetMapping("/{id}/arquivo")
    public ResponseEntity<FileSystemResource> baixarArquivo(@PathVariable Integer id) {
        var arquivo = service.baixarArquivo(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header("Cache-Control", "private, no-store")
                .header("Content-Disposition", ContentDisposition.attachment()
                        .filename(arquivo.nome(), StandardCharsets.UTF_8).build().toString())
                .body(arquivo.recurso());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ContratoResponseDTO criarComArquivo(@RequestPart("contrato") ContratoCreateDTO dto,
                                              @RequestPart("arquivo") MultipartFile arquivo) {
        return service.criar(dto, arquivo);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ContratoResponseDTO atualizarComArquivo(@PathVariable Integer id,
                                                  @RequestPart("contrato") ContratoUpdateDTO dto,
                                                  @RequestPart("arquivo") MultipartFile arquivo) {
        return service.atualizar(id, dto, arquivo);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ContratoResponseDTO> criar(@RequestBody ContratoCreateDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.criar(dto, null));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ContratoResponseDTO atualizar(@PathVariable Integer id,
                                         @RequestBody ContratoUpdateDTO dto) {
        return service.atualizar(id, dto, null);
    }

    @PatchMapping("/{id}/status")
    public ContratoResponseDTO atualizarStatus(@PathVariable Integer id,
                                               @RequestBody ContratoStatusUpdateDTO dto) {
        return service.atualizarStatus(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Integer id) {
        service.excluir(id);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> responderErro(ResponseStatusException erro) {
        return ResponseEntity.status(erro.getStatusCode()).body(erro.getBody());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> responderJsonInvalido(HttpMessageNotReadableException erro) {
        ProblemDetail detalhe = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "O corpo da requisição está ausente ou contém JSON inválido. Confira os campos e seus tipos."
        );
        return ResponseEntity.badRequest().body(detalhe);
    }
}
