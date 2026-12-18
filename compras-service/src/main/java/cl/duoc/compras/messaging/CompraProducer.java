package cl.duoc.compras.messaging;

import cl.duoc.compras.config.RabbitConfig;
import cl.duoc.compras.dto.CompraMensaje;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/** PRODUCTOR: deja la compra en ventas.cola y espera la confirmacion de RabbitMQ. */
@Component
public class CompraProducer {

    private static final Logger log = LoggerFactory.getLogger(CompraProducer.class);

    private final RabbitTemplate rabbit;

    public CompraProducer(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    /** Si RabbitMQ no confirma la entrega lanza AmqpException, que el cliente ve como 503. */
    public void publicar(CompraMensaje mensaje) {
        CorrelationData cd = new CorrelationData(mensaje.codigo());
        rabbit.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.RK_NUEVA, mensaje, cd);

        boolean confirmado;
        try {
            confirmado = cd.getFuture().get(5, TimeUnit.SECONDS).isAck() && cd.getReturned() == null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AmqpException("envio interrumpido", e);
        } catch (Exception e) {
            throw new AmqpException("RabbitMQ no confirmo el mensaje", e);
        }
        if (!confirmado) {
            throw new AmqpException("RabbitMQ rechazo el mensaje");
        }
        log.info("[PRODUCTOR] Compra {} enviada a {}", mensaje.codigo(), RabbitConfig.COLA);
    }
}
