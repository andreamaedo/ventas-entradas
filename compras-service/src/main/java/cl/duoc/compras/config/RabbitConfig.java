package cl.duoc.compras.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * productor -> ventas.exchange -(compra.nueva)-> ventas.cola
 *                     si el consumidor rechaza el mensaje:
 *              ventas.dlx ------(compra.error)-> ventas.cola.errores
 *
 * Spring crea el exchange, las colas y los bindings al conectarse a RabbitMQ.
 */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "ventas.exchange";
    public static final String DLX = "ventas.dlx";
    public static final String COLA = "ventas.cola";
    public static final String COLA_ERRORES = "ventas.cola.errores";
    public static final String RK_NUEVA = "compra.nueva";
    public static final String RK_ERROR = "compra.error";

    @Bean
    public DirectExchange ventasExchange() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX, true, false);
    }

    @Bean
    public Queue colaVentas() {
        return QueueBuilder.durable(COLA)
                .deadLetterExchange(DLX)
                .deadLetterRoutingKey(RK_ERROR)
                .build();
    }

    @Bean
    public Queue colaErrores() {
        return QueueBuilder.durable(COLA_ERRORES).build();
    }

    @Bean
    public Binding bindingVentas() {
        return BindingBuilder.bind(colaVentas()).to(ventasExchange()).with(RK_NUEVA);
    }

    @Bean
    public Binding bindingErrores() {
        return BindingBuilder.bind(colaErrores()).to(deadLetterExchange()).with(RK_ERROR);
    }

    /** Los mensajes viajan como JSON y se pueden leer en la consola de RabbitMQ. */
    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
