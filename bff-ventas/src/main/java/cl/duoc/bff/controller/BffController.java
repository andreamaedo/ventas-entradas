package cl.duoc.bff.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class BffController {

    public record Evento(Long id, String nombre, LocalDate fecha, BigDecimal precio) {}
    public record CompraRequest(@NotNull Long eventoId, @NotNull @Min(1) @Max(10) Integer cantidad) {}
    public record Resumen(String codigo, Long eventoId, String evento, LocalDate fechaEvento, String usuario,
                          int cantidad, BigDecimal precioUnitario, BigDecimal total) {}

    private final RestClient eventos;
    private final RestClient compras;

    public BffController(@Value("${EVENTOS_URL:http://localhost:8081}") String eventosUrl,
                         @Value("${COMPRAS_URL:http://localhost:8082}") String comprasUrl,
                         RestClient.Builder builder) {
        this.eventos = builder.clone().baseUrl(eventosUrl).build();
        this.compras = builder.clone().baseUrl(comprasUrl).build();
    }

    // 1) Mostrar eventos
    @GetMapping("/eventos")
    public ResponseEntity<String> listar(@RequestHeader("Authorization") String auth) {
        return json(eventos.get().uri("/api/eventos").header("Authorization", auth).retrieve().body(String.class));
    }

    // 2) Agregar evento
    @PostMapping("/eventos")
    public ResponseEntity<String> agregar(@RequestHeader("Authorization") String auth, @RequestBody String body) {
        String creado = eventos.post().uri("/api/eventos").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(String.class);
        return ResponseEntity.status(201).contentType(MediaType.APPLICATION_JSON).body(creado);
    }

    // 3) Comprar: arma el resumen y lo manda a la cola (PRODUCIR)
    @PostMapping("/compras")
    public ResponseEntity<Resumen> comprar(@RequestHeader("Authorization") String auth,
                                           @AuthenticationPrincipal Jwt jwt,
                                           @Valid @RequestBody CompraRequest req) {
        Evento e = eventos.get().uri("/api/eventos/{id}", req.eventoId())
                .header("Authorization", auth).retrieve().body(Evento.class);
        String usuario = jwt.hasClaim("preferred_username") ? jwt.getClaimAsString("preferred_username") : jwt.getSubject();
        Resumen r = new Resumen(UUID.randomUUID().toString(), e.id(), e.nombre(), e.fecha(), usuario,
                req.cantidad(), e.precio(), e.precio().multiply(BigDecimal.valueOf(req.cantidad())));
        compras.post().uri("/api/cola/producir").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).body(r).retrieve().toBodilessEntity();
        return ResponseEntity.status(201).body(r);
    }

    // 4) Procesar la cola: sube a S3 y guarda en Oracle (CONSUMIR)
    @PostMapping("/compras/procesar")
    public ResponseEntity<String> procesar(@RequestHeader("Authorization") String auth) {
        return json(compras.post().uri("/api/cola/consumir").header("Authorization", auth).retrieve().body(String.class));
    }

    // 5) Compras ya procesadas
    @GetMapping("/compras")
    public ResponseEntity<String> listarCompras(@RequestHeader("Authorization") String auth) {
        return json(compras.get().uri("/api/compras").header("Authorization", auth).retrieve().body(String.class));
    }

    // 6) Descargar comprobante desde S3
    @GetMapping("/compras/{codigo}/comprobante")
    public ResponseEntity<byte[]> comprobante(@RequestHeader("Authorization") String auth, @PathVariable String codigo) {
        byte[] archivo = compras.get().uri("/api/compras/{c}/comprobante", codigo)
                .header("Authorization", auth).retrieve().body(byte[].class);
        return ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"comprobante.txt\"")
                .body(archivo);
    }

    // 7) Estado de las colas
    @GetMapping("/cola/estado")
    public ResponseEntity<String> estado(@RequestHeader("Authorization") String auth) {
        return json(compras.get().uri("/api/cola/estado").header("Authorization", auth).retrieve().body(String.class));
    }

    // Si un microservicio responde 404, 403, etc., el BFF devuelve lo mismo
    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<String> error(RestClientResponseException ex) {
        return ResponseEntity.status(ex.getStatusCode()).contentType(MediaType.APPLICATION_JSON)
                .body(ex.getResponseBodyAsString());
    }

    private static ResponseEntity<String> json(String body) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(body);
    }
}
