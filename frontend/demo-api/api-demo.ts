/**
 * API de demostración para GitHub Pages.
 *
 * Reproduce en el navegador las reglas de negocio de los microservicios (reservas, pagos con la
 * pasarela de prueba, ventas, anulaciones con devolución, programación automática, control de
 * acceso, reportes y auditoría) para que los dos frontends se puedan probar sin el backend.
 * Los datos viven en localStorage y los comparten la web de clientes y el panel, así que una
 * compra hecha en la web aparece en el panel.
 *
 * No se usa en el sistema real: solo entra en el build "demo" de cada frontend.
 */

export interface RespuestaDemo {
  status: number;
  body: unknown;
}

type Rol = 'ADMIN' | 'CASHIER' | 'DOORMAN' | 'CLIENT';

interface Usuario { id: number; username: string; email: string; role: Rol; enabled: boolean; }
interface Pelicula { id: number; title: string; genre: string; duration: number; description: string; status: string; imageUrl: string | null; }
interface Funcion { id: number; movieId: number; movieTitle: string; room: string; showDate: string; showTime: string; capacity: number; availableSeats: number; price: number; status: string; }
interface Programacion { id: number; movieId: number; movieTitle: string; room: string; dias: number[]; showTime: string; price: number; capacity: number; desde: string; hasta: string | null; activa: boolean; }
interface Boleto { id: number; showingId: number; movieTitle: string; room: string; showDate: string; showTime: string; userId: number; username: string; seat: string; price: number; status: string; createdAt: string; motivoCancelacion: string | null; }
interface Producto { id: number; name: string; description: string; price: number; stock: number; category: string; status: string; imageUrl: string | null; }
interface ItemPedido { id: number; snackProductId: number; productName: string; quantity: number; unitPrice: number; subtotal: number; }
interface Pedido { id: number; userId: number; username: string; items: ItemPedido[]; total: number; status: string; createdAt: string; }
interface Venta { id: number; userId: number; username: string; cashierId: number; cashierName: string; ticketIds: number[]; snackOrderId: number | null; ticketsTotal: number; snacksTotal: number; total: number; status: string; createdAt: string; motivoAnulacion: string | null; medioPago: string | null; pagoId: number | null; }
interface Acceso { id: number; ticketId: number; movieTitle: string; room: string; seat: string; username: string; validatedBy: string; validatedAt: string; status: string; denialReason: string | null; }
interface Auditoria { id: number; service: string; entity: string; entityId: string; action: string; performedBy: string; details: string; occurredAt: string; recordedAt: string; }
interface Concepto { titulo: string; cantidad: number; precioUnitario: number; }
interface Pago {
  id: number; userId: number; username: string; ticketIds: number[]; snackOrderId: number | null; monto: number; moneda: string;
  descripcion: string; estado: string; proveedor: string; preferenciaId: string; urlPago: string | null; pagoExternoId: string | null;
  metodo: string | null; detalle: string | null; intentosRechazados: number; ultimoRechazoId: string | null; saleId: number | null;
  reembolsoId: string | null; motivoReembolso: string | null; creadoEn: string; actualizadoEn: string; venceEn: string;
  pagadoEn: string | null; reembolsadoEn: string | null; conceptos: Concepto[];
}

interface Estado {
  version: number;
  seq: Record<string, number>;
  users: Usuario[];
  movies: Pelicula[];
  showings: Funcion[];
  programaciones: Programacion[];
  tickets: Boleto[];
  products: Producto[];
  orders: Pedido[];
  sales: Venta[];
  access: Acceso[];
  audit: Auditoria[];
  pagos: Pago[];
}

interface Sesion { id: number; username: string; role: Rol; }

const CLAVE = 'cinesystem-demo';
const VERSION = 1;
const CLAVE_DEMO = 'cinema123';
const FILAS = ['A', 'B', 'C', 'D', 'E', 'F', 'G', 'H'];
const MINUTOS_RESERVA = 15;
const MINUTOS_PAGO = 12;
const MEDIO_PRUEBA = 'Pasarela de prueba';

// ─── Errores con código HTTP ──────────────────────────────────

class ErrorHttp extends Error {
  constructor(public status: number, mensaje: string) {
    super(mensaje);
  }
}
const noEncontrado = (m: string) => new ErrorHttp(404, m);
const conflicto = (m: string) => new ErrorHttp(409, m);
const regla = (m: string) => new ErrorHttp(400, m);
const prohibido = () => new ErrorHttp(403, 'No tiene permiso para realizar esta operación');

// ─── Fechas en hora local (como LocalDateTime del backend) ─────

const dos = (n: number) => String(n).padStart(2, '0');
const fecha = (d: Date) => `${d.getFullYear()}-${dos(d.getMonth() + 1)}-${dos(d.getDate())}`;
const fechaHora = (d: Date) => `${fecha(d)}T${dos(d.getHours())}:${dos(d.getMinutes())}:${dos(d.getSeconds())}`;
const ahora = () => new Date();
const masDias = (d: Date, n: number) => { const r = new Date(d); r.setDate(r.getDate() + n); return r; };
const masMinutos = (d: Date, n: number) => new Date(d.getTime() + n * 60000);
const inicioDe = (f: Funcion) => new Date(`${f.showDate}T${f.showTime}`);
const diaSemana = (iso: string) => { const d = new Date(`${iso}T12:00:00`).getDay(); return d === 0 ? 7 : d; };
const redondear = (n: number) => Math.round(n * 100) / 100;

// ─── Datos iniciales ──────────────────────────────────────────

