package cl.duoc.eventos.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EventoRequest(
        @NotBlank @Size(max = 150) String nombre,
        @NotNull @Future LocalDate fecha,
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal precio
) {}
