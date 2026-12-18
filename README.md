# Plataforma de venta de entradas (CDY2204, Evaluación Final Transversal)

Tres microservicios en Spring Boot que muestran y agregan eventos, venden entradas y procesan las compras con una cola RabbitMQ.

| Servicio | Puerto | Función |
|---|---|---|
| `bff-ventas` | 8080 (público) | BFF: única puerta de entrada. Calcula el resumen y orquesta la cola |
| `eventos-service` | 8081 (interno) | Muestra y agrega eventos en Oracle |
| `compras-service` | 8082 (interno) | Productor y consumidor; guarda en S3 y Oracle |
| `rabbitmq` | 15672 (consola) | `ventas.cola` y `ventas.cola.errores` |

## Recorrido de una compra

1. `POST /api/compras`: el BFF pide el evento, calcula el total, deja el mensaje en la cola y devuelve el resumen.
2. `POST /api/compras/procesar`: se consume la cola, se sube el comprobante a S3 y se guarda la compra en Oracle.
3. Si un mensaje falla 3 veces, RabbitMQ lo mueve a `ventas.cola.errores`.

## Endpoints (registrados en AWS API Gateway)

| Método | Ruta | Rol |
|---|---|---|
| GET | `/api/eventos` | Admin o Cliente |
| POST | `/api/eventos` | Admin |
| POST | `/api/compras` | Admin o Cliente |
| POST | `/api/compras/procesar` | Admin |
| GET | `/api/compras` | Admin |
| GET | `/api/compras/{codigo}/comprobante` | Admin o Cliente (el Cliente, solo los suyos) |
| GET | `/api/cola/estado` | Admin |

Los roles `Ventas.Admin` y `Ventas.Cliente` son App roles de Azure (Entra ID). Sin token responde 401 y sin el rol, 403.

## Despliegue

Cada `push` a `main` ejecuta `.github/workflows/deploy.yml`: construye las imágenes, las publica en Docker Hub y actualiza la EC2.

Secretos de GitHub: `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`, `EC2_HOST`, `USER_SERVER` y `EC2_SSH_KEY`.
En la EC2 debe existir `~/ventas/.env` con las variables de `.env.example`.

## Base de datos y pruebas

- Tablas: `database/oracle.sql`
- Pruebas: `postman/ventas.postman_collection.json`
