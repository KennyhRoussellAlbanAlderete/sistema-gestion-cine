# Sistema de Gestión de Cine · Microservicios

Plataforma para la operación de un cine: cartelera, programación de funciones, venta de boletos con
selección de asiento, dulcería, control de acceso en sala y auditoría. Backend con **9 microservicios
Spring Boot** comunicados por **OpenFeign** y **Apache Kafka**, y dos frontends **Angular**: portal de
clientes y panel administrativo.

## Arquitectura

```
web de clientes  (Angular + nginx) ─┐               ┌─► auth-service      (usuarios, JWT, recuperación)
                                    ├─► api-gateway ┼─► movie-service     (cartelera)
panel admin      (Angular + nginx) ─┘   :8080       ├─► showing-service   (funciones y asientos)
                                        · circuit   ├─► ticket-service    (boletos)
                                          breaker   ├─► snack-service     (dulcería)
                                        · tokens    │
                                          revocados │
                                                    ├─► sale-service      (ventas y reportes)
            eureka-server :8761 (descubrimiento)    ├─► access-service    (control de acceso)
                                                    └─► audit-service     (auditoría)

Kafka:  auditoria-eventos  (todos → audit-service)
        venta-completada   (sale → ticket)
        token-revocado     (auth → api-gateway)
        funcion-cancelada  (showing → sale: anulación automática)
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
   Lo pagado solo se anula anulando su venta, y no después de que empezó la función.
7. **Integridad:** una función con boletos vendidos no cambia de película, sala, fecha ni hora, ni se
   elimina; una película con funciones no se elimina (se desactiva).
8. **Programación automática:** el administrador define plantillas (película, sala, días de la semana,
   hora, precio, vigencia) y `showing-service` genera solo las funciones de los próximos 7 días; cada
   hora completa las que falten y da por terminadas las que ya pasaron. Nunca duplica ni recrea una
   función cancelada.
9. **Cancelación de una función:** `showing-service` publica `funcion-cancelada` en Kafka y
   `sale-service` anula automáticamente las ventas de esa función (con su dulcería) y las reservas sin
   pagar. El cliente ve el aviso en *Mis boletos*. Si alguien ya había entrado a la sala, esa venta queda
   para revisión manual.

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

### Con Docker (recomendado)

Solo necesita **Docker Desktop** (o Docker Engine con Compose v2).

```bash
git clone https://github.com/KennyhRoussellAlbanAlderete/sistema-gestion-cine.git
cd sistema-gestion-cine
docker compose up -d --build
```

La primera vez tarda unos minutos (compila el backend y los frontends). Cuando termine:

| Qué | Dirección |
|-----|-----------|
| Web de clientes | http://localhost:4201 |
| Panel administrativo | http://localhost:4200 |
| API Gateway | http://localhost:8080 |
| Eureka (servicios registrados) | http://localhost:8761 |
| MySQL | `localhost:3307` (usuario `root`, clave `root123`) |

Se cargan datos de demostración: 6 películas, funciones para los próximos 7 días y productos de dulcería.
La contraseña de todos los usuarios es **`cinema123`**:

| Usuario | Rol | Dónde entrar |
|---------|-----|--------------|
| `cliente1`, `cliente2` | Cliente | Web de clientes |
| `admin` | Administrador | Panel |
| `cajero1`, `cajero2` | Cajero | Panel |
| `portero1` | Portero | Panel (control de acceso) |

```bash
docker compose ps          # estado de cada contenedor
docker compose logs -f sale-service
docker compose down        # apagar (los datos quedan en el volumen)
docker compose down -v     # apagar y borrar la base de datos
```

Para cambiar claves o habilitar el correo de recuperación, copie `.env.example` como `.env` y edítelo
antes de levantar.

### Para desarrollar

**Requisitos:** Java 21, Maven, Node 22. La infraestructura puede seguir en Docker:

```bash
docker compose up -d mysql kafka eureka-server     # MySQL en el puerto 3307
cd backend && mvn install -DskipTests
#   cada servicio: mvn spring-boot:run (con DB_HOST=localhost y el puerto 3307 en la URL, o un MySQL local)
cd frontend/cinema-frontend && npm install && npm start                  # panel en :4200
cd frontend/cinema-client   && npm install && npx ng serve --port 4201  # web en :4201
```

Los frontends llaman a `/api` y `ng serve` lo reenvía al gateway (`proxy.conf.json`); en Docker lo hace nginx.

## Pruebas

```bash
cd backend && mvn verify
```

**Unitarias:** reglas de negocio y de seguridad: doble venta de asientos, compensación de ventas
fallidas, stock transaccional, expiración de reservas, control de acceso por fecha y pago, anulaciones,
roles en el registro, bloqueo del código de recuperación, validación del JWT y tokens revocados.

**De punta a punta** (con el sistema levantado en Docker):

```bash
./scripts/prueba-e2e.sh
```

Recorre el flujo real a través de nginx, gateway, microservicios, MySQL y Kafka: compra, intento de doble
reserva, pago, entrada a la sala, dulcería, venta en boletería y anulación, permisos, programación
automática, cancelación de una función con anulación automática de sus ventas, auditoría por Kafka,
reportes con procedimientos almacenados y cierre de sesión.

GitHub Actions corre ambas en cada push: compila los 11 módulos, construye los dos frontends, levanta el
sistema completo con Docker Compose y ejecuta la prueba de punta a punta.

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
  docker/            creación de bases y datos de demostración para Docker
scripts/             prueba de punta a punta
docker-compose.yml   el sistema completo
```

## Autor

**Kennyh Roussell Alban Alderete** · [LinkedIn](https://www.linkedin.com/in/kennyh-alban-alderete-5bbb0635b)
