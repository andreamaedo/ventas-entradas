package cl.duoc.eventos.controller;

import cl.duoc.eventos.dto.EventoRequest;
import cl.duoc.eventos.model.Evento;
import cl.duoc.eventos.repository.EventoRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/eventos")
public class EventoController {

    private final EventoRepository repo;

    public EventoController(EventoRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public List<Evento> listar() {
        return repo.findAllByOrderByFechaAsc();
    }

    @GetMapping("/{id}")
    public Evento obtener(@PathVariable("id") Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("No existe el evento con id " + id));
    }

    @PostMapping
    public ResponseEntity<Evento> agregar(@Valid @RequestBody EventoRequest req) {
        Evento e = new Evento();
        e.setNombre(req.nombre().trim());
        e.setFecha(req.fecha());
        e.setPrecio(req.precio());
        return ResponseEntity.status(HttpStatus.CREATED).body(repo.save(e));
    }
}
