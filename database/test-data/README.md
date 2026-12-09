# Datos de prueba — Cinema System

Scripts SQL con datos coherentes entre todos los microservicios,
listos para usar en la demo/exposición del 26 de junio.

## Orden de ejecución (IMPORTANTE)

Los scripts tienen prefijo numérico porque **deben ejecutarse en
ese orden exacto**, ya que cada uno depende de los IDs generados
por el anterior (usuarios → películas → funciones → boletos →
dulcería → ventas → accesos → auditoría):

1. `01-db_auth.sql` — 8 usuarios (admin, 2 cajeros, 2 porteros, 3 clientes)
2. `02-db_movie.sql` — 5 películas
3. `03-db_showing.sql` — 8 funciones distribuidas entre el 5 y el 18 de junio 2026
4. `04-db_ticket.sql` — 19 boletos vendidos (algunos ACTIVE, USED, CANCELLED)
5. `05-db_snack.sql` — 6 productos de dulcería + 6 órdenes (5 confirmadas, 1 pendiente/huérfana a propósito)
6. `06-db_sale.sql` — 17 ventas que consolidan los boletos y órdenes anteriores
7. `07-db_access.sql` — 6 registros de acceso (4 concedidos, 2 denegados)
8. `08-db_audit.sql` — 14 eventos de auditoría representativos

## Requisito previo

Cada microservicio debe haberse levantado **al menos una vez**
antes de correr su script, para que Hibernate (`ddl-auto=update`)
cree las tablas. Si las tablas no existen, el script falla.

## Cómo ejecutar

Desde MySQL Workbench, DBeaver, o `mysql` CLI, abre cada archivo
en el orden indicado y ejecútalo completo contra el motor MySQL
(no hace falta seleccionar la base de datos manualmente, cada
script empieza con su propio `USE`).

Por línea de comandos:
```bash
mysql -u root -p < 01-db_auth.sql
mysql -u root -p < 02-db_movie.sql
mysql -u root -p < 03-db_showing.sql
mysql -u root -p < 04-db_ticket.sql
mysql -u root -p < 05-db_snack.sql
mysql -u root -p < 06-db_sale.sql
mysql -u root -p < 07-db_access.sql
mysql -u root -p < 08-db_audit.sql
```

## Credenciales de prueba

Todos los usuarios comparten la misma contraseña: **`cinema123`**

| Usuario   | Rol      |
|-----------|----------|
| admin     | ADMIN    |
| cajero1   | CASHIER  |
| cajero2   | CASHIER  |
| portero1  | DOORMAN  |
| portero2  | DOORMAN  |
| cliente1  | CLIENT   |
| cliente2  | CLIENT   |
| cliente3  | CLIENT   |

## Qué puedes demostrar en la exposición con estos datos

- **Login con cada rol** y navegación según permisos
- **Reportes → Reporte por Período**: usa fechas entre `2026-06-01`
  y `2026-06-18` para ver resultados de los 12 procedimientos
  almacenados (ingresos totales, ranking de cajeros, ingresos
  diarios, top productos, ocupación de funciones, etc.)
- **Accesos**: el modal de "Validar Acceso" mostrará boletos
  `ACTIVE` disponibles; los registros ya validados aparecen en
  la tabla de abajo
- **Auditoría**: filtra por servicio, acción o usuario para ver
  el historial ya cargado
- **Dulcería**: la orden #5 (PENDING, de cliente1) sirve para
  mostrar el caso de una orden sin consolidar como venta
- **Cliente → Mi Perfil**: cliente1, cliente2 y cliente3 tienen
  historial real de compras con boletos y dulcería mezclados

## Nota sobre `available_seats`

`03-db_showing.sql` ajusta manualmente `available_seats` para
que coincida con los boletos vendidos en `04-db_ticket.sql`,
ya que en una carga masiva de datos de prueba no hay llamadas
Feign reales entre `ticket-service` y `showing-service` (eso
solo ocurre en el flujo normal de compra desde la aplicación).
