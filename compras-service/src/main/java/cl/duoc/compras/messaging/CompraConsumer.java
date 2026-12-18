package cl.duoc.compras.messaging;

import cl.duoc.compras.config.RabbitConfig;
import cl.duoc.compras.dto.CompraMensaje;
import cl.duoc.compras.dto.ResultadoProcesamiento;
import cl.duoc.compras.service.CompraService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.GetResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * CONSUMIDOR: saca los mensajes de ventas.cola uno por uno, sube el comprobante a S3
 * y guarda la compra en Oracle. Cada mensaje se intenta 3 veces; si sigue fallando se
 * rechaza y RabbitMQ lo mueve solo a ventas.cola.errores.
 */
@Component
public class CompraConsumer {

    private static final Logger log = LoggerFactory.getLogger(CompraConsumer.class);
    private static final int MAX_INTENTOS = 3;

    private final RabbitTemplate rabbit;
    private final AmqpAdmin admin;
    private final ObjectMapper objectMapper;
    private final CompraService service;

    public CompraConsumer(RabbitTemplate rabbit, AmqpAdmin admin, ObjectMapper objectMapper, CompraService service) {
        this.rabbit = rabbit;
        this.admin = admin;
        this.objectMapper = objectMapper;
        this.service = service;
    }

    public ResultadoProcesamiento procesar(int maximo) {
        List<String> detalle = new ArrayList<>();
        int[] contadores = new int[2]; // [0] guardadas, [1] a errores

        for (int i = 0; i < maximo; i++) {
            Boolean habiaMensaje = rabbit.execute(channel -> {
                GetResponse respuesta = channel.basicGet(RabbitConfig.COLA, false); // ack manual
                if (respuesta == null) {
                    return false; // cola vacia
                }
                long tag = respuesta.getEnvelope().getDeliveryTag();
                try {
                    CompraMensaje m = objectMapper.readValue(respuesta.getBody(), CompraMensaje.class);
                    boolean nueva = guardarConReintentos(m);
                    channel.basicAck(tag, false);
                    if (nueva) {
                        contadores[0]++;
                        detalle.add("OK: compra " + m.codigo() + " guardada en Oracle y S3");
                    } else {
                        detalle.add("REPETIDA: compra " + m.codigo() + " ya estaba guardada");
                    }
                } catch (Exception e) {
                    channel.basicReject(tag, false); // sin reencolar: va a la cola de errores
                    contadores[1]++;
                    detalle.add("ERROR: " + e.getMessage() + " -> enviado a " + RabbitConfig.COLA_ERRORES);
                    log.warn("[CONSUMIDOR] Mensaje enviado a {}: {}", RabbitConfig.COLA_ERRORES, e.getMessage());
                }
                return true;
            });
            if (!Boolean.TRUE.equals(habiaMensaje)) {
                break;
            }
        }

        if (detalle.isEmpty()) {
            detalle.add("La cola no tenia mensajes pendientes");
        }
        return new ResultadoProcesamiento(contadores[0], contadores[1],
                contarMensajes(RabbitConfig.COLA), contarMensajes(RabbitConfig.COLA_ERRORES), detalle);
    }

    private boolean guardarConReintentos(CompraMensaje m) {
        RuntimeException ultimoError = null;
        for (int intento = 1; intento <= MAX_INTENTOS; intento++) {
            try {
                return service.guardar(m);
            } catch (RuntimeException e) {
                ultimoError = e;
                log.warn("[CONSUMIDOR] Intento {}/{} fallo: {}", intento, MAX_INTENTOS, e.getMessage());
            }
        }
        throw ultimoError;
    }

    /** Cantidad de mensajes en una cola (-1 si no se pudo consultar). */
    public int contarMensajes(String cola) {
        Properties props = admin.getQueueProperties(cola);
        if (props == null || props.get(RabbitAdmin.QUEUE_MESSAGE_COUNT) == null) {
            return -1;
        }
        return ((Number) props.get(RabbitAdmin.QUEUE_MESSAGE_COUNT)).intValue();
    }
}
