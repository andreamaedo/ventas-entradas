package cl.duoc.compras.dto;

import java.util.List;

/** Respuesta del endpoint que consume la cola. */
public record ResultadoProcesamiento(
        int guardadasEnOracle,
        int enviadasAErrores,
        int pendientesEnCola,
        int mensajesEnErrores,
        List<String> detalle
) {}
