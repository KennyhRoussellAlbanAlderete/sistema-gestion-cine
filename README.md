# Sistema de Gestión de Cine · Microservicios

Plataforma para la operación de un cine: cartelera, programación de funciones, venta de boletos con
selección de asiento, dulcería, control de acceso en sala y auditoría. Backend con **9 microservicios
Spring Boot** comunicados por **OpenFeign** y **Apache Kafka**, y dos frontends **Angular**: portal de
clientes y panel administrativo.

## Arquitectura

```
cinema-client (Angular) ─┐                         ┌─► auth-service      (usuarios, JWT, recuperación)
                         ├─► api-gateway :8080 ────┼─► movie-service     (cartelera)
cinema-frontend (Angular)┘   · CORS                ├─► showing-service   (funciones y asientos)
                             · circuit breaker     ├─► ticket-service    (boletos)
                             · tokens revocados    ├─► snack-service     (dulcería)
                                                   ├─► sale-service      (ventas y reportes)
            eureka-server :8761 (descubrimiento)   ├─► access-service    (control de acceso)
                                                   └─► audit-service     (auditoría)

Kafka:  auditoria-eventos  (todos → audit-service)
        venta-completada   (sale → ticket)
        token-revocado     (auth → api-gateway)
```

Cada servicio tiene su propia base de datos MySQL. El módulo **`cinema-common`** reúne lo que antes
estaba copiado en cada servicio: validación del JWT, roles, comunicación interna y manejo de errores.

## Roles

| Rol | Puede |
|-----|-------|
| `CLIENT` | Ver cartelera, comprar boletos y dulcería **para sí mismo**, ver solo sus compras |
| `CASHIER` | Vender boletos y dulcería en boletería para un cliente, ver ventas |
| `DOORMAN` | Validar boletos en la entrada de la sala |
| `ADMIN` | Todo lo anterior, gestión de catálogo, usuarios, reportes y auditoría |

## Flujo de compra

1. **Reserva:** `ticket-service` crea el boleto en estado `RESERVED` y `showing-service` descuenta el
   asiento con un `UPDATE` atómico. Un índice único (función, asiento) impide la doble venta aunque dos
   clientes compren a la vez.
2. **Dulcería:** `snack-service` crea el pedido `PENDING` y aparta el stock dentro de una transacción.
3. **Venta:** `sale-service` valida que los boletos estén reservados, que sean del mismo cliente y que el
   pedido esté pendiente. Recién entonces activa los boletos (`ACTIVE`) y confirma el pedido. Si algo
   falla a mitad de camino, revierte lo hecho (compensación).
4. **Expiración:** las reservas y pedidos que no se pagan en 15 minutos se cancelan solos y liberan
   asientos y stock (tareas `@Scheduled`).
5. **Acceso:** el portero valida el boleto. Solo entra si está pagado y es de la función del día, y queda
   marcado como `USED` para que no se reutilice.
6. **Anulación:** anular una venta cancela sus boletos (libera los asientos) y devuelve el stock de dulcería.

## Seguridad

- **JWT** con id, usuario y rol. Los servicios toman la identidad del token, nunca del body.
- **Control por rol** en cada servicio, más reglas de propiedad: un cliente solo ve y modifica lo suyo.
- **El registro público siempre crea clientes.** Solo un `ADMIN` autenticado puede crear cajeros,
  porteros o administradores.
- **Logout real:** el token revocado se publica en Kafka y el API Gateway lo rechaza en todo el sistema.
- **Recuperación de contraseña:** el código se liga al email, se guarda como hash, vence en 15 minutos,
  se invalida tras 5 intentos fallidos y se limita a un envío por minuto.
- **Llamadas internas:** las operaciones entre servicios (activar boleto, reservar asiento, marcar como
  usado) exigen una clave interna que el Gateway elimina de las peticiones externas.
- Credenciales y secretos por **variables de entorno** (ver `.env.example`), CORS restringido a los
  frontends y errores 403/404/409 coherentes.

## Cómo ejecutarlo

**Requisitos:** Java 21, Maven, Node 22, MySQL 8 y Apache Kafka 3.x (modo KRaft).

```bash
# 1. Kafka (en la carpeta de Kafka)
bin/kafka-storage.sh random-uuid
bin/kafka-storage.sh format -t <uuid> -c config/kraft/server.properties
bin/kafka-server-start.sh config/kraft/server.properties

# 2. Backend: compilar todo (incluye cinema-common) y levantar en este orden
cd backend
mvn install -DskipTests
#   eureka-server → servicios → api-gateway   (mvn spring-boot:run en cada carpeta, o desde el IDE)

# 3. Frontends
cd frontend/cinema-frontend && npm install && npm start            # panel administrativo (4200)
cd frontend/cinema-client   && npm install && npx ng serve --port 4201   # portal de clientes
```

Los valores por defecto sirven para desarrollo local (MySQL `root`/`root123`). En cualquier otro
entorno, defina las variables de `.env.example`. La recuperación de contraseña por correo necesita
`MAIL_USERNAME` y `MAIL_PASSWORD` (contraseña de aplicación de Gmail).

**Datos de prueba:** `database/test-data` (ver su README). Si ya tenía una base de la versión anterior,
ejecute una vez `database/ticket-service/migracion-bloqueo-asientos.sql`.

## Pruebas

```bash
cd backend && mvn verify
```

Pruebas unitarias de las reglas de negocio y de seguridad: doble venta de asientos, compensación de
ventas fallidas, stock transaccional, expiración de reservas, control de acceso por fecha y pago,
roles en el registro, bloqueo del código de recuperación, validación del JWT y tokens revocados en el
Gateway. GitHub Actions compila los 11 módulos y ambos frontends en cada push.

## Estructura

```
backend/
  cinema-common/     seguridad, roles y errores compartidos
  api-gateway/       enrutamiento, CORS, circuit breaker, tokens revocados
  eureka-server/     descubrimiento de servicios
  *-service/         microservicios de negocio
frontend/
  cinema-frontend/   panel administrativo (admin, cajero, portero)
  cinema-client/     portal de clientes
database/            procedimientos almacenados, migraciones y datos de prueba
```

## Autor

**Kennyh Roussell Alban Alderete** · [LinkedIn](https://www.linkedin.com/in/kennyh-alban-alderete-5bbb0635b)
