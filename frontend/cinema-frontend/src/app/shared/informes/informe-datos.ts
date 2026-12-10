/**
 * Cálculos del resumen general. Están separados de la pantalla y del PDF para que ambos
 * muestren exactamente las mismas cifras, y con estas reglas:
 * - Ingresos y ventas: solo ventas COMPLETADAS (las anuladas se informan aparte).
 * - Boletos vendidos: boletos pagados (ACTIVE o USED); los reservados sin pagar no cuentan.
 * - Pedidos de dulcería: solo los pagados (CONFIRMED).
 */

export const VENTA_WEB = 'Venta web';

export interface VentaRaw {
  id: number; username: string; cashierName: string; saleType: string; total: number;
  status: string; createdAt: string; snacks?: { total: number }[];
}
export interface BoletoRaw { id: number; movieTitle: string; room: string; showDate: string; showTime: string; price: number; status: string; }
export interface PedidoRaw { id: number; status: string; total: number; items: { productName: string; quantity: number }[]; }
export interface FuncionRaw { id: number; movieTitle: string; room: string; showDate: string; showTime: string; capacity: number; availableSeats: number; status: string; }
export interface AccesoRaw { status: string; denialReason?: string; }
export interface ProductoRaw { name: string; stock: number; status: string; }
export interface PeliculaRaw { title: string; genre: string; }

export interface Fuentes {
  ventas: VentaRaw[]; boletos: BoletoRaw[]; pedidos: PedidoRaw[]; funciones: FuncionRaw[];
  accesos: AccesoRaw[]; productos: ProductoRaw[]; peliculas: PeliculaRaw[]; usuarios: number;
  ahora?: Date;
}

export interface Ocupacion { nombre: string; genero?: string; vendidos: number; capacidad: number; }

export interface ResumenGeneral {
  generado: Date;
  ingresos: number;
  ventasCompletadas: number;
  ventasAnuladas: number;
  montoAnulado: number;
  boletosVendidos: number;
  pedidosDulceria: number;
  usuarios: number;
  peliculas: number;
  porTipo: { boletos: number; dulceria: number; mixtas: number };
  canal: { web: { ventas: number; ingresos: number }; boleteria: { ventas: number; ingresos: number } };
  ocupacion: {
    base: 'realizadas' | 'programadas';
    total: { vendidos: number; capacidad: number };
    porPelicula: Ocupacion[];
    porSala: Ocupacion[];
    proximasBajas: { pelicula: string; sala: string; fecha: string; hora: string; vendidos: number; capacidad: number }[];
  };
  demanda: { porDia: { etiqueta: string; boletos: number }[]; porFranja: { etiqueta: string; detalle: string; boletos: number }[] };
  topPeliculas: { title: string; genre?: string; count: number; revenue: number }[];
  dulceria: { conDulceriaPct: number; gastoPromedio: number; topProductos: { name: string; quantity: number }[]; stockBajo: { name: string; stock: number }[] };
  asistencia: { usados: number; noPresentados: number; denegados: { motivo: string; cantidad: number }[]; anuladasPorCajero: { cajero: string; ventas: number; monto: number }[] };
  ultimasVentas: VentaRaw[];
}

const STOCK_BAJO = 30;
const pagado = (t: BoletoRaw) => t.status === 'ACTIVE' || t.status === 'USED';
const inicio = (fecha: string, hora: string) => {
  const [y, m, d] = String(fecha).split('-').map(Number);
  const [hh, mm] = String(hora || '00:00').split(':').map(Number);
  return new Date(y, m - 1, d, hh || 0, mm || 0);
};
/** Ventas anteriores al cambio de canal guardaban como cajero al propio cliente. */
export const esVentaWeb = (v: VentaRaw) => v.cashierName === VENTA_WEB || v.cashierName === v.username;
const suma = <T>(xs: T[], f: (x: T) => number) => xs.reduce((a, x) => a + (Number(f(x)) || 0), 0);
const agrupar = <T>(xs: T[], clave: (x: T) => string) => {
  const m = new Map<string, T[]>();
  xs.forEach(x => m.set(clave(x), [...(m.get(clave(x)) ?? []), x]));
  return m;
};

