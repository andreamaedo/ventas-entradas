package cl.duoc.compras.service;

import cl.duoc.compras.dto.CompraMensaje;
import cl.duoc.compras.model.Compra;
import cl.duoc.compras.repository.CompraRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class CompraService {

    private final CompraRepository repo;
    private final S3StorageService s3;

    public CompraService(CompraRepository repo, S3StorageService s3) {
        this.repo = repo;
        this.s3 = s3;
    }

    /**
     * Sube el comprobante a S3 y guarda la compra en Oracle.
     * @return false si la compra ya estaba guardada (mensaje repetido)
     */
    public boolean guardar(CompraMensaje m) {
        if (m.incompleto()) {
            throw new IllegalArgumentException("Mensaje incompleto, no se puede guardar");
        }
        if (repo.existsByCodigo(m.codigo())) {
            return false;
        }
        String key = "comprobantes/" + m.eventoId() + "/" + m.codigo() + ".txt";
        s3.subir(key, comprobante(m));

        Compra c = new Compra();
        c.setCodigo(m.codigo());
        c.setEventoId(m.eventoId());
        c.setEvento(m.evento());
        c.setFechaEvento(m.fechaEvento());
        c.setUsuario(m.usuario());
        c.setCantidad(m.cantidad());
        c.setPrecioUnitario(m.precioUnitario());
        c.setTotal(m.total());
        c.setS3Key(key);
        repo.save(c);
        return true;
    }

    public List<Compra> listar() {
        return repo.findAllByOrderByIdDesc();
    }

    /** Un Cliente solo puede bajar sus propios comprobantes; el Admin, todos. */
    public byte[] descargarComprobante(String codigo, String usuario, boolean esAdmin) {
        Compra c = repo.findByCodigo(codigo)
                .orElseThrow(() -> new NoSuchElementException(
                        "No existe una compra procesada con codigo " + codigo));
        if (!esAdmin && !c.getUsuario().equalsIgnoreCase(usuario)) {
            throw new AccessDeniedException("Este comprobante pertenece a otro usuario");
        }
        return s3.descargar(c.getS3Key());
    }

    private byte[] comprobante(CompraMensaje m) {
        String txt = """
                ========================================
                        COMPROBANTE DE COMPRA
                ========================================
                Codigo:           %s
                Evento:           %s
                Fecha del evento: %s
                Comprador:        %s
                Entradas:         %d
                Precio unitario:  $%s
                TOTAL:            $%s
                ========================================
                """.formatted(m.codigo(), m.evento(), m.fechaEvento(), m.usuario(), m.cantidad(),
                m.precioUnitario().toPlainString(), m.total().toPlainString());
        return txt.getBytes(StandardCharsets.UTF_8);
    }
}