/** Generador pseudoaleatorio con semilla: la demo arranca siempre con los mismos datos. */
function azar(semilla: number) {
  let s = semilla >>> 0;
  return () => {
    s = (s + 0x6D2B79F5) >>> 0;
    let t = s;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function siguiente(e: Estado, tabla: string): number {
  e.seq[tabla] = (e.seq[tabla] ?? 0) + 1;
  return e.seq[tabla];
}

function semilla(): Estado {
  const e: Estado = {
    version: VERSION, seq: {}, users: [], movies: [], showings: [], programaciones: [], tickets: [],
    products: [], orders: [], sales: [], access: [], audit: [], pagos: []
  };
  const usuarios: [string, Rol][] = [
    ['admin', 'ADMIN'], ['cajero1', 'CASHIER'], ['cajero2', 'CASHIER'], ['portero1', 'DOORMAN'],
    ['cliente1', 'CLIENT'], ['cliente2', 'CLIENT'], ['cliente3', 'CLIENT']
  ];
  for (const [username, role] of usuarios) {
    e.users.push({ id: siguiente(e, 'users'), username, role, enabled: true,
      email: role === 'CLIENT' ? `${username}@correo.pe` : `${username}@cinesystem.pe` });
  }
  const peliculas: [string, string, number, string][] = [
    ['Horizonte Rojo', 'Acción', 128, 'Una piloto de rescate tiene doce horas para cruzar una frontera en llamas y sacar a su hermano de una mina cercada.'],
    ['La Última Estación', 'Drama', 112, 'Un jefe de estación de tren a punto de jubilarse recibe, cada noche, a un pasajero que dice venir de su propio pasado.'],
    ['Planeta Silencioso', 'Ciencia Ficción', 141, 'La tripulación de una sonda descubre un mundo donde el sonido no existe y la única forma de hablar es la luz.'],
    ['Risas en Barranco', 'Comedia', 98, 'Tres amigos heredan una peña criolla en quiebra y tienen un fin de semana para convertirla en el local de moda.'],
    ['El Faro', 'Suspenso', 105, 'Un técnico llega a reparar un faro abandonado en la costa sur y encuentra un diario con su propia letra.'],
    ['Aventura en los Andes', 'Animación', 94, 'Una alpaca curiosa y un cóndor con miedo a las alturas emprenden un viaje para devolver el agua a su pueblo.']
  ];
  for (const [title, genre, duration, description] of peliculas) {
    e.movies.push({ id: siguiente(e, 'movies'), title, genre, duration, description, status: 'ACTIVE', imageUrl: null });
  }
  const productos: [string, string, number, string][] = [
    ['Canchita grande', 'Canchita salada recién hecha, balde de 170 g', 16, 'COMIDA'],
    ['Canchita mediana', 'Canchita salada, 110 g', 12, 'COMIDA'],
    ['Nachos con queso', 'Nachos con salsa de queso cheddar', 14, 'COMIDA'],
    ['Gaseosa 500 ml', 'Gaseosa helada a elección', 7, 'BEBIDA'],
    ['Agua sin gas', 'Botella de 625 ml', 4.5, 'BEBIDA'],
    ['Chocolate con maní', 'Barra de 45 g', 6.5, 'DULCE'],
    ['Combo pareja', '1 canchita grande y 2 gaseosas de 500 ml', 34, 'COMBO']
  ];
  for (const [name, description, price, category] of productos) {
    e.products.push({ id: siguiente(e, 'products'), name, description, price, stock: 300, category, status: 'ACTIVE', imageUrl: null });
  }
  const plantillas: [number, string, number[], string, number][] = [
    [1, 'Sala 1', [1, 2, 3, 4, 5, 6, 7], '15:30:00', 18.5], [2, 'Sala 1', [1, 2, 3, 4, 5, 6, 7], '18:00:00', 18.5],
    [1, 'Sala 1', [1, 2, 3, 4, 5, 6, 7], '20:30:00', 18.5], [5, 'Sala 1', [5, 6], '23:15:00', 16],
    [3, 'Sala 2', [1, 2, 3, 4, 5, 6, 7], '15:30:00', 18.5], [4, 'Sala 2', [1, 2, 3, 4, 5, 6, 7], '18:00:00', 18.5],
    [3, 'Sala 2', [1, 2, 3, 4, 5, 6, 7], '20:30:00', 18.5], [6, 'Sala 3', [6, 7], '15:30:00', 15],
    [6, 'Sala 3', [1, 2, 3, 4, 5, 6, 7], '18:00:00', 15], [4, 'Sala 3', [1, 2, 3, 4, 5, 6, 7], '20:30:00', 18.5],
    [5, 'Sala VIP', [1, 2, 3, 4, 5, 6, 7], '18:00:00', 28], [2, 'Sala VIP', [1, 2, 3, 4, 5, 6, 7], '20:30:00', 28]
  ];
  const hoy = ahora();
  const desde = fecha(masDias(hoy, -14));
  for (const [movieId, room, dias, showTime, price] of plantillas) {
    e.programaciones.push({ id: siguiente(e, 'programaciones'), movieId, movieTitle: e.movies[movieId - 1].title,
      room, dias, showTime, price, capacity: 80, desde, hasta: null, activa: true });
  }

  // Dos semanas de historia (funciones pasadas con ventas, accesos y pagos web) y los próximos 7 días
  generarFunciones(e, -14, 7, false);
  const r = azar(20261210);
  const clientes = e.users.filter(u => u.role === 'CLIENT');
  const cajeros = e.users.filter(u => u.role === 'CASHIER');
  const portero = e.users.find(u => u.role === 'DOORMAN')!;
  for (const f of [...e.showings].sort((a, b) => inicioDe(a).getTime() - inicioDe(b).getTime())) {
    const inicio = inicioDe(f);
    const pasada = inicio < hoy;
    const finDeSemana = diaSemana(f.showDate) >= 5;
    const base = (f.room === 'Sala VIP' ? 3 : 5) + (finDeSemana ? 5 : 0) + (f.showTime >= '20:00' ? 3 : 0);
    const dias = (inicio.getTime() - hoy.getTime()) / 86400000;
    const factor = pasada ? 1 : Math.max(0.15, 1 - dias / 7);   // las futuras aún se están vendiendo
    let ventas = Math.round(base * factor * (0.4 + r() * 0.9));
    const libres = asientosDe(f).filter(() => true);
    while (ventas-- > 0 && libres.length > 0) {
      const cliente = clientes[Math.floor(r() * clientes.length)];
      const web = r() < 0.38;
      const cajero = cajeros[Math.floor(r() * cajeros.length)];
      const momento = masMinutos(inicio, -Math.floor(30 + r() * 60 * 24 * 3));
      if (momento > hoy) continue;
      const soloDulceria = r() < 0.08;
      const cuantos = soloDulceria ? 0 : Math.min(libres.length, 1 + Math.floor(r() * 3));
      const ids: number[] = [];
      for (let i = 0; i < cuantos; i++) {
        const seat = libres.splice(Math.floor(r() * libres.length), 1)[0];
        const usado = pasada && r() < 0.86;
        const b: Boleto = { id: siguiente(e, 'tickets'), showingId: f.id, movieTitle: f.movieTitle, room: f.room,
          showDate: f.showDate, showTime: f.showTime, userId: cliente.id, username: cliente.username, seat,
          price: f.price, status: usado ? 'USED' : 'ACTIVE', createdAt: fechaHora(momento), motivoCancelacion: null };
        e.tickets.push(b);
        f.availableSeats--;
        ids.push(b.id);
        if (usado) {
          e.access.push({ id: siguiente(e, 'access'), ticketId: b.id, movieTitle: b.movieTitle, room: b.room, seat,
            username: b.username, validatedBy: portero.username, validatedAt: fechaHora(masMinutos(inicio, -Math.floor(r() * 25))),
            status: 'GRANTED', denialReason: null });
          if (r() < 0.04) {   // alguien intenta entrar otra vez con el mismo boleto
            e.access.push({ id: siguiente(e, 'access'), ticketId: b.id, movieTitle: b.movieTitle, room: b.room, seat,
              username: b.username, validatedBy: portero.username, validatedAt: fechaHora(masMinutos(inicio, 5)),
              status: 'DENIED', denialReason: 'El boleto ya fue utilizado anteriormente' });
          }
        }
      }
      let pedido: Pedido | null = null;
      if (soloDulceria || r() < 0.5) {
        const items: ItemPedido[] = [];
        const elegidos = new Set<number>();
        for (let i = 0; i < 1 + Math.floor(r() * 2); i++) {
          const p = e.products[Math.floor(r() * e.products.length)];
          if (elegidos.has(p.id)) continue;
          elegidos.add(p.id);
          const q = 1 + Math.floor(r() * 2);
          items.push({ id: siguiente(e, 'items'), snackProductId: p.id, productName: p.name, quantity: q, unitPrice: p.price, subtotal: redondear(p.price * q) });
        }
        pedido = { id: siguiente(e, 'orders'), userId: cliente.id, username: cliente.username, items,
          total: redondear(items.reduce((s, i) => s + i.subtotal, 0)), status: 'CONFIRMED', createdAt: fechaHora(momento) };
        e.orders.push(pedido);
      }
      const ticketsTotal = redondear(ids.length * f.price);
      const snacksTotal = pedido ? pedido.total : 0;
      const venta: Venta = { id: siguiente(e, 'sales'), userId: cliente.id, username: cliente.username,
        cashierId: web ? cliente.id : cajero.id, cashierName: web ? 'Venta web' : cajero.username, ticketIds: ids,
        snackOrderId: pedido?.id ?? null, ticketsTotal, snacksTotal, total: redondear(ticketsTotal + snacksTotal),
        status: 'COMPLETED', createdAt: fechaHora(momento), motivoAnulacion: null, medioPago: web ? MEDIO_PRUEBA : 'Caja', pagoId: null };
      e.sales.push(venta);
      if (web) {
        const rechazos = r() < 0.2 ? 1 : 0;
        const p = nuevoPago(e, cliente, ids, pedido?.id ?? null, venta.total, conceptosDe(e, ids, pedido), momento);
        Object.assign(p, { estado: 'APROBADO', saleId: venta.id, metodo: r() < 0.7 ? 'visa •••• 6176' : 'master •••• 0604',
          pagoExternoId: 'SIM-' + (1000000000 + Math.floor(r() * 8999999999)), detalle: 'Pago aprobado',
          intentosRechazados: rechazos, pagadoEn: fechaHora(momento), actualizadoEn: fechaHora(momento) });
        venta.pagoId = p.id;
      }
    }
  }
  // Algunas ventas de boletería anuladas, para que los reportes tengan ese caso
  for (const v of e.sales.filter(v => v.medioPago === 'Caja' && v.status === 'COMPLETED').slice(5, 60).filter((_, i) => i % 9 === 0)) {
    v.status = 'CANCELLED';
    for (const id of v.ticketIds) {
      const b = e.tickets.find(t => t.id === id)!;
      if (b.status !== 'USED') { b.status = 'CANCELLED'; e.showings.find(f => f.id === b.showingId)!.availableSeats++; }
    }
  }
  // Stock actual (el de la historia ya se repuso); uno bajo para que el reporte lo marque
  e.products.forEach((p, i) => p.stock = [180, 140, 22, 260, 210, 95, 60][i] ?? 100);
  finalizarPasadas(e);
  // Auditoría de los últimos movimientos, como la habría recibido audit-service por Kafka
  const eventos: Omit<Auditoria, 'id'>[] = [];
  for (const v of e.sales.slice(-160)) {
    const quien = v.pagoId ? v.username : v.cashierName;
    eventos.push({ service: 'sale-service', entity: 'Sale', entityId: String(v.id), action: 'CREATE', performedBy: quien,
      details: (v.pagoId ? `Venta web de ${v.username} pagada con ${MEDIO_PRUEBA} (pago #${v.pagoId})` : `Venta registrada por ${v.cashierName} para ${v.username}`)
        + ` - total S/${v.total.toFixed(2)}`, occurredAt: v.createdAt, recordedAt: v.createdAt });
    if (v.status === 'CANCELLED') {
      eventos.push({ service: 'sale-service', entity: 'Sale', entityId: String(v.id), action: 'UPDATE', performedBy: v.cashierName,
        details: `Venta anulada - total S/${v.total.toFixed(2)}`, occurredAt: v.createdAt, recordedAt: v.createdAt });
    }
  }
  for (const a of e.access.slice(-80)) {
    eventos.push({ service: 'access-service', entity: 'AccessLog', entityId: String(a.id), action: 'CREATE', performedBy: a.validatedBy,
      details: `Validación de boleto ${a.ticketId} -> ${a.status}`, occurredAt: a.validatedAt, recordedAt: a.validatedAt });
  }
  eventos.sort((a, b) => a.occurredAt.localeCompare(b.occurredAt)).forEach(x => e.audit.push({ id: siguiente(e, 'audit'), ...x }));
  auditar(e, 'showing-service', 'Programacion', '-', 'UPDATE', 'sistema', 'Programación automática: funciones de los próximos 7 días generadas');
  return e;
}

function asientosDe(f: Funcion): string[] {
  const lista: string[] = [];
  for (const fila of FILAS) for (let c = 1; c <= 10; c++) lista.push(fila + c);
  return lista.slice(0, Math.max(0, f.capacity));
}

// ─── Persistencia ─────────────────────────────────────────────

let cache: Estado | null = null;

function cargar(): Estado {
  if (cache) return cache;
  try {
    const crudo = localStorage.getItem(CLAVE);
    if (crudo) {
      const e = JSON.parse(crudo) as Estado;
      if (e.version === VERSION) { cache = e; return e; }
    }
  } catch { /* datos dañados: se vuelven a generar */ }
  cache = semilla();
  guardar(cache);
  return cache;
}

function guardar(e: Estado): void {
  // Se recorta la auditoría para no llenar el almacenamiento del navegador
  if (e.audit.length > 600) e.audit = e.audit.slice(-600);
  try { localStorage.setItem(CLAVE, JSON.stringify(e)); } catch { /* sin espacio: la demo sigue en memoria */ }
}

export function reiniciarDemo(): void {
  cache = null;
  localStorage.removeItem(CLAVE);
}

// ─── Tareas periódicas del backend, ejecutadas en cada petición ──

function mantenimiento(e: Estado): void {
  generarFunciones(e, 0, 7, true);
  finalizarPasadas(e);
  const t = ahora();
  for (const b of e.tickets) {
    if (b.status === 'RESERVED' && masMinutos(new Date(b.createdAt), MINUTOS_RESERVA) < t) {
      cancelarBoleto(e, b, null);
    }
  }
  for (const o of e.orders) {
    if (o.status === 'PENDING' && masMinutos(new Date(o.createdAt), MINUTOS_RESERVA) < t) cancelarPedido(e, o);
  }
  for (const p of e.pagos) {
    if (p.estado === 'PENDIENTE' && new Date(p.venceEn) < t) {
      p.estado = 'EXPIRADO';
      p.detalle = 'Venció sin un pago aprobado';
      p.actualizadoEn = fechaHora(t);
      liberar(e, p);
      auditar(e, 'payment-service', 'Pago', String(p.id), 'UPDATE', 'sistema', 'Pago vencido; se liberan las reservas');
    }
  }
}

/** Programación automática: crea las funciones de las plantillas activas sin duplicar ni recrear canceladas. */
function generarFunciones(e: Estado, desdeDia: number, dias: number, soloFuturas: boolean): number {
  const t = ahora();
  let creadas = 0;
  for (let d = desdeDia; d < dias; d++) {
    const dia = fecha(masDias(t, d));
    for (const p of e.programaciones) {
      if (!p.activa || !p.dias.includes(diaSemana(dia)) || dia < p.desde || (p.hasta && dia > p.hasta)) continue;
      if (soloFuturas && new Date(`${dia}T${p.showTime}`) < t) continue;
      if (e.showings.some(f => f.room === p.room && f.showDate === dia && f.showTime === p.showTime)) continue;
      e.showings.push({ id: siguiente(e, 'showings'), movieId: p.movieId, movieTitle: p.movieTitle, room: p.room,
        showDate: dia, showTime: p.showTime, capacity: p.capacity, availableSeats: p.capacity, price: p.price, status: 'SCHEDULED' });
      creadas++;
    }
  }
  return creadas;
}

function finalizarPasadas(e: Estado): number {
  const limite = masMinutos(ahora(), -180);
  let n = 0;
  for (const f of e.showings) {
    if (f.status === 'SCHEDULED' && inicioDe(f) < limite) { f.status = 'FINISHED'; n++; }
  }
  return n;
}

// ─── Reglas de negocio compartidas ────────────────────────────

function auditar(e: Estado, service: string, entity: string, entityId: string, action: string, performedBy: string, details: string) {
  const t = fechaHora(ahora());
  e.audit.push({ id: siguiente(e, 'audit'), service, entity, entityId, action, performedBy, details, occurredAt: t, recordedAt: t });
}

function cancelarBoleto(e: Estado, b: Boleto, motivo: string | null) {
  if (b.status === 'CANCELLED' || b.status === 'USED') return;
  b.status = 'CANCELLED';
  b.motivoCancelacion = motivo;
  const f = e.showings.find(x => x.id === b.showingId);
  if (f) f.availableSeats = Math.min(f.capacity, f.availableSeats + 1);
}

function cancelarPedido(e: Estado, o: Pedido) {
  if (o.status === 'CANCELLED') return;
  o.status = 'CANCELLED';
  for (const i of o.items) {
    const p = e.products.find(x => x.id === i.snackProductId);
    if (p) p.stock += i.quantity;
  }
}

function conceptosDe(e: Estado, ticketIds: number[], pedido: Pedido | null): Concepto[] {
  const c: Concepto[] = ticketIds.map(id => {
    const b = e.tickets.find(t => t.id === id)!;
    return { titulo: `Entrada ${b.movieTitle}, asiento ${b.seat}`, cantidad: 1, precioUnitario: b.price };
  });
  for (const i of pedido?.items ?? []) c.push({ titulo: i.productName, cantidad: i.quantity, precioUnitario: i.unitPrice });
  return c;
}

function descripcion(boletos: number, dulceria: boolean): string {
  const entradas = boletos === 0 ? '' : boletos === 1 ? '1 entrada' : `${boletos} entradas`;
  if (!dulceria) return entradas;
  return entradas ? `${entradas} y dulcería` : 'Pedido de dulcería';
}

function nuevoPago(e: Estado, u: Usuario | Sesion, ticketIds: number[], snackOrderId: number | null, monto: number,
                   conceptos: Concepto[], momento: Date): Pago {
  const p: Pago = {
    id: siguiente(e, 'pagos'), userId: u.id, username: u.username, ticketIds, snackOrderId, monto: redondear(monto),
    moneda: 'PEN', descripcion: descripcion(ticketIds.length, snackOrderId !== null), estado: 'PENDIENTE',
    proveedor: 'SIMULADO', preferenciaId: '', urlPago: null, pagoExternoId: null, metodo: null, detalle: null,
    intentosRechazados: 0, ultimoRechazoId: null, saleId: null, reembolsoId: null, motivoReembolso: null,
    creadoEn: fechaHora(momento), actualizadoEn: fechaHora(momento), venceEn: fechaHora(masMinutos(momento, MINUTOS_PAGO)),
    pagadoEn: null, reembolsadoEn: null, conceptos
  };
  p.preferenciaId = 'CINE-' + p.id;
  e.pagos.push(p);
  return p;
}

function liberar(e: Estado, p: Pago) {
  for (const id of p.ticketIds) {
    const b = e.tickets.find(t => t.id === id);
    if (b && b.status === 'RESERVED') cancelarBoleto(e, b, null);
  }
  if (p.snackOrderId) {
    const o = e.orders.find(x => x.id === p.snackOrderId);
    if (o && o.status === 'PENDING') cancelarPedido(e, o);
  }
}

function devolver(e: Estado, p: Pago, motivo: string) {
  p.estado = 'REEMBOLSADO';
  p.motivoReembolso = motivo;
  p.reembolsoId = 'SIM-R-' + p.id;
  p.reembolsadoEn = fechaHora(ahora());
  p.actualizadoEn = p.reembolsadoEn;
  p.detalle = 'Dinero devuelto';
  if (!p.saleId) liberar(e, p);
  auditar(e, 'payment-service', 'Pago', String(p.id), 'UPDATE', 'sistema', `Devolución de S/${p.monto.toFixed(2)} - ${motivo}`);
}

/** Valida y emite una venta (boletería o web). Devuelve la venta o lanza el error que daría sale-service. */
function registrarVenta(e: Estado, userId: number, username: string, ticketIds: number[], snackOrderId: number | null,
                        cashierId: number, cashierName: string, medioPago: string, pagoId: number | null, montoEsperado: number | null): Venta {
  if (ticketIds.length === 0 && !snackOrderId) throw regla('La venta debe incluir al menos un boleto o una orden de dulcería');
  if (new Set(ticketIds).size !== ticketIds.length) throw regla('Hay boletos repetidos en la venta');
  let ticketsTotal = 0;
  const boletos = ticketIds.map(id => {
    const b = e.tickets.find(t => t.id === id);
    if (!b) throw noEncontrado('Boleto no encontrado con ID: ' + id);
    if (b.status !== 'RESERVED') throw conflicto(`El boleto ${id} ya fue pagado o no está disponible`);
    if (b.userId !== userId) throw regla(`El boleto ${id} no pertenece al cliente de la venta`);
    ticketsTotal += b.price;
    return b;
  });
  let pedido: Pedido | null = null;
  if (snackOrderId) {
    pedido = e.orders.find(o => o.id === snackOrderId) ?? null;
    if (!pedido) throw noEncontrado('Orden no encontrada: ' + snackOrderId);
    if (pedido.status !== 'PENDING') throw conflicto(`La orden de dulcería ${snackOrderId} ya fue pagada o cancelada`);
    if (pedido.userId !== userId) throw regla('La orden de dulcería no pertenece al cliente de la venta');
  }
  const total = redondear(ticketsTotal + (pedido?.total ?? 0));
  if (montoEsperado !== null && Math.abs(total - montoEsperado) > 0.001) {
    throw conflicto(`El monto pagado (S/ ${montoEsperado}) no coincide con el total de la compra (S/ ${total})`);
  }
  boletos.forEach(b => b.status = 'ACTIVE');
  if (pedido) pedido.status = 'CONFIRMED';
  const v: Venta = { id: siguiente(e, 'sales'), userId, username, cashierId, cashierName, ticketIds, snackOrderId,
    ticketsTotal: redondear(ticketsTotal), snacksTotal: pedido?.total ?? 0, total, status: 'COMPLETED',
    createdAt: fechaHora(ahora()), motivoAnulacion: null, medioPago, pagoId };
  e.sales.push(v);
  auditar(e, 'sale-service', 'Sale', String(v.id), 'CREATE', pagoId ? username : cashierName,
    (pagoId ? `Venta web de ${username} pagada con ${medioPago} (pago #${pagoId})` : `Venta registrada por ${cashierName} para ${username}`)
      + ` - total S/${total.toFixed(2)}`);
  return v;
}

/** Anula una venta: cancela boletos y pedido y, si se pagó en línea, devuelve el pago. */
function anularVenta(e: Estado, v: Venta, motivo: string | null, porSistema: boolean, quien: string) {
  const boletos = v.ticketIds.map(id => e.tickets.find(t => t.id === id)!).filter(Boolean);
  if (boletos.some(b => b.status === 'USED')) {
    if (porSistema) return false;
    throw conflicto('No se puede anular: el boleto ' + boletos.find(b => b.status === 'USED')!.id + ' ya fue usado');
  }
  if (!porSistema) {
    const empezada = boletos.find(b => b.status !== 'CANCELLED' && new Date(`${b.showDate}T${b.showTime}`) < ahora());
    if (empezada) throw conflicto('No se puede anular: la función del boleto ' + empezada.id + ' ya empezó');
  }
  boletos.forEach(b => cancelarBoleto(e, b, porSistema ? motivo : null));
  const pedido = v.snackOrderId ? e.orders.find(o => o.id === v.snackOrderId) : null;
  if (pedido) cancelarPedido(e, pedido);
  v.status = 'CANCELLED';
  v.motivoAnulacion = porSistema ? motivo : null;
  auditar(e, 'sale-service', 'Sale', String(v.id), 'UPDATE', quien,
    (porSistema ? `Venta anulada automáticamente (${motivo})` : 'Venta anulada') + ` - total S/${v.total.toFixed(2)}`);
  if (v.pagoId) {
    const p = e.pagos.find(x => x.id === v.pagoId);
    if (p && p.estado === 'APROBADO') devolver(e, p, porSistema ? motivo ?? 'Venta anulada' : `Venta anulada por ${quien}`);
  }
  return true;
}

// ─── Formas de respuesta (las mismas que dan los microservicios) ──

function ventaDTO(e: Estado, v: Venta) {
  const tickets = v.ticketIds.map(id => e.tickets.find(t => t.id === id)).filter((t): t is Boleto => !!t).map(t => ({
    ticketId: t.id, movieTitle: t.movieTitle, room: t.room, showDate: t.showDate, showTime: t.showTime, seat: t.seat, price: t.price
  }));
  const pedido = v.snackOrderId ? e.orders.find(o => o.id === v.snackOrderId) : null;
  const snacks = pedido ? [{ snackOrderId: pedido.id, total: pedido.total, items: pedido.items }] : [];
  const saleType = tickets.length > 0 && snacks.length > 0 ? 'MIXED' : tickets.length > 0 ? 'TICKET' : 'SNACK';
  return { id: v.id, userId: v.userId, username: v.username, cashierId: v.cashierId, cashierName: v.cashierName, saleType,
    total: v.total, status: v.status, motivoAnulacion: v.motivoAnulacion, medioPago: v.medioPago, pagoId: v.pagoId,
    createdAt: v.createdAt, tickets, snacks };
}

const boletoDTO = (b: Boleto) => ({ ...b, purchasedAt: b.createdAt });
const pedidoDTO = (o: Pedido) => o;

// ─── Sesión (token con la misma forma que un JWT) ─────────────

function b64url(texto: string): string {
  return btoa(unescape(encodeURIComponent(texto))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function emitirToken(u: Usuario): string {
  const exp = Math.floor(Date.now() / 1000) + 86400;
  return `${b64url(JSON.stringify({ alg: 'HS256' }))}.${b64url(JSON.stringify({ sub: u.username, role: 'ROLE_' + u.role, uid: u.id, iat: Math.floor(Date.now() / 1000), exp }))}.demo`;
}

function leerSesion(autorizacion: string | null): Sesion | null {
  if (!autorizacion?.startsWith('Bearer ')) return null;
  try {
    const parte = autorizacion.substring(7).split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const datos = JSON.parse(decodeURIComponent(escape(atob(parte))));
    if (datos.exp * 1000 < Date.now()) return null;
    return { id: datos.uid, username: datos.sub, role: String(datos.role).replace('ROLE_', '') as Rol };
  } catch {
    return null;
  }
}

// ─── Enrutador ────────────────────────────────────────────────

type Ctx = { e: Estado; s: Sesion | null; body: any; q: URLSearchParams };
type Manejador = (ctx: Ctx, ...p: string[]) => unknown;

const rutas: [string, RegExp, Manejador][] = [];
const ruta = (metodo: string, patron: string, m: Manejador) =>
  rutas.push([metodo, new RegExp('^' + patron.replace(/:\w+/g, '([^/]+)') + '$'), m]);

function req(ctx: Ctx, ...roles: Rol[]): Sesion {
  if (!ctx.s) throw new ErrorHttp(401, 'Se requiere autenticación');
  if (roles.length && !roles.includes(ctx.s.role)) throw prohibido();
  return ctx.s;
}
const esPersonal = (s: Sesion) => s.role === 'ADMIN' || s.role === 'CASHIER';
function propio(s: Sesion, userId: number) {
  if (s.role !== 'CLIENT') return;
  if (s.id !== userId) throw prohibido();
}

// Auth y usuarios
ruta('POST', '/auth/login', ({ e, body }) => {
  const u = e.users.find(x => x.username === String(body?.username ?? '').trim());
  if (!u || body?.password !== (localStorage.getItem(CLAVE + '-clave-' + u.username) ?? CLAVE_DEMO) || !u.enabled) {
    throw new ErrorHttp(401, 'Usuario o contraseña incorrectos');
  }
  auditar(e, 'auth-service', 'User', String(u.id), 'UPDATE', u.username, 'Inicio de sesión');
  return { token: emitirToken(u), username: u.username, userId: u.id, role: 'ROLE_' + u.role, mensaje: 'Login exitoso' };
});
ruta('POST', '/auth/logout', () => ({ mensaje: 'Sesión cerrada correctamente' }));
ruta('POST', '/auth/register', (ctx) => {
  const { e, body } = ctx;
  const username = String(body?.username ?? '').trim();
  const email = String(body?.email ?? '').trim();
  if (username.length < 3) throw regla('El usuario debe tener al menos 3 caracteres');
  if (!email.includes('@')) throw regla('Email no válido');
  if (String(body?.password ?? '').length < 6) throw regla('La contraseña debe tener al menos 6 caracteres');
  if (e.users.some(u => u.username === username)) throw conflicto('El usuario ya existe: ' + username);
  if (e.users.some(u => u.email === email)) throw conflicto('El email ya está registrado');
  const rol = (ctx.s?.role === 'ADMIN' && body?.role ? String(body.role).replace('ROLE_', '') : 'CLIENT') as Rol;
  const u: Usuario = { id: siguiente(e, 'users'), username, email, role: rol, enabled: true };
  e.users.push(u);
  if (body?.password !== CLAVE_DEMO) localStorage.setItem(CLAVE + '-clave-' + username, String(body.password));
  auditar(e, 'auth-service', 'User', String(u.id), 'CREATE', ctx.s?.username ?? username, `Usuario ${username} registrado con rol ${rol}`);
  return { id: u.id, username, email, role: rol };
});
ruta('POST', '/auth/forgot-password', () => ({ mensaje: 'Si el correo está registrado, recibirás un código de recuperación. En la demo el código es 123456.' }));
ruta('POST', '/auth/reset-password', ({ e, body }) => {
  const u = e.users.find(x => x.email === body?.email);
  if (!u || body?.code !== '123456') throw regla('Código inválido o vencido (en la demo el código es 123456)');
  localStorage.setItem(CLAVE + '-clave-' + u.username, String(body.newPassword));
  return { mensaje: 'Contraseña actualizada correctamente' };
});
ruta('GET', '/auth/users', (ctx) => { req(ctx, 'ADMIN'); return ctx.e.users; });
ruta('GET', '/auth/users/by-username/:u', (ctx, u) => {
  const s = req(ctx);
  const user = ctx.e.users.find(x => x.username === decodeURIComponent(u));
  if (!user) throw noEncontrado('Usuario no encontrado');
  if (s.role === 'CLIENT' && s.username !== user.username) throw prohibido();
  return user;
});
ruta('GET', '/auth/users/:id', (ctx, id) => {
  const s = req(ctx);
  propio(s, +id);
  const user = ctx.e.users.find(x => x.id === +id);
  if (!user) throw noEncontrado('Usuario no encontrado');
  return user;
});
ruta('PUT', '/auth/users/:id', (ctx, id) => {
  const s = req(ctx);
  propio(s, +id);
  const u = ctx.e.users.find(x => x.id === +id);
  if (!u) throw noEncontrado('Usuario no encontrado');
  const b = ctx.body ?? {};
  if (b.email) u.email = b.email;
  if (s.role === 'ADMIN') {
    if (b.role) u.role = String(b.role).replace('ROLE_', '') as Rol;
    if (typeof b.enabled === 'boolean') u.enabled = b.enabled;
  }
  auditar(ctx.e, 'auth-service', 'User', id, 'UPDATE', s.username, `Usuario ${u.username} actualizado`);
  return u;
});
ruta('DELETE', '/auth/users/:id', (ctx, id) => {
  const s = req(ctx, 'ADMIN');
  const u = ctx.e.users.find(x => x.id === +id);
  if (!u) throw noEncontrado('Usuario no encontrado');
  if (u.username === s.username) throw regla('No puedes eliminar tu propio usuario');
  ctx.e.users = ctx.e.users.filter(x => x.id !== +id);
  auditar(ctx.e, 'auth-service', 'User', id, 'DELETE', s.username, `Usuario ${u.username} eliminado`);
  return 'Usuario eliminado correctamente';
});

// Películas
ruta('GET', '/movies', ({ e }) => e.movies);
ruta('GET', '/movies/active', ({ e }) => e.movies.filter(m => m.status === 'ACTIVE'));
ruta('GET', '/movies/:id', ({ e }, id) => e.movies.find(m => m.id === +id) ?? (() => { throw noEncontrado('Película no encontrada con ID: ' + id); })());
ruta('POST', '/movies', (ctx) => {
  const s = req(ctx, 'ADMIN');
  const m: Pelicula = { ...ctx.body, id: siguiente(ctx.e, 'movies'), status: ctx.body?.status ?? 'ACTIVE' };
  ctx.e.movies.push(m);
  auditar(ctx.e, 'movie-service', 'Movie', String(m.id), 'CREATE', s.username, `Película creada: ${m.title}`);
  return m;
});
ruta('PUT', '/movies/:id', (ctx, id) => {
  const s = req(ctx, 'ADMIN');
  const m = ctx.e.movies.find(x => x.id === +id);
  if (!m) throw noEncontrado('Película no encontrada con ID: ' + id);
  Object.assign(m, ctx.body, { id: m.id });
  for (const f of ctx.e.showings) if (f.movieId === m.id) f.movieTitle = m.title;
  auditar(ctx.e, 'movie-service', 'Movie', id, 'UPDATE', s.username, `Película actualizada: ${m.title}`);
  return m;
});
ruta('DELETE', '/movies/:id', (ctx, id) => {
  const s = req(ctx, 'ADMIN');
  const n = ctx.e.showings.filter(f => f.movieId === +id).length;
  if (n > 0) throw conflicto(`La película tiene ${n} funciones registradas; desactívala en lugar de eliminarla`);
  ctx.e.movies = ctx.e.movies.filter(m => m.id !== +id);
  auditar(ctx.e, 'movie-service', 'Movie', id, 'DELETE', s.username, 'Película eliminada');
  return 'Película eliminada correctamente';
});

// Funciones y programación
const vendidosDe = (e: Estado, f: Funcion) => e.tickets.filter(t => t.showingId === f.id && t.status !== 'CANCELLED').length;
ruta('GET', '/showings', ({ e }) => e.showings);
ruta('GET', '/showings/scheduled', ({ e }) => e.showings.filter(f => f.status === 'SCHEDULED'));
ruta('GET', '/showings/movie/:id', ({ e }, id) => e.showings.filter(f => f.movieId === +id));
ruta('GET', '/showings/date/:d', ({ e }, d) => e.showings.filter(f => f.showDate === d));
ruta('GET', '/showings/programaciones', (ctx) => { req(ctx, 'ADMIN'); return ctx.e.programaciones; });
ruta('POST', '/showings/programaciones/generar', (ctx) => {
  req(ctx, 'ADMIN');
  const finalizadas = finalizarPasadas(ctx.e);
  return { finalizadas, creadas: generarFunciones(ctx.e, 0, 7, true) };
});
function validarProgramacion(e: Estado, p: Programacion) {
  if (!p.dias?.length) throw regla('Elige al menos un día de la semana');
  const choca = e.programaciones.find(o => o.id !== p.id && o.activa && p.activa && o.room === p.room && o.showTime === p.showTime
    && o.dias.some(d => p.dias.includes(d)) && (!o.hasta || o.hasta >= p.desde) && (!p.hasta || p.hasta >= o.desde));
  if (choca) throw conflicto(`La sala ${p.room} ya tiene programada "${choca.movieTitle}" a esa hora en alguno de esos días`);
}
ruta('POST', '/showings/programaciones', (ctx) => {
  const s = req(ctx, 'ADMIN');
  const p: Programacion = { ...ctx.body, id: siguiente(ctx.e, 'programaciones'), activa: ctx.body?.activa ?? true };
  p.movieTitle = ctx.e.movies.find(m => m.id === +p.movieId)?.title ?? p.movieTitle;
  if (p.showTime?.length === 5) p.showTime += ':00';
  validarProgramacion(ctx.e, p);
  ctx.e.programaciones.push(p);
  auditar(ctx.e, 'showing-service', 'Programacion', String(p.id), 'CREATE', s.username, `Programación de ${p.movieTitle} en ${p.room}`);
  return p;
});
ruta('PUT', '/showings/programaciones/:id', (ctx, id) => {
  const s = req(ctx, 'ADMIN');
  const p = ctx.e.programaciones.find(x => x.id === +id);
  if (!p) throw noEncontrado('Programación no encontrada');
  const nueva = { ...p, ...ctx.body, id: p.id } as Programacion;
  nueva.movieTitle = ctx.e.movies.find(m => m.id === +nueva.movieId)?.title ?? nueva.movieTitle;
  if (nueva.showTime?.length === 5) nueva.showTime += ':00';
  validarProgramacion(ctx.e, nueva);
  Object.assign(p, nueva);
  auditar(ctx.e, 'showing-service', 'Programacion', id, 'UPDATE', s.username, `Programación de ${p.movieTitle} actualizada`);
  return p;
});
ruta('DELETE', '/showings/programaciones/:id', (ctx, id) => {
  const s = req(ctx, 'ADMIN');
  ctx.e.programaciones = ctx.e.programaciones.filter(p => p.id !== +id);
  auditar(ctx.e, 'showing-service', 'Programacion', id, 'DELETE', s.username, 'Programación eliminada');
  return null;
});
ruta('GET', '/showings/:id', ({ e }, id) => e.showings.find(f => f.id === +id) ?? (() => { throw noEncontrado('Función no encontrada con ID: ' + id); })());
ruta('POST', '/showings', (ctx) => {
  const s = req(ctx, 'ADMIN');
  const b = ctx.body ?? {};
  const f: Funcion = { id: siguiente(ctx.e, 'showings'), movieId: +b.movieId, movieTitle: b.movieTitle, room: b.room, showDate: b.showDate,
    showTime: String(b.showTime).length === 5 ? b.showTime + ':00' : b.showTime, capacity: +b.capacity || 80,
    availableSeats: +b.capacity || 80, price: +b.price, status: 'SCHEDULED' };
  if (new Date(`${f.showDate}T${f.showTime}`) < ahora()) throw regla('No se puede programar una función en una fecha u hora pasada');
  if (ctx.e.showings.some(x => x.room === f.room && x.showDate === f.showDate && x.showTime === f.showTime && x.status !== 'CANCELLED')) {
    throw conflicto(`Ya existe una función en la sala ${f.room} a esa fecha y hora`);
  }
  ctx.e.showings.push(f);
  auditar(ctx.e, 'showing-service', 'Showing', String(f.id), 'CREATE', s.username, `Función de ${f.movieTitle} el ${f.showDate} ${f.showTime}`);
  return f;
});
function cancelarFuncion(ctx: Ctx, id: string): Funcion {
  const s = req(ctx, 'ADMIN');
  const f = ctx.e.showings.find(x => x.id === +id);
  if (!f) throw noEncontrado('Función no encontrada con ID: ' + id);
  if (f.status === 'CANCELLED') return f;
  if (f.status === 'FINISHED') throw regla('La función ya terminó; no se puede cancelar');
  f.status = 'CANCELLED';
  auditar(ctx.e, 'showing-service', 'Showing', id, 'UPDATE', s.username, `Función cancelada: ${f.movieTitle} ${f.showDate} ${f.showTime}`);
  // Lo que en el sistema real llega por Kafka ("funcion-cancelada")
  const motivo = 'Función cancelada';
  for (const b of ctx.e.tickets.filter(t => t.showingId === f.id && t.status === 'RESERVED')) cancelarBoleto(ctx.e, b, motivo);
  const pagados = new Set(ctx.e.tickets.filter(t => t.showingId === f.id && t.status === 'ACTIVE').map(t => t.id));
  for (const v of ctx.e.sales.filter(v => v.status === 'COMPLETED' && v.ticketIds.some(t => pagados.has(t)))) {
    anularVenta(ctx.e, v, motivo, true, 'sistema');
  }
  return f;
}
ruta('PUT', '/showings/:id/cancel', (ctx, id) => cancelarFuncion(ctx, id));
ruta('PUT', '/showings/:id', (ctx, id) => {
  const s = req(ctx, 'ADMIN');
  const f = ctx.e.showings.find(x => x.id === +id);
  if (!f) throw noEncontrado('Función no encontrada con ID: ' + id);
  const b = ctx.body ?? {};
  const vendidos = vendidosDe(ctx.e, f);
  const hora = String(b.showTime ?? f.showTime).length === 5 ? b.showTime + ':00' : String(b.showTime ?? f.showTime);
  const cambia = (b.movieId && +b.movieId !== f.movieId) || (b.room && b.room !== f.room) || (b.showDate && b.showDate !== f.showDate) || hora !== f.showTime;
  if (vendidos > 0 && cambia) throw regla(`La función ya tiene ${vendidos} boletos vendidos: no se puede cambiar película, sala, fecha ni hora`);
  if (b.capacity && +b.capacity < vendidos) throw regla(`La capacidad no puede ser menor a los ${vendidos} asientos ya vendidos`);
  if (b.status === 'CANCELLED') return cancelarFuncion(ctx, id);
  Object.assign(f, { movieId: +(b.movieId ?? f.movieId), movieTitle: b.movieTitle ?? f.movieTitle, room: b.room ?? f.room,
    showDate: b.showDate ?? f.showDate, showTime: hora, price: +(b.price ?? f.price) });
  if (b.capacity) { f.capacity = +b.capacity; f.availableSeats = f.capacity - vendidos; }
  auditar(ctx.e, 'showing-service', 'Showing', id, 'UPDATE', s.username, `Función actualizada: ${f.movieTitle}`);
  return f;
});
ruta('DELETE', '/showings/:id', (ctx, id) => {
  const s = req(ctx, 'ADMIN');
  const f = ctx.e.showings.find(x => x.id === +id);
  if (!f) throw noEncontrado('Función no encontrada con ID: ' + id);
  const vendidos = vendidosDe(ctx.e, f);
  if (vendidos > 0) throw conflicto(`La función tiene ${vendidos} boletos vendidos; cancélala en lugar de eliminarla`);
  ctx.e.showings = ctx.e.showings.filter(x => x.id !== +id);
  auditar(ctx.e, 'showing-service', 'Showing', id, 'DELETE', s.username, 'Función eliminada');
  return 'Función eliminada correctamente';
});

// Boletos
ruta('GET', '/tickets', (ctx) => { req(ctx, 'ADMIN', 'CASHIER', 'DOORMAN'); return ctx.e.tickets.map(boletoDTO); });
ruta('GET', '/tickets/user/:id', (ctx, id) => { propio(req(ctx), +id); return ctx.e.tickets.filter(t => t.userId === +id).map(boletoDTO); });
ruta('GET', '/tickets/showing/:id/seats', ({ e }, id) => e.tickets.filter(t => t.showingId === +id && t.status !== 'CANCELLED').map(t => t.seat));
ruta('GET', '/tickets/showing/:id', (ctx, id) => { req(ctx, 'ADMIN', 'CASHIER'); return ctx.e.tickets.filter(t => t.showingId === +id).map(boletoDTO); });
ruta('GET', '/tickets/:id', (ctx, id) => {
  const s = req(ctx);
  const b = ctx.e.tickets.find(t => t.id === +id);
  if (!b) throw noEncontrado('Boleto no encontrado con ID: ' + id);
  propio(s, b.userId);
  return boletoDTO(b);
});
ruta('POST', '/tickets', (ctx) => {
  const s = req(ctx, 'CLIENT', 'CASHIER', 'ADMIN');
  const b = ctx.body ?? {};
  let cliente: Usuario | undefined;
  if (esPersonal(s)) {
    cliente = ctx.e.users.find(u => u.id === +b.userId || u.username === b.username);
    if (!cliente) throw regla('Indique el cliente para el que se vende el boleto');
  } else {
    cliente = ctx.e.users.find(u => u.id === s.id);
  }
  const f = ctx.e.showings.find(x => x.id === +b.showingId);
  if (!f) throw regla('La función es obligatoria');
  const seat = String(b.seat ?? '').toUpperCase();
  if (!asientosDe(f).includes(seat)) throw regla('Asiento no válido: ' + seat);
  if (f.status !== 'SCHEDULED') throw conflicto('La función no está disponible para la venta');
  if (inicioDe(f) < ahora()) throw conflicto('La función ya comenzó');
  if (ctx.e.tickets.some(t => t.showingId === f.id && t.seat === seat && t.status !== 'CANCELLED')) throw conflicto(`El asiento ${seat} ya está ocupado`);
  if (f.availableSeats <= 0) throw conflicto('No hay asientos disponibles para esta función');
  const t: Boleto = { id: siguiente(ctx.e, 'tickets'), showingId: f.id, movieTitle: f.movieTitle, room: f.room, showDate: f.showDate,
    showTime: f.showTime, userId: cliente!.id, username: cliente!.username, seat, price: f.price, status: 'RESERVED',
    createdAt: fechaHora(ahora()), motivoCancelacion: null };
  ctx.e.tickets.push(t);
  f.availableSeats--;
  auditar(ctx.e, 'ticket-service', 'Ticket', String(t.id), 'CREATE', s.username, `Asiento ${seat} reservado para ${t.username} (${f.movieTitle})`);
  return boletoDTO(t);
});
ruta('PUT', '/tickets/:id/cancel', (ctx, id) => {
  const s = req(ctx);
  const b = ctx.e.tickets.find(t => t.id === +id);
  if (!b) throw noEncontrado('Boleto no encontrado con ID: ' + id);
  propio(s, b.userId);
  if (b.status === 'CANCELLED') throw conflicto('El boleto ya está cancelado');
  if (b.status === 'USED') throw conflicto('No se puede cancelar un boleto ya utilizado');
  if (b.status === 'ACTIVE') throw conflicto(esPersonal(s) ? 'El boleto está pagado: anula la venta desde Ventas' : 'Los boletos pagados solo se anulan en boletería');
  cancelarBoleto(ctx.e, b, null);
  auditar(ctx.e, 'ticket-service', 'Ticket', id, 'UPDATE', s.username, `Reserva del asiento ${b.seat} cancelada`);
  return boletoDTO(b);
});
ruta('DELETE', '/tickets/:id', (ctx, id) => {
  req(ctx, 'ADMIN');
  const b = ctx.e.tickets.find(t => t.id === +id);
  if (!b) throw noEncontrado('Boleto no encontrado con ID: ' + id);
  if (b.status !== 'CANCELLED') throw conflicto('Solo se pueden eliminar boletos cancelados');
  ctx.e.tickets = ctx.e.tickets.filter(t => t.id !== +id);
  return 'Boleto eliminado correctamente';
});

// Dulcería
ruta('GET', '/snacks', ({ e }) => e.products);
ruta('GET', '/snacks/active', ({ e }) => e.products.filter(p => p.status === 'ACTIVE'));
ruta('GET', '/snacks/category/:c', ({ e }, c) => e.products.filter(p => p.category === c && p.status === 'ACTIVE'));
ruta('POST', '/snacks', (ctx) => {
  const s = req(ctx, 'ADMIN');
  const p: Producto = { ...ctx.body, id: siguiente(ctx.e, 'products'), status: ctx.body?.status ?? 'ACTIVE' };
  ctx.e.products.push(p);
  auditar(ctx.e, 'snack-service', 'SnackProduct', String(p.id), 'CREATE', s.username, `Producto creado: ${p.name}`);
  return p;
});
ruta('PUT', '/snacks/:id', (ctx, id) => {
  const s = req(ctx, 'ADMIN');
  const p = ctx.e.products.find(x => x.id === +id);
  if (!p) throw noEncontrado('Producto no encontrado: ' + id);
  Object.assign(p, ctx.body, { id: p.id });
  auditar(ctx.e, 'snack-service', 'SnackProduct', id, 'UPDATE', s.username, `Producto actualizado: ${p.name}`);
  return p;
});
ruta('DELETE', '/snacks/:id', (ctx, id) => {
  const s = req(ctx, 'ADMIN');
  ctx.e.products = ctx.e.products.filter(p => p.id !== +id);
  auditar(ctx.e, 'snack-service', 'SnackProduct', id, 'DELETE', s.username, 'Producto eliminado');
  return 'Producto eliminado correctamente';
});
ruta('GET', '/snack-orders', (ctx) => { req(ctx, 'ADMIN', 'CASHIER'); return ctx.e.orders.map(pedidoDTO); });
ruta('GET', '/snack-orders/user/:id', (ctx, id) => { propio(req(ctx), +id); return ctx.e.orders.filter(o => o.userId === +id).map(pedidoDTO); });
ruta('GET', '/snack-orders/:id', (ctx, id) => {
  const s = req(ctx);
  const o = ctx.e.orders.find(x => x.id === +id);
  if (!o) throw noEncontrado('Orden no encontrada: ' + id);
  propio(s, o.userId);
  return o;
});
ruta('POST', '/snack-orders', (ctx) => {
  const s = req(ctx, 'CLIENT', 'CASHIER', 'ADMIN');
  const b = ctx.body ?? {};
  const cliente = esPersonal(s) ? ctx.e.users.find(u => u.id === +b.userId || u.username === b.username) : ctx.e.users.find(u => u.id === s.id);
  if (!cliente) throw regla('Indique el cliente del pedido');
  const pedidos: { productId: number; quantity: number }[] = b.items ?? [];
  if (!pedidos.length) throw regla('El pedido debe tener al menos un producto');
  const items: ItemPedido[] = pedidos.map(i => {
    const p = ctx.e.products.find(x => x.id === +i.productId);
    if (!p) throw noEncontrado('Producto no encontrado: ' + i.productId);
    if (!(i.quantity >= 1 && i.quantity <= 20)) throw regla('La cantidad debe estar entre 1 y 20');
    if (p.status !== 'ACTIVE') throw regla(`El producto ${p.name} no está disponible`);
    if (p.stock < i.quantity) throw conflicto('Stock insuficiente para: ' + p.name);
    return { id: siguiente(ctx.e, 'items'), snackProductId: p.id, productName: p.name, quantity: +i.quantity, unitPrice: p.price, subtotal: redondear(p.price * i.quantity) };
  });
  items.forEach(i => ctx.e.products.find(p => p.id === i.snackProductId)!.stock -= i.quantity);
  const o: Pedido = { id: siguiente(ctx.e, 'orders'), userId: cliente.id, username: cliente.username, items,
    total: redondear(items.reduce((t, i) => t + i.subtotal, 0)), status: 'PENDING', createdAt: fechaHora(ahora()) };
  ctx.e.orders.push(o);
  auditar(ctx.e, 'snack-service', 'SnackOrder', String(o.id), 'CREATE', s.username, `Pedido de ${o.username} por S/${o.total.toFixed(2)}`);
  return o;
});
ruta('PUT', '/snack-orders/:id/confirm', (ctx) => { req(ctx); throw prohibido(); });
ruta('PUT', '/snack-orders/:id/cancel', (ctx, id) => {
  const s = req(ctx);
  const o = ctx.e.orders.find(x => x.id === +id);
  if (!o) throw noEncontrado('Orden no encontrada: ' + id);
  propio(s, o.userId);
  if (o.status === 'CANCELLED') throw conflicto('La orden ya está cancelada');
  if (o.status !== 'PENDING') throw conflicto('El pedido está pagado: anula la venta desde Ventas');
  cancelarPedido(ctx.e, o);
  return o;
});
ruta('DELETE', '/snack-orders/:id', (ctx, id) => {
  req(ctx, 'ADMIN');
  const o = ctx.e.orders.find(x => x.id === +id);
  if (!o) throw noEncontrado('Orden no encontrada: ' + id);
  if (o.status !== 'CANCELLED') throw conflicto('Solo se pueden eliminar pedidos cancelados');
  ctx.e.orders = ctx.e.orders.filter(x => x.id !== +id);
  return 'Pedido eliminado correctamente';
});

// Ventas y reportes
const enRango = (iso: string, q: URLSearchParams) => iso.substring(0, 10) >= (q.get('desde') ?? '0000') && iso.substring(0, 10) <= (q.get('hasta') ?? '9999');
ruta('GET', '/sales', (ctx) => { req(ctx, 'ADMIN', 'CASHIER'); return [...ctx.e.sales].reverse().map(v => ventaDTO(ctx.e, v)); });
ruta('GET', '/sales/reports/summary', (ctx) => {
  req(ctx, 'ADMIN');
  const ok = ctx.e.sales.filter(v => v.status === 'COMPLETED');
  return { totalRevenue: redondear(ok.reduce((t, v) => t + v.total, 0)), totalSales: ok.length };
});
ruta('GET', '/sales/reports/periodo', (ctx) => {
  req(ctx, 'ADMIN');
  const ok = ctx.e.sales.filter(v => v.status === 'COMPLETED' && enRango(v.createdAt, ctx.q));
  const ingresos = ok.reduce((t, v) => t + v.total, 0);
  return { total_ventas: ok.length, ingresos_totales: redondear(ingresos), ticket_promedio: ok.length ? redondear(ingresos / ok.length) : 0,
    ingresos_boletos: redondear(ok.reduce((t, v) => t + v.ticketsTotal, 0)), ingresos_dulceria: redondear(ok.reduce((t, v) => t + v.snacksTotal, 0)) };
});
ruta('GET', '/sales/reports/diarios', (ctx) => {
  req(ctx, 'ADMIN');
  const dias = new Map<string, { fecha: string; cantidad_ventas: number; ingreso_dia: number }>();
  for (const v of ctx.e.sales.filter(v => v.status === 'COMPLETED' && enRango(v.createdAt, ctx.q))) {
    const d = v.createdAt.substring(0, 10);
    const x = dias.get(d) ?? { fecha: d, cantidad_ventas: 0, ingreso_dia: 0 };
    x.cantidad_ventas++;
    x.ingreso_dia = redondear(x.ingreso_dia + v.total);
    dias.set(d, x);
  }
  return [...dias.values()].sort((a, b) => a.fecha.localeCompare(b.fecha));
});
ruta('GET', '/sales/reports/cajeros', (ctx) => {
  req(ctx, 'ADMIN');
  const cajeros = new Map<string, { cashier_name: string; ventas_realizadas: number; monto_total_vendido: number }>();
  for (const v of ctx.e.sales.filter(v => v.status === 'COMPLETED' && enRango(v.createdAt, ctx.q))) {
    const x = cajeros.get(v.cashierName) ?? { cashier_name: v.cashierName, ventas_realizadas: 0, monto_total_vendido: 0 };
    x.ventas_realizadas++;
    x.monto_total_vendido = redondear(x.monto_total_vendido + v.total);
    cajeros.set(v.cashierName, x);
  }
  return [...cajeros.values()].sort((a, b) => b.monto_total_vendido - a.monto_total_vendido);
});
ruta('GET', '/sales/user/:id', (ctx, id) => { propio(req(ctx), +id); return ctx.e.sales.filter(v => v.userId === +id).reverse().map(v => ventaDTO(ctx.e, v)); });
ruta('GET', '/sales/cashier/:id', (ctx, id) => { req(ctx, 'ADMIN', 'CASHIER'); return ctx.e.sales.filter(v => v.cashierId === +id).reverse().map(v => ventaDTO(ctx.e, v)); });
ruta('GET', '/sales/:id', (ctx, id) => {
  const s = req(ctx);
  const v = ctx.e.sales.find(x => x.id === +id);
  if (!v) throw noEncontrado('Venta no encontrada: ' + id);
  propio(s, v.userId);
  return ventaDTO(ctx.e, v);
});
ruta('POST', '/sales', (ctx) => {
  const s = req(ctx, 'ADMIN', 'CASHIER');
  const b = ctx.body ?? {};
  if (!b.userId || !b.username) throw regla('Indique el cliente de la venta');
  const v = registrarVenta(ctx.e, +b.userId, b.username, (b.ticketIds ?? []).map(Number), b.snackOrderId ?? null, s.id, s.username, 'Caja', null, null);
  return ventaDTO(ctx.e, v);
});
ruta('PUT', '/sales/:id/cancel', (ctx, id) => {
  const s = req(ctx, 'ADMIN', 'CASHIER');
  const v = ctx.e.sales.find(x => x.id === +id);
  if (!v) throw noEncontrado('Venta no encontrada: ' + id);
  if (v.status !== 'COMPLETED') throw conflicto(`La venta no se puede anular (estado ${v.status})`);
  anularVenta(ctx.e, v, null, false, s.username);
  return ventaDTO(ctx.e, v);
});
ruta('DELETE', '/sales/:id', (ctx, id) => {
  const s = req(ctx, 'ADMIN');
  const v = ctx.e.sales.find(x => x.id === +id);
  if (!v) throw noEncontrado('Venta no encontrada: ' + id);
  if (v.status !== 'CANCELLED') throw conflicto('Primero anula la venta; solo se eliminan ventas anuladas');
  ctx.e.sales = ctx.e.sales.filter(x => x.id !== +id);
  auditar(ctx.e, 'sale-service', 'Sale', id, 'DELETE', s.username, `Venta eliminada - total S/${v.total.toFixed(2)}`);
  return 'Venta eliminada correctamente';
});

// Control de acceso
ruta('GET', '/access', (ctx) => { req(ctx, 'ADMIN', 'DOORMAN'); return [...ctx.e.access].reverse(); });
ruta('GET', '/access/:id', (ctx, id) => { req(ctx, 'ADMIN', 'DOORMAN'); return ctx.e.access.find(a => a.id === +id) ?? (() => { throw noEncontrado('Registro no encontrado'); })(); });
ruta('POST', '/access/validate', (ctx) => {
  const s = req(ctx, 'ADMIN', 'DOORMAN');
  const id = +ctx.body?.ticketId;
  const b = ctx.e.tickets.find(t => t.id === id);
  if (!b) throw noEncontrado('Boleto no encontrado con ID: ' + id);
  const motivo = b.status === 'USED' ? 'El boleto ya fue utilizado anteriormente'
    : b.status === 'CANCELLED' ? 'El boleto está cancelado'
    : b.status === 'RESERVED' ? 'El boleto no ha sido pagado'
    : b.showDate !== fecha(ahora()) ? 'El boleto es para la función del ' + b.showDate : null;
  if (!motivo) b.status = 'USED';
  const a: Acceso = { id: siguiente(ctx.e, 'access'), ticketId: id, movieTitle: b.movieTitle, room: b.room, seat: b.seat, username: b.username,
    validatedBy: s.username, validatedAt: fechaHora(ahora()), status: motivo ? 'DENIED' : 'GRANTED', denialReason: motivo };
  ctx.e.access.push(a);
  auditar(ctx.e, 'access-service', 'AccessLog', String(a.id), 'CREATE', s.username, `Validación de boleto ${id} -> ${a.status}`);
  return a;
});
ruta('DELETE', '/access/:id', (ctx, id) => { req(ctx, 'ADMIN'); ctx.e.access = ctx.e.access.filter(a => a.id !== +id); return 'Registro eliminado'; });

// Auditoría
const auditoria = (ctx: Ctx, f: (a: Auditoria) => boolean) => { req(ctx, 'ADMIN'); return [...ctx.e.audit].reverse().filter(f); };
ruta('GET', '/audit', (ctx) => auditoria(ctx, () => true));
ruta('GET', '/audit/service/:x', (ctx, x) => auditoria(ctx, a => a.service === x));
ruta('GET', '/audit/entity/:x', (ctx, x) => auditoria(ctx, a => a.entity === x));
ruta('GET', '/audit/action/:x', (ctx, x) => auditoria(ctx, a => a.action === x));
ruta('GET', '/audit/user/:x', (ctx, x) => auditoria(ctx, a => a.performedBy === decodeURIComponent(x)));

// Pagos en línea (pasarela de prueba, con las mismas reglas que payment-service)
ruta('GET', '/payments/proveedor', () => ({ proveedor: 'SIMULADO' }));
ruta('GET', '/payments', (ctx) => { req(ctx, 'ADMIN'); return [...ctx.e.pagos].reverse(); });
ruta('POST', '/payments', (ctx) => {
  const s = req(ctx, 'CLIENT');
  const ids: number[] = (ctx.body?.ticketIds ?? []).map(Number);
  const pedidoId: number | null = ctx.body?.snackOrderId ?? null;
  if (!ids.length && !pedidoId) throw regla('No hay nada que pagar');
  let total = 0;
  for (const id of ids) {
    const b = ctx.e.tickets.find(t => t.id === id);
    if (!b || b.status !== 'RESERVED') throw conflicto(`El boleto ${id} ya no está reservado; vuelve a elegir tu asiento`);
    if (b.userId !== s.id) throw regla(`El boleto ${id} no es tuyo`);
    total += b.price;
  }
  const pedido = pedidoId ? ctx.e.orders.find(o => o.id === pedidoId) ?? null : null;
  if (pedidoId) {
    if (!pedido || pedido.status !== 'PENDING') throw conflicto('El pedido de dulcería ya fue pagado o cancelado');
    if (pedido.userId !== s.id) throw regla('El pedido de dulcería no es tuyo');
    total += pedido.total;
  }
  const enCurso = ctx.e.pagos.find(p => p.userId === s.id && p.estado === 'PENDIENTE'
    && p.snackOrderId === pedidoId && p.ticketIds.length === ids.length && ids.every(i => p.ticketIds.includes(i)));
  if (enCurso && new Date(enCurso.venceEn) > ahora()) return enCurso;
  if (ctx.e.pagos.some(p => p.userId === s.id && p.estado === 'PENDIENTE' && p.ticketIds.some(i => ids.includes(i)))) {
    throw conflicto('Ya tienes un pago en curso con esos boletos');
  }
  const p = nuevoPago(ctx.e, s, ids, pedidoId, total, conceptosDe(ctx.e, ids, pedido), ahora());
  auditar(ctx.e, 'payment-service', 'Pago', String(p.id), 'CREATE', s.username, `Pago iniciado con ${MEDIO_PRUEBA} - ${p.descripcion} - S/${p.monto.toFixed(2)}`);
  return p;
});
ruta('GET', '/payments/:id', (ctx, id) => {
  const s = req(ctx);
  const p = ctx.e.pagos.find(x => x.id === +id);
  if (!p) throw noEncontrado('Pago no encontrado: ' + id);
  propio(s, p.userId);
  return p;
});
ruta('POST', '/payments/:id/simulador', (ctx, id) => {
  const s = req(ctx, 'CLIENT');
  const p = ctx.e.pagos.find(x => x.id === +id);
  if (!p) throw noEncontrado('Pago no encontrado: ' + id);
  propio(s, p.userId);
  if (p.estado !== 'PENDIENTE') throw conflicto('Este pago ya no está pendiente');
  const digitos = String(ctx.body?.ultimos4 ?? '').replace(/\D/g, '');
  if (digitos.length !== 4) throw regla('Ingresa los datos de la tarjeta');
  const metodo = `${String(ctx.body?.marca || 'tarjeta').toLowerCase()} •••• ${digitos}`;
  const externo = 'SIM-' + (1000000000 + Math.floor(Math.random() * 8999999999));
  const rechazo: Record<string, string> = { FUND: 'Fondos insuficientes', SECU: 'Código de seguridad inválido',
    EXPI: 'Fecha de vencimiento inválida', CALL: 'Debes autorizar el pago con tu banco', OTHE: 'Rechazado por la entidad emisora' };
  const motivo = rechazo[String(ctx.body?.titular ?? '').trim().toUpperCase()];
  p.actualizadoEn = fechaHora(ahora());
  if (motivo) {
    p.intentosRechazados++;
    p.ultimoRechazoId = externo;
    p.metodo = metodo;
    p.detalle = motivo;
    auditar(ctx.e, 'payment-service', 'Pago', id, 'UPDATE', s.username, `Intento rechazado (${motivo}) con ${metodo}`);
    return p;
  }
  Object.assign(p, { estado: 'PROCESANDO', pagoExternoId: externo, metodo, pagadoEn: fechaHora(ahora()) });
  auditar(ctx.e, 'payment-service', 'Pago', id, 'UPDATE', s.username, `Pago aprobado por ${MEDIO_PRUEBA} (${externo}, ${metodo})`);
  try {
    const v = registrarVenta(ctx.e, p.userId, p.username, p.ticketIds, p.snackOrderId, p.userId, 'Venta web', MEDIO_PRUEBA, p.id, p.monto);
    Object.assign(p, { estado: 'APROBADO', saleId: v.id, detalle: 'Pago aprobado' });
  } catch (err) {
    devolver(ctx.e, p, 'No se pudo emitir la compra: ' + (err as Error).message);
  }
  return p;
});
ruta('PUT', '/payments/:id/cancel', (ctx, id) => {
  const s = req(ctx, 'CLIENT');
  const p = ctx.e.pagos.find(x => x.id === +id);
  if (!p) throw noEncontrado('Pago no encontrado: ' + id);
  propio(s, p.userId);
  if (p.estado !== 'PENDIENTE') throw conflicto('Este pago ya no se puede cancelar');
  Object.assign(p, { estado: 'CANCELADO', detalle: 'Cancelado por el cliente', actualizadoEn: fechaHora(ahora()) });
  liberar(ctx.e, p);
  auditar(ctx.e, 'payment-service', 'Pago', id, 'UPDATE', s.username, 'Pago cancelado por el cliente');
  return p;
});
ruta('POST', '/payments/:id/reintentar', (ctx, id) => {
  req(ctx, 'ADMIN');
  const p = ctx.e.pagos.find(x => x.id === +id);
  if (!p) throw noEncontrado('Pago no encontrado: ' + id);
  if (!['PENDIENTE', 'PROCESANDO', 'REEMBOLSO_PENDIENTE'].includes(p.estado)) throw conflicto('No hay nada que reintentar en un pago ' + p.estado);
  return p;
});

// ─── Punto de entrada ─────────────────────────────────────────

/** Atiende una petición a /api/... como lo harían el gateway y los microservicios. */
export function manejarPeticion(metodo: string, url: string, cuerpo: unknown, autorizacion: string | null): RespuestaDemo {
  const u = new URL(url, 'http://demo');
  const i = u.pathname.indexOf('/api/');
  if (i < 0) return { status: 404, body: { status: 404, error: 'Ruta desconocida' } };
  const camino = u.pathname.substring(i + 4).replace(/\/+$/, '');
  const e = cargar();
  try {
    mantenimiento(e);
    const ctx: Ctx = { e, s: leerSesion(autorizacion), body: cuerpo, q: u.searchParams };
    for (const [m, patron, manejador] of rutas) {
      const r = m === metodo.toUpperCase() ? patron.exec(camino) : null;
      if (r) {
        const body = manejador(ctx, ...r.slice(1));
        guardar(e);
        return { status: 200, body: body ?? null };
      }
    }
    console.warn('[demo] sin ruta para', metodo, camino);
    return { status: 404, body: { status: 404, error: 'Esta función no está disponible en la demo' } };
  } catch (err) {
    guardar(e);
    if (err instanceof ErrorHttp) return { status: err.status, body: { status: err.status, error: err.message } };
    console.error('[demo]', err);
    return { status: 500, body: { status: 500, error: 'Error interno de la demo' } };
  }
}