export function calcularResumen(f: Fuentes): ResumenGeneral {
  const ahora = f.ahora ?? new Date();
  const completadas = f.ventas.filter(v => v.status === 'COMPLETED');
  const anuladas = f.ventas.filter(v => v.status === 'CANCELLED');
  const boletos = f.boletos.filter(pagado);
  const pedidos = f.pedidos.filter(p => p.status === 'CONFIRMED');
  const generoDe = new Map(f.peliculas.map(p => [p.title, p.genre]));

  // ── Ocupación: sobre funciones ya realizadas; si aún no hay, sobre las programadas ──
  const vigentes = f.funciones.filter(s => s.status !== 'CANCELLED');
  const realizadas = vigentes.filter(s => inicio(s.showDate, s.showTime) <= ahora);
  const base = realizadas.length > 0 ? realizadas : vigentes;
  const ocupacionDe = (grupo: Map<string, FuncionRaw[]>, conGenero = false): Ocupacion[] =>
    [...grupo.entries()].map(([nombre, fs]) => ({
      nombre,
      genero: conGenero ? generoDe.get(nombre) : undefined,
      vendidos: suma(fs, s => s.capacity - s.availableSeats),
      capacidad: suma(fs, s => s.capacity),
    })).sort((a, b) => b.vendidos / (b.capacidad || 1) - a.vendidos / (a.capacidad || 1));
  const en72h = new Date(ahora.getTime() + 72 * 3600 * 1000);
  const proximasBajas = vigentes
    .filter(s => s.status === 'SCHEDULED')
    .filter(s => { const i = inicio(s.showDate, s.showTime); return i > ahora && i <= en72h; })
    .map(s => ({ s, pct: (s.capacity - s.availableSeats) / (s.capacity || 1) }))
    .filter(x => x.pct < 0.2)
    .sort((a, b) => a.pct - b.pct || inicio(a.s.showDate, a.s.showTime).getTime() - inicio(b.s.showDate, b.s.showTime).getTime())
    .slice(0, 6)
    .map(({ s }) => ({ pelicula: s.movieTitle, sala: s.room, fecha: s.showDate, hora: s.showTime, vendidos: s.capacity - s.availableSeats, capacidad: s.capacity }));

  // ── Demanda: boletos pagados según el día y la hora de la función ──
  const dias = ['lun', 'mar', 'mié', 'jue', 'vie', 'sáb', 'dom'];
  const porDia = dias.map(etiqueta => ({ etiqueta, boletos: 0 }));
  const franjas = [
    { etiqueta: 'Matiné', detalle: 'antes de 5 p. m.', desde: 0, boletos: 0 },
    { etiqueta: 'Tarde', detalle: '5 a 8 p. m.', desde: 17, boletos: 0 },
    { etiqueta: 'Noche', detalle: '8 a 10:30 p. m.', desde: 20, boletos: 0 },
    { etiqueta: 'Trasnoche', detalle: 'desde 10:30 p. m.', desde: 22.5, boletos: 0 },
  ];
  boletos.forEach(t => {
    const i = inicio(t.showDate, t.showTime);
    porDia[(i.getDay() + 6) % 7].boletos++;
    const h = i.getHours() + i.getMinutes() / 60;
    [...franjas].reverse().find(fr => h >= fr.desde)!.boletos++;
  });

  // ── Películas: boletos pagados ──
  const porPelicula = agrupar(boletos, t => t.movieTitle);
  const topPeliculas = [...porPelicula.entries()]
    .map(([title, ts]) => ({ title, genre: generoDe.get(title), count: ts.length, revenue: suma(ts, t => t.price) }))
    .sort((a, b) => b.count - a.count || b.revenue - a.revenue)
    .slice(0, 5);

  // ── Dulcería ──
  const conDulceria = completadas.filter(v => v.saleType === 'SNACK' || v.saleType === 'MIXED');
  const ingresoDulceria = suma(conDulceria, v => suma(v.snacks ?? [], s => s.total));
  const cantidades = new Map<string, number>();
  pedidos.forEach(p => p.items.forEach(i => cantidades.set(i.productName, (cantidades.get(i.productName) ?? 0) + i.quantity)));

  // ── Asistencia: boletos pagados de funciones que ya pasaron ──
  const pasados = boletos.filter(t => inicio(t.showDate, t.showTime) < ahora);
  const denegados = agrupar(f.accesos.filter(a => a.status === 'DENIED'), a => a.denialReason || 'Sin motivo');
  const anuladasPorCajero = [...agrupar(anuladas, v => esVentaWeb(v) ? VENTA_WEB : v.cashierName).entries()]
    .map(([cajero, vs]) => ({ cajero, ventas: vs.length, monto: suma(vs, v => v.total) }))
    .sort((a, b) => b.monto - a.monto);

  const web = completadas.filter(esVentaWeb);
  const caja = completadas.filter(v => !esVentaWeb(v));

  return {
    generado: ahora,
    ingresos: suma(completadas, v => v.total),
    ventasCompletadas: completadas.length,
    ventasAnuladas: anuladas.length,
    montoAnulado: suma(anuladas, v => v.total),
    boletosVendidos: boletos.length,
    pedidosDulceria: pedidos.length,
    usuarios: f.usuarios,
    peliculas: f.peliculas.length,
    porTipo: {
      boletos: completadas.filter(v => v.saleType === 'TICKET').length,
      dulceria: completadas.filter(v => v.saleType === 'SNACK').length,
      mixtas: completadas.filter(v => v.saleType === 'MIXED').length,
    },
    canal: {
      web: { ventas: web.length, ingresos: suma(web, v => v.total) },
      boleteria: { ventas: caja.length, ingresos: suma(caja, v => v.total) },
    },
    ocupacion: {
      base: realizadas.length > 0 ? 'realizadas' : 'programadas',
      total: { vendidos: suma(base, s => s.capacity - s.availableSeats), capacidad: suma(base, s => s.capacity) },
      porPelicula: ocupacionDe(agrupar(base, s => s.movieTitle), true).slice(0, 6),
      porSala: ocupacionDe(agrupar(base, s => s.room)),
      proximasBajas,
    },
    demanda: { porDia, porFranja: franjas.map(({ etiqueta, detalle, boletos: b }) => ({ etiqueta, detalle, boletos: b })) },
    topPeliculas,
    dulceria: {
      conDulceriaPct: completadas.length ? conDulceria.length / completadas.length : 0,
      gastoPromedio: conDulceria.length ? ingresoDulceria / conDulceria.length : 0,
      topProductos: [...cantidades.entries()].map(([name, quantity]) => ({ name, quantity }))
        .sort((a, b) => b.quantity - a.quantity).slice(0, 5),
      stockBajo: f.productos.filter(p => p.status === 'ACTIVE' && p.stock < STOCK_BAJO)
        .sort((a, b) => a.stock - b.stock).map(p => ({ name: p.name, stock: p.stock })),
    },
    asistencia: {
      usados: pasados.filter(t => t.status === 'USED').length,
      noPresentados: pasados.filter(t => t.status === 'ACTIVE').length,
      denegados: [...denegados.entries()].map(([motivo, xs]) => ({ motivo, cantidad: xs.length })).sort((a, b) => b.cantidad - a.cantidad),
      anuladasPorCajero,
    },
    ultimasVentas: [...f.ventas].sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()).slice(0, 10),
  };
}
