package ds.FinHut8.orcamento.dtos;

import java.math.BigDecimal;

public record SubverbaCreateDTO(String nome, BigDecimal valorReservado, BigDecimal percentual) {
    public SubverbaCreateDTO(String nome, BigDecimal valorReservado) {
        this(nome, valorReservado, null);
    }
}
