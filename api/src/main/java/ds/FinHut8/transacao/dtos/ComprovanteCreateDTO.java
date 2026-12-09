package ds.FinHut8.transacao.dtos;

import ds.FinHut8.transacao.ComprovanteTipo;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

public record ComprovanteCreateDTO(ComprovanteTipo tipo, MultipartFile arquivo, String numeroNotaFiscal,
                                   BigDecimal valor, @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataDocumento) {}
