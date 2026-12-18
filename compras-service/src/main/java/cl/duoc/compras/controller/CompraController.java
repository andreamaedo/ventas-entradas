package cl.duoc.compras.controller;

import cl.duoc.compras.config.SecurityConfig;
import cl.duoc.compras.model.Compra;
import cl.duoc.compras.service.CompraService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/compras")
public class CompraController {

    private final CompraService service;

    public CompraController(CompraService service) {
        this.service = service;
    }

    @GetMapping
    public List<Compra> listar() {
        return service.listar();
    }

    @GetMapping("/{codigo}/comprobante")
    public ResponseEntity<byte[]> comprobante(@PathVariable("codigo") String codigo,
                                              @AuthenticationPrincipal Jwt jwt) {
        // Mismo criterio que usa el BFF para saber quien compro
        String usuario = jwt.hasClaim("preferred_username")
                ? jwt.getClaimAsString("preferred_username") : jwt.getSubject();
        List<String> roles = jwt.getClaimAsStringList("roles");
        boolean esAdmin = roles != null && roles.contains(SecurityConfig.ROL_ADMIN);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(service.descargarComprobante(codigo, usuario, esAdmin));
    }
}
