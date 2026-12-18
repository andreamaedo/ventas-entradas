package cl.duoc.compras.controller;

import cl.duoc.compras.config.RabbitConfig;
import cl.duoc.compras.dto.CompraMensaje;
import cl.duoc.compras.dto.ResultadoProcesamiento;
import cl.duoc.compras.messaging.CompraConsumer;
import cl.duoc.compras.messaging.CompraProducer;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/** Endpoints de la cola. Los llama el BFF, no el cliente. */
@RestController
@RequestMapping("/api/cola")
public class ColaController {

    private final CompraProducer producer;
    private final CompraConsumer consumer;

    public ColaController(CompraProducer producer, CompraConsumer consumer) {
        this.producer = producer;
        this.consumer = consumer;
    }

    @PostMapping("/producir")
    public Map<String, String> producir(@Valid @RequestBody CompraMensaje mensaje) {
        producer.publicar(mensaje);
        return Map.of("cola", RabbitConfig.COLA, "codigo", mensaje.codigo());
    }

    @PostMapping("/consumir")
    public ResultadoProcesamiento consumir() {
        return consumer.procesar(50);
    }

    @GetMapping("/estado")
    public Map<String, Integer> estado() {
        Map<String, Integer> r = new LinkedHashMap<>();
        r.put(RabbitConfig.COLA, consumer.contarMensajes(RabbitConfig.COLA));
        r.put(RabbitConfig.COLA_ERRORES, consumer.contarMensajes(RabbitConfig.COLA_ERRORES));
        return r;
    }
}
