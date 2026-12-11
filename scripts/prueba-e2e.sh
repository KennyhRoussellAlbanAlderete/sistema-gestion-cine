#!/usr/bin/env bash
# Prueba de punta a punta contra el sistema levantado con Docker Compose.
# Recorre el flujo real a través de nginx -> api-gateway -> microservicios -> MySQL/Kafka:
# login, reserva, pago en línea (pasarela de prueba), devoluciones, doble reserva, validación en la puerta, dulcería, anulación,
# reglas de seguridad, auditoría por Kafka, reportes y cierre de sesión.
#   ./scripts/prueba-e2e.sh            (requiere curl y jq)
set -uo pipefail

WEB=${WEB:-http://localhost:4201}
PANEL=${PANEL:-http://localhost:4200}
API="$WEB/api"
export TZ=${TZ:-America/Lima}

fallos=0
ok()    { printf '  \033[32m✔\033[0m %s\n' "$1"; }
mal()   { printf '  \033[31m✘\033[0m %s\n' "$1"; fallos=$((fallos + 1)); }
paso()  { printf '\n\033[1m%s\033[0m\n' "$1"; }

# llamar METODO RUTA [TOKEN] [JSON]  -> deja el cuerpo en $CUERPO y el estado en $ESTADO
llamar() {
  local metodo=$1 ruta=$2 token=${3:-} json=${4:-}
  local args=(-s -o /tmp/e2e-cuerpo -w '%{http_code}' -X "$metodo" "$API$ruta" -H 'Content-Type: application/json')
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  [ -n "$json" ] && args+=(-d "$json")
  ESTADO=$(curl "${args[@]}" || echo 000)
  CUERPO=$(cat /tmp/e2e-cuerpo 2>/dev/null || true)
}
esperar_estado() { # descripcion esperado
  if [ "$ESTADO" = "$2" ]; then ok "$1"; else mal "$1 (HTTP $ESTADO, esperado $2): ${CUERPO:0:300}"; fi
}
login() { llamar POST /auth/login "" "{\"username\":\"$1\",\"password\":\"cinema123\"}"; }
# pagar TOKEN '[ids]' PEDIDO|null -> abre el pago y lo aprueba con la pasarela de prueba; deja $PAGO y $VENTA
pagar() {
  llamar POST /payments "$1" "{\"ticketIds\":$2,\"snackOrderId\":$3}"
  PAGO=$(jq -r .id <<<"$CUERPO" 2>/dev/null)
  llamar POST "/payments/$PAGO/simulador" "$1" '{"titular":"APRO","ultimos4":"6176","marca":"visa"}'
  VENTA=$(jq -r .saleId <<<"$CUERPO" 2>/dev/null)
}
# esperar_pago ID ESTADO -> espera hasta 30 s a que el pago llegue a ESTADO (lo mueve Kafka)
esperar_pago() {
  for i in $(seq 1 30); do
    llamar GET "/payments/$1" "$ADMIN"
    [ "$(jq -r .estado <<<"$CUERPO")" = "$2" ] && return 0
    sleep 1
  done
  return 1
}

paso "1. Esperando a que el sistema esté listo"
EUREKA=${EUREKA:-http://localhost:8761}
for i in $(seq 1 90); do
  apps=$(curl -s -H 'Accept: application/json' "$EUREKA/eureka/apps" | jq '.applications.application | length' 2>/dev/null || echo 0)
  [ "${apps:-0}" -ge 10 ] && break
  sleep 5
done
[ "${apps:-0}" -ge 10 ] && ok "Los 10 servicios están registrados en Eureka" || mal "Solo $apps servicios registrados en Eureka"
sleep 15   # margen para que cada servicio refresque su copia del registro
for i in $(seq 1 90); do
  login admin
  [ "$ESTADO" = 200 ] && break
  sleep 5
done
esperar_estado "El gateway enruta a auth-service y el admin inicia sesión" 200
ADMIN=$(jq -r .token <<<"$CUERPO")

for i in $(seq 1 60); do
  llamar GET /showings
  n=$(jq 'length' <<<"$CUERPO" 2>/dev/null || echo 0)
  [ "${n:-0}" -gt 0 ] && break
  sleep 5
done
[ "${n:-0}" -gt 0 ] && ok "Datos de demostración cargados ($n funciones)" || mal "No hay funciones cargadas"

login cajero1;  CAJERO=$(jq -r .token <<<"$CUERPO")
login portero1; PORTERO=$(jq -r .token <<<"$CUERPO")
login cliente1; CLIENTE=$(jq -r .token <<<"$CUERPO"); CLIENTE_ID=$(jq -r .userId <<<"$CUERPO")
login cliente2; CLIENTE2=$(jq -r .token <<<"$CUERPO"); CLIENTE2_ID=$(jq -r .userId <<<"$CUERPO")
[ "$CLIENTE" != null ] && ok "Inician sesión cajero, portero y clientes" || mal "Falló el login de usuarios de prueba"

paso "2. Compra de un boleto (cliente)"
HOY=$(date +%F); AHORA=$(date +%H:%M:%S)
# El admin programa una función para hoy a las 23:59 (prueba también la creación desde el panel)
# y así la validación en la puerta se puede probar a cualquier hora del día.
ES_HOY=0
if [[ "$AHORA" < "23:55:00" ]]; then
  llamar POST /showings "$ADMIN" "{\"movieId\":1,\"movieTitle\":\"Horizonte Rojo\",\"room\":\"Sala E2E\",\"showDate\":\"$HOY\",\"showTime\":\"23:59:00\",\"capacity\":80,\"availableSeats\":80,\"price\":18.50,\"status\":\"SCHEDULED\"}"
  esperar_estado "El admin programa una función para hoy" 200
  [ "$ESTADO" = 200 ] && { FUNCION=$CUERPO; ES_HOY=1; }
fi
if [ "$ES_HOY" = 0 ]; then
  llamar GET /showings
  FUNCION=$(jq -c --arg hoy "$HOY" '[.[] | select(.status=="SCHEDULED" and .showDate>$hoy)] | sort_by(.showDate, .showTime) | first' <<<"$CUERPO")
fi
FID=$(jq -r .id <<<"$FUNCION"); PRECIO=$(jq -r .price <<<"$FUNCION"); LIBRES=$(jq -r .availableSeats <<<"$FUNCION")
echo "  Función $FID: $(jq -r '.movieTitle + ", " + .showDate + " " + .showTime' <<<"$FUNCION")"

llamar POST /tickets "$CLIENTE" "{\"showingId\":$FID,\"seat\":\"E5\"}"
esperar_estado "Reserva el asiento E5" 200
T1=$(jq -r .id <<<"$CUERPO")
[ "$(jq -r .status <<<"$CUERPO")" = RESERVED ] && ok "El boleto queda RESERVED hasta pagar" || mal "Estado inesperado: $CUERPO"

llamar POST /tickets "$CLIENTE2" "{\"showingId\":$FID,\"seat\":\"E5\"}"
esperar_estado "Otro cliente no puede reservar el mismo asiento" 409

llamar GET "/tickets/showing/$FID/seats"
jq -e 'index("E5") != null' <<<"$CUERPO" >/dev/null && ok "El mapa público muestra E5 ocupado" || mal "E5 no aparece ocupado: $CUERPO"

llamar POST /sales "$CLIENTE" "{\"ticketIds\":[$T1]}"
esperar_estado "Un cliente no registra ventas sin pagar en línea" 403
llamar GET /payments/proveedor
[ "$(jq -r .proveedor <<<"$CUERPO")" = SIMULADO ] && ok "Pasarela activa: la de prueba" || mal "Proveedor: HTTP $ESTADO $CUERPO"
llamar POST /payments "$CLIENTE" "{\"ticketIds\":[$T1]}"
esperar_estado "Abre el pago de su reserva" 200
PAGO1=$(jq -r .id <<<"$CUERPO")
awk -v a="$(jq -r .monto <<<"$CUERPO")" -v b="$PRECIO" 'BEGIN{exit !(a+0==b+0)}' && ok "El monto (S/ $PRECIO) lo calcula el servidor" || mal "Monto incorrecto: $CUERPO"
llamar POST /payments "$CLIENTE" "{\"ticketIds\":[$T1]}"
[ "$(jq -r .id <<<"$CUERPO")" = "$PAGO1" ] && ok "Si recarga la página retoma el mismo pago" || mal "Abrió otro pago: $CUERPO"
llamar GET "/payments/$PAGO1" "$CLIENTE2"
esperar_estado "Otro cliente no ve ese pago" 403
llamar POST "/payments/$PAGO1/simulador" "$CLIENTE" '{"titular":"FUND","ultimos4":"6176","marca":"visa"}'
[ "$(jq -r .estado <<<"$CUERPO")" = PENDIENTE ] && [ "$(jq -r .detalle <<<"$CUERPO")" = "Fondos insuficientes" ] \
  && ok "Una tarjeta sin fondos se rechaza y el pago sigue abierto" || mal "Rechazo: HTTP $ESTADO $CUERPO"
llamar POST "/payments/$PAGO1/simulador" "$CLIENTE" '{"titular":"APRO","ultimos4":"6176","marca":"visa"}'
VENTA1=$(jq -r .saleId <<<"$CUERPO")
[ "$(jq -r .estado <<<"$CUERPO")" = APROBADO ] && [ "$VENTA1" != null ] \
  && ok "Con otra tarjeta se aprueba y se emite la venta $VENTA1" || mal "Pago: HTTP $ESTADO $CUERPO"
llamar POST "/payments/$PAGO1/simulador" "$CLIENTE" '{"titular":"APRO","ultimos4":"6176","marca":"visa"}'
esperar_estado "Un pago aprobado no se cobra dos veces" 409
llamar GET "/sales/$VENTA1" "$CLIENTE"
[ "$(jq -r .status <<<"$CUERPO")" = COMPLETED ] && ok "Venta COMPLETED" || mal "Venta: $CUERPO"
[ "$(jq -r .cashierName <<<"$CUERPO")" = "Venta web" ] && [ "$(jq -r .medioPago <<<"$CUERPO")" = "Pasarela de prueba" ] \
  && [ "$(jq -r .pagoId <<<"$CUERPO")" = "$PAGO1" ] && ok "La venta queda como venta web, ligada a su pago" || mal "Canal y pago: $CUERPO"

llamar GET "/tickets/$T1" "$ADMIN"
[ "$(jq -r .status <<<"$CUERPO")" = ACTIVE ] && ok "El boleto pasa a ACTIVE" || mal "Boleto: $CUERPO"
llamar GET "/showings/$FID"
[ "$(jq -r .availableSeats <<<"$CUERPO")" = "$((LIBRES - 1))" ] && ok "La función descuenta el asiento ($((LIBRES - 1)) libres)" || mal "Asientos: $CUERPO"

paso "3. Entrada a la sala (portero)"
if [ "$ES_HOY" = 1 ]; then
  llamar POST /access/validate "$PORTERO" "{\"ticketId\":$T1}"
  [ "$(jq -r .status <<<"$CUERPO")" = GRANTED ] && ok "Acceso permitido" || mal "Validación: HTTP $ESTADO $CUERPO"
  llamar POST /access/validate "$PORTERO" "{\"ticketId\":$T1}"
  [ "$(jq -r .status <<<"$CUERPO")" = DENIED ] && ok "El mismo boleto no entra dos veces: $(jq -r .denialReason <<<"$CUERPO")" || mal "Segunda validación: $CUERPO"
else
  echo "  (no quedan funciones hoy: se omite la validación en la puerta)"
fi
llamar POST /access/validate "$PORTERO" '{"ticketId":999999}'
esperar_estado "Boleto inexistente responde 404" 404

paso "4. Dulcería"
llamar POST /snack-orders "$CLIENTE" '{"items":[{"productId":1,"quantity":2}]}'
esperar_estado "Crea un pedido" 200
PEDIDO=$(jq -r .id <<<"$CUERPO")
pagar "$CLIENTE" '[]' "$PEDIDO"; PAGO_DULCERIA=$PAGO; VENTA_DULCERIA=$VENTA
[ "$VENTA" != null ] && [ -n "$VENTA" ] && ok "Paga el pedido en línea (venta $VENTA)" || mal "Pago del pedido: HTTP $ESTADO $CUERPO"
llamar GET "/snack-orders/$PEDIDO" "$ADMIN"
[ "$(jq -r .status <<<"$CUERPO")" = CONFIRMED ] && ok "El pedido queda CONFIRMED" || mal "Pedido: $CUERPO"
llamar PUT "/snack-orders/$PEDIDO/confirm" "$CAJERO"
esperar_estado "Nadie confirma pedidos sin pasar por una venta" 403

paso "5. Venta en boletería y anulación (cajero)"
llamar POST /tickets "$CAJERO" "{\"showingId\":$FID,\"userId\":$CLIENTE2_ID,\"username\":\"cliente2\",\"seat\":\"E6\"}"
esperar_estado "El cajero reserva para cliente2" 200
T2=$(jq -r .id <<<"$CUERPO")
llamar POST /sales "$CAJERO" "{\"userId\":$CLIENTE2_ID,\"username\":\"cliente2\",\"ticketIds\":[$T2]}"
esperar_estado "El cajero cobra" 200
VENTA2=$(jq -r .id <<<"$CUERPO")
[ "$(jq -r .cashierName <<<"$CUERPO")" = cajero1 ] && ok "El cajero de la venta sale del token" || mal "Cajero: $CUERPO"
llamar PUT "/tickets/$T2/cancel" "$CAJERO"
esperar_estado "Un boleto pagado no se cancela suelto" 409
llamar PUT "/sales/$VENTA2/cancel" "$CAJERO"
esperar_estado "Anula la venta" 200
llamar GET "/tickets/$T2" "$ADMIN"
[ "$(jq -r .status <<<"$CUERPO")" = CANCELLED ] && ok "Anular la venta cancela su boleto" || mal "Boleto anulado: $CUERPO"
llamar GET "/tickets/showing/$FID/seats"
jq -e 'index("E6") == null' <<<"$CUERPO" >/dev/null && ok "E6 vuelve a estar libre" || mal "E6 sigue ocupado: $CUERPO"

llamar PUT "/sales/$VENTA_DULCERIA/cancel" "$CAJERO"
esperar_estado "El cajero anula una venta pagada en línea" 200
esperar_pago "$PAGO_DULCERIA" REEMBOLSADO && ok "payment-service devuelve ese pago (Kafka venta-anulada)" || mal "Devolución: $CUERPO"

llamar POST /tickets "$CLIENTE2" "{\"showingId\":$FID,\"seat\":\"E7\"}"; T6=$(jq -r .id <<<"$CUERPO")
llamar POST /payments "$CLIENTE2" "{\"ticketIds\":[$T6]}"; PAGO6=$(jq -r .id <<<"$CUERPO")
llamar PUT "/payments/$PAGO6/cancel" "$CLIENTE2"
[ "$(jq -r .estado <<<"$CUERPO")" = CANCELADO ] && ok "El cliente desiste del pago" || mal "Cancelar pago: HTTP $ESTADO $CUERPO"
llamar GET "/tickets/$T6" "$ADMIN"
[ "$(jq -r .status <<<"$CUERPO")" = CANCELLED ] && ok "Desistir libera su asiento" || mal "Boleto del pago cancelado: $CUERPO"

llamar GET /payments "$ADMIN"
[ "$(jq 'length' <<<"$CUERPO" 2>/dev/null)" -ge 3 ] 2>/dev/null && ok "El admin ve los pagos en línea" || mal "Listado de pagos: HTTP $ESTADO"
llamar GET /payments "$CLIENTE"
esperar_estado "Un cliente no ve los pagos de todos" 403

paso "6. Seguridad"
llamar GET /tickets "$CLIENTE"
esperar_estado "Un cliente no lista boletos ajenos" 403
llamar GET "/sales/user/$CLIENTE2_ID" "$CLIENTE"
esperar_estado "Un cliente no ve compras de otro cliente" 403
ESTADO=$(curl -s -o /dev/null -w '%{http_code}' -X PUT "$API/tickets/$T1/activate" \
  -H "Authorization: Bearer $CLIENTE" -H 'X-Internal-Key: clave-interna-solo-desarrollo')
[ "$ESTADO" = 403 ] && ok "El gateway descarta la clave interna enviada desde afuera" || mal "Clave interna aceptada desde afuera (HTTP $ESTADO)"
llamar GET /audit
esperar_estado "La auditoría exige sesión" 401

paso "7. Programación automática"
llamar GET /showings/programaciones "$ADMIN"
[ "$(jq 'length' <<<"$CUERPO" 2>/dev/null)" -ge 12 ] 2>/dev/null && ok "La demo trae $(jq 'length' <<<"$CUERPO") programaciones" || mal "Programaciones: HTTP $ESTADO $CUERPO"
llamar GET /showings/programaciones "$CLIENTE"
esperar_estado "Un cliente no ve la programación" 403
PLANTILLA="{\"movieId\":3,\"movieTitle\":\"Planeta Silencioso\",\"room\":\"Sala E2E 2\",\"dias\":[1,2,3,4,5,6,7],\"showTime\":\"21:45:00\",\"price\":20,\"capacity\":60,\"desde\":\"$HOY\",\"activa\":true}"
llamar POST /showings/programaciones "$ADMIN" "$PLANTILLA"
esperar_estado "El admin crea una programación diaria" 200
llamar POST /showings/programaciones "$ADMIN" "$PLANTILLA"
esperar_estado "No se pueden programar dos películas en la misma sala y hora" 409
llamar POST /showings/programaciones/generar "$ADMIN"
CREADAS=$(jq -r .creadas <<<"$CUERPO")
[ "${CREADAS:-0}" -ge 6 ] 2>/dev/null && ok "Se generaron $CREADAS funciones de los próximos 7 días" || mal "Generación: HTTP $ESTADO $CUERPO"
llamar POST /showings/programaciones/generar "$ADMIN"
[ "$(jq -r .creadas <<<"$CUERPO")" = 0 ] && ok "Generar otra vez no duplica funciones" || mal "Duplicó funciones: $CUERPO"

paso "8. Cancelación de una función"
MANANA=$(date -d tomorrow +%F)
llamar GET /showings
FID2=$(jq -r --arg d "$MANANA" '[.[] | select(.room=="Sala E2E 2" and .showDate==$d)] | first | .id' <<<"$CUERPO")
llamar POST /tickets "$CLIENTE" "{\"showingId\":$FID2,\"seat\":\"F9\"}"; T4=$(jq -r .id <<<"$CUERPO")
llamar POST /snack-orders "$CLIENTE" '{"items":[{"productId":4,"quantity":2}]}'; PEDIDO2=$(jq -r .id <<<"$CUERPO")
pagar "$CLIENTE" "[$T4]" "$PEDIDO2"; VENTA3=$VENTA; PAGO3=$PAGO
[ -n "$VENTA3" ] && [ "$VENTA3" != null ] && ok "Un cliente compra y paga boleto y dulcería para mañana" || mal "Compra para mañana: HTTP $ESTADO $CUERPO"
llamar POST /tickets "$CLIENTE2" "{\"showingId\":$FID2,\"seat\":\"F10\"}"; T5=$(jq -r .id <<<"$CUERPO")
esperar_estado "Otro cliente deja una reserva sin pagar" 200
llamar PUT "/showings/$FID2/cancel" "$ADMIN"
[ "$(jq -r .status <<<"$CUERPO")" = CANCELLED ] && ok "El admin cancela la función" || mal "Cancelar función: HTTP $ESTADO $CUERPO"
for i in $(seq 1 30); do
  llamar GET "/sales/$VENTA3" "$ADMIN"
  [ "$(jq -r .status <<<"$CUERPO")" = CANCELLED ] && break
  sleep 1
done
[ "$(jq -r .status <<<"$CUERPO")" = CANCELLED ] && [ "$(jq -r .motivoAnulacion <<<"$CUERPO")" = "Función cancelada" ] \
  && ok "sale-service anuló la venta por Kafka (motivo: Función cancelada)" || mal "Venta de la función cancelada: $CUERPO"
llamar GET "/tickets/$T4" "$ADMIN"
[ "$(jq -r .status <<<"$CUERPO")" = CANCELLED ] && [ "$(jq -r .motivoCancelacion <<<"$CUERPO")" = "Función cancelada" ] \
  && ok "El boleto queda cancelado con el motivo para el cliente" || mal "Boleto pagado: $CUERPO"
llamar GET "/tickets/$T5" "$ADMIN"
[ "$(jq -r .status <<<"$CUERPO")" = CANCELLED ] && ok "La reserva sin pagar también se cancela" || mal "Reserva: $CUERPO"
llamar GET "/snack-orders/$PEDIDO2" "$ADMIN"
[ "$(jq -r .status <<<"$CUERPO")" = CANCELLED ] && ok "El pedido de dulcería de esa compra se anula" || mal "Pedido: $CUERPO"
esperar_pago "$PAGO3" REEMBOLSADO && [ "$(jq -r .motivoReembolso <<<"$CUERPO")" = "Función cancelada" ] \
  && ok "Y se devuelve el pago del cliente" || mal "Devolución por función cancelada: $CUERPO"
llamar POST /tickets "$CLIENTE" "{\"showingId\":$FID2,\"seat\":\"A1\"}"
esperar_estado "Ya no se venden boletos para la función cancelada" 409
llamar POST /showings/programaciones/generar "$ADMIN"
[ "$(jq -r .creadas <<<"$CUERPO")" = 0 ] && ok "La programación no vuelve a crear la función cancelada" || mal "Recreó la función: $CUERPO"

paso "9. Kafka, reportes y cierre de sesión"
for i in $(seq 1 30); do
  llamar GET /audit "$ADMIN"
  n=$(jq 'length' <<<"$CUERPO" 2>/dev/null || echo 0)
  [ "${n:-0}" -gt 0 ] && break
  sleep 2
done
[ "${n:-0}" -gt 0 ] && ok "audit-service recibió $n eventos por Kafka" || mal "La auditoría no recibió eventos"
llamar GET "/sales/reports/periodo?desde=$HOY&hasta=$HOY" "$ADMIN"
esperar_estado "Reporte por período (procedimiento almacenado)" 200
llamar POST /auth/logout "$CLIENTE2"
esperar_estado "Cierra sesión" 200
for i in $(seq 1 15); do
  llamar GET "/sales/user/$CLIENTE2_ID" "$CLIENTE2"
  [ "$ESTADO" = 401 ] && break
  sleep 1
done
esperar_estado "El token cerrado deja de servir en el gateway" 401

paso "10. Frontends"
for url in "$WEB/" "$WEB/movie/1" "$PANEL/" "$PANEL/dashboard"; do
  ESTADO=$(curl -s -o /tmp/e2e-html -w '%{http_code}' "$url")
  [ "$ESTADO" = 200 ] && grep -q '<app-root' /tmp/e2e-html && ok "$url" || mal "$url (HTTP $ESTADO)"
done
ESTADO=$(curl -s -o /dev/null -w '%{http_code}' "$PANEL/api/movies")
[ "$ESTADO" = 200 ] && ok "El panel también llega a la API por nginx" || mal "Panel /api (HTTP $ESTADO)"

echo
if [ "$fallos" -eq 0 ]; then printf '\033[32mTodo el flujo funciona.\033[0m\n'; else printf '\033[31m%d comprobaciones fallaron.\033[0m\n' "$fallos"; fi
exit "$fallos"
