package cl.duoc.compras.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Mensaje JSON que viaja por la cola. Es el mismo resumen que recibe el cliente. */
public record CompraMensaje(
        @NotBlank String codigo,
        @NotNull Long eventoId,
        @NotBlank String evento,
        @NotNull LocalDate fechaEvento,
        @NotBlank String usuario,
        @NotNull @Positive Integer cantidad,
        @NotNull BigDecimal precioUnitario,
        @NotNull BigDecimal total
) {
    public boolean incompleto() {
        return codigo == null || eventoId == null || evento == null || fechaEvento == null
                || usuario == null || cantidad == null || precioUnitario == null || total == null;
    }
}
