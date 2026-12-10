import { jsPDF } from 'jspdf';
import { ResumenGeneral, VENTA_WEB, esVentaWeb } from './informe-datos';

/**
 * Informes en PDF del panel: misma identidad que la app (marca de butaca, tipografía de
 * marquesina) pero pensados para imprimirse: fondo blanco, tinta oscura, color solo para datos.
 */

export interface FuentesInforme {
  display: string;   // Big Shoulders Display ExtraBold (TTF en base64)
  regular: string;   // Instrument Sans Regular
  semibold: string;  // Instrument Sans SemiBold
}

export interface DatosPeriodo {
  desde: string;     // YYYY-MM-DD
  hasta: string;
  generado: Date;
  resumen: { total_ventas: number; ingresos_totales: number; ticket_promedio: number; ingresos_boletos: number; ingresos_dulceria: number };
  diarios: { fecha: string; cantidad_ventas: number; ingreso_dia: number }[];
  cajeros: { cashier_name: string; ventas_realizadas: number; monto_total_vendido: number }[];
}

type RGB = [number, number, number];
const TINTA: RGB = [31, 26, 36];
const TINTA_2: RGB = [104, 94, 112];
const REGLA: RGB = [222, 216, 226];
const SUAVE: RGB = [246, 243, 247];
const TELON: RGB = [200, 16, 46];
const TELON_OSC: RGB = [160, 12, 36];
const AMBAR: RGB = [217, 145, 28];
const BARRA: RGB = [120, 104, 132];
const BARRA_CLARA: RGB = [196, 186, 204];
const ANULADA: RGB = [180, 35, 24];

/** Colores de los pósters generados, para identificar cada película por su género. */
const COLOR_GENERO: Record<string, RGB> = {
  'accion': [122, 30, 18], 'drama': [30, 37, 71], 'ciencia ficcion': [14, 59, 67], 'comedia': [233, 174, 43],
  'suspenso': [34, 38, 46], 'thriller': [34, 38, 46], 'terror': [26, 15, 18], 'animacion': [91, 42, 134], 'romance': [140, 47, 75],
};

const W = 210, H = 297, M = 18, ANCHO = W - 2 * M;

const soles = (n: number) =>
  new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN', minimumFractionDigits: 2 }).format(Number(n) || 0)
    .replace(/ /g, ' ');
const entero = (n: number) => new Intl.NumberFormat('es-PE').format(Number(n) || 0);
const fechaDe = (iso: string) => { const [y, m, d] = iso.slice(0, 10).split('-').map(Number); return new Date(y, m - 1, d); };
const fechaLarga = (d: Date) => d.toLocaleDateString('es-PE', { day: 'numeric', month: 'long', year: 'numeric' }).toLowerCase();
const diaCorto = (d: Date) => d.toLocaleDateString('es-PE', { weekday: 'short', day: 'numeric' }).replace('.', '');
const fechaHora = (d: Date) =>
  `${fechaLarga(d)}, ${d.toLocaleTimeString('es-PE', { hour: 'numeric', minute: '2-digit', hour12: true })}`;
const hora = (h: string) => { const [hh, mm] = String(h).split(':').map(Number); return new Date(2000, 0, 1, hh, mm).toLocaleTimeString('es-PE', { hour: 'numeric', minute: '2-digit', hour12: true }); };
const normal = (s: string) => (s || '').toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');

/** "1 al 7 de diciembre de 2026", "28 de noviembre al 4 de diciembre de 2026" */
export function rangoLegible(desde: string, hasta: string): string {
  const a = fechaDe(desde), b = fechaDe(hasta);
  if (desde === hasta) return fechaLarga(a);
  const mes = (d: Date) => d.toLocaleDateString('es-PE', { month: 'long' }).toLowerCase();
  if (a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth()) {
    return `${a.getDate()} al ${b.getDate()} de ${mes(b)} de ${b.getFullYear()}`;
  }
  if (a.getFullYear() === b.getFullYear()) {
    return `${a.getDate()} de ${mes(a)} al ${b.getDate()} de ${mes(b)} de ${b.getFullYear()}`;
  }
  return `${fechaLarga(a)} al ${fechaLarga(b)}`;
}

class Informe {
  pdf: jsPDF;
  y = 0;

  constructor(fuentes: FuentesInforme, private titulo: string, private generado: Date) {
    this.pdf = new jsPDF({ unit: 'mm', format: 'a4' });
    const p = this.pdf;
    p.addFileToVFS('display.ttf', fuentes.display);
    p.addFont('display.ttf', 'Display', 'normal');
    p.addFileToVFS('regular.ttf', fuentes.regular);
    p.addFont('regular.ttf', 'Texto', 'normal');
    p.addFileToVFS('semibold.ttf', fuentes.semibold);
    p.addFont('semibold.ttf', 'Texto', 'bold');
    p.setProperties({ title: titulo, creator: 'Cinesystem' });
    this.encabezado();
  }

  fuente(familia: 'Display' | 'Texto', estilo: 'normal' | 'bold', tam: number, color: RGB = TINTA) {
    this.pdf.setFont(familia, estilo);
    this.pdf.setFontSize(tam);
    this.pdf.setTextColor(...color);
  }

  encabezado() {
    const p = this.pdf;
    // Marca: una butaca de terciopelo y el nombre en letra de marquesina
    p.setFillColor(...TELON);
    p.roundedRect(M, 11.2, 3.4, 4.4, 0.9, 0.9, 'F');
    p.setFillColor(...TELON_OSC);
    p.rect(M, 14.3, 3.4, 1.3, 'F');
    this.fuente('Display', 'normal', 13);
    p.text('CINESYSTEM', M + 5.4, 15.4);
    this.fuente('Texto', 'normal', 8, TINTA_2);
    p.text(this.titulo, W - M, 15.2, { align: 'right' });
    p.setDrawColor(...REGLA);
    p.setLineWidth(0.3);
    p.line(M, 19.5, W - M, 19.5);
    this.y = 30;
  }

  /** Salta de página si no caben `alto` mm; así ningún título queda solo al pie. */
  espacio(alto: number) {
    if (this.y + alto > H - 22) {
      this.pdf.addPage();
      this.encabezado();
    }
  }

  tituloSeccion(texto: string, altoContenido: number) {
    this.espacio(12 + (altoContenido <= 120 ? altoContenido : 40));
    this.fuente('Texto', 'bold', 11);
    this.pdf.text(texto, M, this.y);
    this.y += 7;
  }

  piePaginas(textoPie: string) {
    const p = this.pdf;
    const total = p.getNumberOfPages();
    for (let i = 1; i <= total; i++) {
      p.setPage(i);
      p.setDrawColor(...REGLA);
      p.setLineWidth(0.3);
      p.line(M, H - 15, W - M, H - 15);
      this.fuente('Texto', 'normal', 7.5, TINTA_2);
      p.text(textoPie, M, H - 10);
      p.text(`Uso interno. Generado el ${fechaHora(this.generado)}`, M, H - 6.5);
      p.text(`Página ${i} de ${total}`, W - M, H - 10, { align: 'right' });
    }
  }

  /** Bloque de título del documento. */
  portada(antetitulo: string, titulo: string) {
    this.fuente('Texto', 'bold', 10, TINTA_2);
    this.pdf.text(antetitulo, M, this.y);
    this.y += 11;
    this.fuente('Display', 'normal', 30);
    const lineas = this.pdf.splitTextToSize(titulo, ANCHO);
    this.pdf.text(lineas, M, this.y);
    this.y += (lineas.length - 1) * 11 + 12;
  }

  /** Cifras clave separadas por reglas verticales, sin cajas. */
  cifras(items: { etiqueta: string; valor: string; principal?: boolean }[]) {
    const p = this.pdf;
    const top = this.y;
    const anchoPrincipal = items[0].principal ? ANCHO * 0.34 : ANCHO / items.length;
    const resto = (ANCHO - anchoPrincipal) / Math.max(items.length - 1, 1);
    let x = M;
    items.forEach((it, i) => {
      const ancho = i === 0 ? anchoPrincipal : resto;
      if (i > 0) {
        p.setDrawColor(...REGLA);
        p.line(x - 5, top - 3, x - 5, top + 15);
      }
      this.fuente('Texto', 'normal', 8, TINTA_2);
      p.text(it.etiqueta, x, top);
      this.fuente('Display', 'normal', it.principal ? 26 : 20);
      p.text(it.valor, x, top + (it.principal ? 12.5 : 11));
      x += ancho;
    });
    this.y = top + 22;
  }

  /** Barra dividida en partes con su leyenda debajo. */
  barraPartida(partes: { etiqueta: string; valor: number; texto: string; color: RGB }[]) {
    const p = this.pdf;
    const total = partes.reduce((a, b) => a + b.valor, 0) || 1;
    let x = M;
    const alto = 4;
    partes.forEach(parte => {
      const ancho = ANCHO * (parte.valor / total);
      if (ancho > 0) {
        p.setFillColor(...parte.color);
        p.rect(x, this.y, ancho, alto, 'F');
      }
      x += ancho;
    });
    this.y += alto + 6;
    x = M;
    const col = ANCHO / partes.length;
    partes.forEach(parte => {
      p.setFillColor(...parte.color);
      p.rect(x, this.y - 2.6, 2.6, 2.6, 'F');
      this.fuente('Texto', 'bold', 8.5);
      p.text(parte.etiqueta, x + 4.2, this.y);
      this.fuente('Texto', 'normal', 8.5, TINTA_2);
      p.text(`${parte.texto} (${Math.round(parte.valor / total * 100)} %)`, x + 4.2, this.y + 4.5);
      x += col;
    });
    this.y += 13;
  }

  /** Filas con barra horizontal proporcional: ranking de cajeros, películas, productos. */
  filasConBarra(filas: { nombre: string; detalle: string; valor: number; valorTexto: string; chip?: RGB }[]) {
    const p = this.pdf;
    const max = Math.max(...filas.map(f => f.valor), 1);
    const xNombre = M, xBarra = M + 62, anchoBarra = ANCHO - 62 - 30;
    filas.forEach((f, i) => {
      this.espacio(9);
      const base = this.y;
      let xTexto = xNombre;
      if (f.chip) {
        p.setFillColor(...f.chip);
        p.roundedRect(xNombre, base - 3.6, 3.2, 4.6, 0.6, 0.6, 'F');
        xTexto += 5.4;
      }
      this.fuente('Texto', 'bold', 9);
      p.text(this.pdf.splitTextToSize(f.nombre, xBarra - xTexto - 4)[0], xTexto, base);
      this.fuente('Texto', 'normal', 7.5, TINTA_2);
      p.text(f.detalle, xTexto, base + 3.8);
      p.setFillColor(...SUAVE);
      p.rect(xBarra, base - 3, anchoBarra, 3.6, 'F');
      p.setFillColor(...(i === 0 ? AMBAR : BARRA));
      p.rect(xBarra, base - 3, Math.max(anchoBarra * (f.valor / max), 0.8), 3.6, 'F');
      this.fuente('Texto', 'bold', 9);
      p.text(f.valorTexto, W - M, base, { align: 'right' });
      this.y += 8.6;
    });
    this.y += 4;
  }

  /** Columnas verticales por día; el mejor día en ámbar. */
  graficoDias(dias: { fecha: string; cantidad_ventas: number; ingreso_dia: number }[]) {
    const p = this.pdf;
    const alto = 52, top = this.y + 6, baseY = top + alto;
    const max = Math.max(...dias.map(d => Number(d.ingreso_dia) || 0), 1);
    const n = dias.length;
    const paso = ANCHO / n;
    const anchoCol = Math.min(paso * 0.62, 16);
    const etiquetarCada = n <= 14 ? 1 : Math.ceil(n / 10);
    const iMax = dias.findIndex(d => Number(d.ingreso_dia) === max);

    dias.forEach((d, i) => {
      const v = Number(d.ingreso_dia) || 0;
      const h = alto * (v / max);
      const x = M + paso * i + (paso - anchoCol) / 2;
      p.setFillColor(...(i === iMax ? AMBAR : BARRA));
      p.rect(x, baseY - h, anchoCol, h, 'F');
      if (n <= 14 || i === iMax) {
        this.fuente('Texto', 'bold', n <= 10 ? 7.5 : 6.5);
        p.text(entero(Math.round(v)), x + anchoCol / 2, baseY - h - 1.5, { align: 'center' });
      }
      if (i % etiquetarCada === 0 || i === iMax) {
        this.fuente('Texto', i === iMax ? 'bold' : 'normal', 7.5, i === iMax ? TINTA : TINTA_2);
        p.text(diaCorto(fechaDe(d.fecha)), x + anchoCol / 2, baseY + 4.5, { align: 'center' });
        if (n <= 14) {
          this.fuente('Texto', 'normal', 6.5, TINTA_2);
          p.text(`${d.cantidad_ventas} ventas`, x + anchoCol / 2, baseY + 8, { align: 'center' });
        }
      }
    });
    p.setDrawColor(...TINTA_2);
    p.setLineWidth(0.3);
    p.line(M, baseY, W - M, baseY);
    this.y = baseY + 16;

    const mejor = dias[iMax];
    this.fuente('Texto', 'normal', 8.5, TINTA_2);
    const total = dias.reduce((a, d) => a + (Number(d.ingreso_dia) || 0), 0);
    p.text(
      `Mejor día: ${fechaDe(mejor.fecha).toLocaleDateString('es-PE', { weekday: 'long', day: 'numeric', month: 'long' })}, ` +
      `${soles(mejor.ingreso_dia)} en ${mejor.cantidad_ventas} ventas. Promedio diario: ${soles(total / n)}.`,
      M, this.y);
    this.y += 12;
  }

  /** Columnas pequeñas para comparar categorías (días de la semana, franjas horarias). */
  columnas(items: { etiqueta: string; detalle?: string; valor: number; texto: string }[], x0: number, ancho: number, alto: number, top: number) {
    const p = this.pdf;
    const max = Math.max(...items.map(i => i.valor), 1);
    const paso = ancho / items.length;
    const anchoCol = Math.min(paso * 0.6, 12);
    const baseY = top + alto;
    const iMax = items.findIndex(i => i.valor === max && max > 0);
    items.forEach((it, i) => {
      const h = alto * (it.valor / max);
      const x = x0 + paso * i + (paso - anchoCol) / 2;
      p.setFillColor(...(i === iMax ? AMBAR : BARRA));
      if (h > 0) p.rect(x, baseY - h, anchoCol, h, 'F');
      this.fuente('Texto', 'bold', 7.5);
      p.text(it.texto, x + anchoCol / 2, baseY - h - 1.5, { align: 'center' });
      this.fuente('Texto', i === iMax ? 'bold' : 'normal', 7.5, i === iMax ? TINTA : TINTA_2);
      p.text(it.etiqueta, x + anchoCol / 2, baseY + 4.5, { align: 'center' });
      if (it.detalle) {
        this.fuente('Texto', 'normal', 6.3, TINTA_2);
        p.text(it.detalle, x + anchoCol / 2, baseY + 8, { align: 'center' });
      }
    });
    p.setDrawColor(...TINTA_2);
    p.setLineWidth(0.3);
    p.line(x0, baseY, x0 + ancho, baseY);
  }

  subtitulo(texto: string, x: number, y: number) {
    this.fuente('Texto', 'normal', 8.5, TINTA_2);
    this.pdf.text(texto, x, y);
  }

  /** Tabla simple: encabezado con regla, filas con regla fina, sin fondos de color. */
  tabla(columnas: { titulo: string; x: number; ancho?: number; derecha?: boolean }[],
        filas: { celdas: string[]; apagada?: boolean; colores?: (RGB | undefined)[] }[],
        pie?: { etiqueta: string; valor: string }) {
    const p = this.pdf;
    const encabezado = () => {
      this.fuente('Texto', 'bold', 7.5, TINTA_2);
      columnas.forEach(c => p.text(c.titulo, c.derecha ? c.x : c.x, this.y, c.derecha ? { align: 'right' } : undefined));
      this.y += 2.5;
      p.setDrawColor(...TINTA_2);
      p.setLineWidth(0.3);
      p.line(M, this.y, W - M, this.y);
      this.y += 5;
    };
    encabezado();
    filas.forEach(f => {
      if (this.y + 7 > H - 24) { p.addPage(); this.encabezado(); encabezado(); }
      f.celdas.forEach((texto, i) => {
        const c = columnas[i];
        const color = f.colores?.[i] ?? (f.apagada ? TINTA_2 : TINTA);
        this.fuente('Texto', i === f.celdas.length - 1 ? 'bold' : 'normal', 8.5, color);
        const t = c.ancho ? p.splitTextToSize(texto, c.ancho)[0] : texto;
        p.text(t, c.x, this.y, c.derecha ? { align: 'right' } : undefined);
      });
      if (f.apagada) {   // ventas anuladas: total tachado
        const ult = columnas[columnas.length - 1];
        const w = p.getTextWidth(f.celdas[f.celdas.length - 1]);
        p.setDrawColor(...TINTA_2);
        p.setLineWidth(0.25);
        p.line(ult.x - w, this.y - 1.1, ult.x, this.y - 1.1);
      }
      this.y += 2.3;
      p.setDrawColor(...REGLA);
      p.setLineWidth(0.2);
      p.line(M, this.y, W - M, this.y);
      this.y += 4.3;
    });
    if (pie) {
      this.y += 1;
      this.fuente('Texto', 'bold', 9);
      p.text(pie.etiqueta, M, this.y);
      p.text(pie.valor, W - M, this.y, { align: 'right' });
      this.y += 8;
    }
  }
}

// ─────────────────────────────────────────────────────────────
export function informePeriodo(fuentes: FuentesInforme, d: DatosPeriodo): jsPDF {
  const inf = new Informe(fuentes, 'Informe de ventas', d.generado);
  const r = d.resumen;
  inf.portada('Informe de ventas', rangoLegible(d.desde, d.hasta));

  inf.cifras([
    { etiqueta: 'Ingresos', valor: soles(r.ingresos_totales), principal: true },
    { etiqueta: 'Ventas completadas', valor: entero(r.total_ventas) },
    { etiqueta: 'Ticket promedio', valor: soles(r.ticket_promedio) },
  ]);
  inf.barraPartida([
    { etiqueta: 'Boletos', valor: Number(r.ingresos_boletos) || 0, texto: soles(r.ingresos_boletos), color: BARRA },
    { etiqueta: 'Dulcería', valor: Number(r.ingresos_dulceria) || 0, texto: soles(r.ingresos_dulceria), color: AMBAR },
  ]);

  if (d.diarios.length > 0 && d.diarios.length <= 62) {
    inf.tituloSeccion('Ingresos por día', 80);
    inf.graficoDias(d.diarios);
  }

  if (d.cajeros.length > 0) {
    inf.tituloSeccion('Ventas por cajero', d.cajeros.length * 10);
    inf.filasConBarra(d.cajeros.map(c => ({
      nombre: c.cashier_name,
      detalle: `${entero(c.ventas_realizadas)} ${c.ventas_realizadas === 1 ? 'venta' : 'ventas'}`,
      valor: Number(c.monto_total_vendido) || 0,
      valorTexto: soles(c.monto_total_vendido),
    })));
  }

  if (d.diarios.length > 14) {
    inf.tituloSeccion('Detalle por día', d.diarios.length * 7);
    inf.tabla(
      [{ titulo: 'Día', x: M }, { titulo: 'Ventas', x: M + 80 }, { titulo: 'Ingreso', x: W - M, derecha: true }],
      d.diarios.map(x => ({
        celdas: [
          fechaDe(x.fecha).toLocaleDateString('es-PE', { weekday: 'long', day: 'numeric', month: 'long' }),
          entero(x.cantidad_ventas), soles(x.ingreso_dia)],
      })),
      { etiqueta: 'Total del período', valor: soles(r.ingresos_totales) });
  }

  inf.piePaginas(`Cinesystem, informe de ventas del ${rangoLegible(d.desde, d.hasta)}`);
  return inf.pdf;
}

const TIPO: Record<string, string> = { TICKET: 'Boletos', SNACK: 'Dulcería', MIXED: 'Boletos y dulcería' };

const pct = (a: number, b: number) => `${b ? Math.round(a / b * 100) : 0} %`;
const plural = (n: number, uno: string, varios: string) => `${entero(n)} ${n === 1 ? uno : varios}`;

export function informeGeneral(fuentes: FuentesInforme, d: ResumenGeneral): jsPDF {
  const inf = new Informe(fuentes, 'Resumen general', d.generado);
  const p = inf.pdf;
  inf.portada('Resumen general', `Al ${fechaLarga(d.generado)}`);

  inf.cifras([
    { etiqueta: 'Ingresos', valor: soles(d.ingresos), principal: true },
    { etiqueta: 'Ventas completadas', valor: entero(d.ventasCompletadas) },
    { etiqueta: 'Boletos vendidos', valor: entero(d.boletosVendidos) },
    { etiqueta: 'Ticket promedio', valor: soles(d.ventasCompletadas ? d.ingresos / d.ventasCompletadas : 0) },
  ]);
  inf.subtitulo(
    `${plural(d.pedidosDulceria, 'pedido de dulcería pagado', 'pedidos de dulcería pagados')}, ` +
    `${plural(d.ventasAnuladas, 'venta anulada', 'ventas anuladas')}, ${plural(d.peliculas, 'película', 'películas')} ` +
    `y ${plural(d.usuarios, 'usuario registrado', 'usuarios registrados')}.`, M, inf.y);
  inf.y += 12;

  // ── Tipo y canal ──
  inf.tituloSeccion('Ventas por tipo', 26);
  inf.barraPartida([
    { etiqueta: 'Solo boletos', valor: d.porTipo.boletos, texto: plural(d.porTipo.boletos, 'venta', 'ventas'), color: BARRA },
    { etiqueta: 'Solo dulcería', valor: d.porTipo.dulceria, texto: plural(d.porTipo.dulceria, 'venta', 'ventas'), color: AMBAR },
    { etiqueta: 'Boletos y dulcería', valor: d.porTipo.mixtas, texto: plural(d.porTipo.mixtas, 'venta', 'ventas'), color: BARRA_CLARA },
  ]);
  inf.tituloSeccion('Ventas por canal', 26);
  inf.barraPartida([
    { etiqueta: 'Boletería', valor: d.canal.boleteria.ingresos, texto: `${soles(d.canal.boleteria.ingresos)} en ${plural(d.canal.boleteria.ventas, 'venta', 'ventas')}`, color: BARRA },
    { etiqueta: 'Web', valor: d.canal.web.ingresos, texto: `${soles(d.canal.web.ingresos)} en ${plural(d.canal.web.ventas, 'venta', 'ventas')}`, color: AMBAR },
  ]);

  // ── Ocupación ──
  const oc = d.ocupacion;
  if (oc.total.capacidad > 0) {
    inf.tituloSeccion('Ocupación de salas', 30 + oc.porPelicula.length * 8.6);
    inf.subtitulo(
      `${pct(oc.total.vendidos, oc.total.capacidad)} de los asientos vendidos (${entero(oc.total.vendidos)} de ${entero(oc.total.capacidad)}) ` +
      (oc.base === 'realizadas' ? 'en las funciones ya realizadas.' : 'en las funciones programadas, que aún no se realizan.'),
      M, inf.y);
    inf.y += 8;
    inf.filasConBarra(oc.porPelicula.map(o => ({
      nombre: o.nombre, detalle: `${entero(o.vendidos)} de ${entero(o.capacidad)} asientos`,
      valor: o.vendidos / (o.capacidad || 1), valorTexto: pct(o.vendidos, o.capacidad),
      chip: COLOR_GENERO[normal(o.genero || '')] ?? BARRA,
    })));
    if (oc.porSala.length > 0) {
      inf.tituloSeccion('Por sala', oc.porSala.length * 8.6);
      inf.filasConBarra(oc.porSala.map(o => ({
        nombre: o.nombre, detalle: `${entero(o.vendidos)} de ${entero(o.capacidad)} asientos`,
        valor: o.vendidos / (o.capacidad || 1), valorTexto: pct(o.vendidos, o.capacidad),
      })));
    }
    if (oc.proximasBajas.length > 0) {
      inf.tituloSeccion('Próximas funciones con poca venta', oc.proximasBajas.length * 6.6 + 20);
      inf.subtitulo('Funciones de las próximas 72 horas con menos del 20 % de asientos vendidos.', M, inf.y);
      inf.y += 7;
      inf.tabla(
        [{ titulo: 'Película', x: M, ancho: 62 }, { titulo: 'Sala', x: M + 66 }, { titulo: 'Función', x: M + 96 },
         { titulo: 'Vendidos', x: W - M, derecha: true }],
        oc.proximasBajas.map(f => ({
          celdas: [f.pelicula, f.sala,
            `${fechaDe(f.fecha).toLocaleDateString('es-PE', { weekday: 'short', day: 'numeric', month: 'short' }).replace(/\./g, '')}, ` +
            `${hora(f.hora)}`,
            `${f.vendidos} de ${f.capacidad}`],
        })));
      inf.y += 6;
    }
  }

  // ── Demanda ──
  const totalBoletos = d.demanda.porDia.reduce((a, x) => a + x.boletos, 0);
  if (totalBoletos > 0) {
    inf.tituloSeccion('Cuándo se vende', 62);
    const top = inf.y + 2;
    inf.subtitulo('Boletos por día de la función', M, top);
    inf.subtitulo('Boletos por horario de la función', M + ANCHO / 2 + 6, top);
    inf.columnas(d.demanda.porDia.map(x => ({ etiqueta: x.etiqueta, valor: x.boletos, texto: entero(x.boletos) })),
      M, ANCHO / 2 - 6, 34, top + 8);
    inf.columnas(d.demanda.porFranja.map(x => ({ etiqueta: x.etiqueta, detalle: x.detalle, valor: x.boletos, texto: entero(x.boletos) })),
      M + ANCHO / 2 + 6, ANCHO / 2 - 6, 34, top + 8);
    inf.y = top + 8 + 34 + 16;
  }

  // ── Películas ──
  if (d.topPeliculas.length > 0) {
    inf.tituloSeccion('Películas más vendidas', d.topPeliculas.length * 8.6);
    inf.filasConBarra(d.topPeliculas.map(m => ({
      nombre: m.title,
      detalle: `${soles(m.revenue)}${m.genre ? `, ${m.genre}` : ''}`,
      valor: m.count, valorTexto: plural(m.count, 'boleto', 'boletos'),
      chip: COLOR_GENERO[normal(m.genre || '')] ?? BARRA,
    })));
  }

  // ── Dulcería ──
  const du = d.dulceria;
  inf.tituloSeccion('Dulcería', 30 + du.topProductos.length * 8.6);
  inf.cifras([
    { etiqueta: 'Ventas que incluyen dulcería', valor: pct(du.conDulceriaPct, 1) },
    { etiqueta: 'Gasto promedio en dulcería', valor: soles(du.gastoPromedio) },
    { etiqueta: 'Pedidos pagados', valor: entero(d.pedidosDulceria) },
  ]);
  if (du.topProductos.length > 0) {
    inf.filasConBarra(du.topProductos.map(x => ({
      nombre: x.name, detalle: '', valor: x.quantity, valorTexto: plural(x.quantity, 'unidad', 'unidades'),
    })));
  }
  inf.espacio(10);
  if (du.stockBajo.length > 0) {
    inf.fuente('Texto', 'bold', 8.5, ANULADA);
    p.text('Stock bajo:', M, inf.y);
    inf.fuente('Texto', 'normal', 8.5);
    const lista = du.stockBajo.map(x => `${x.name} (${plural(x.stock, 'unidad', 'unidades')})`).join(', ');
    const lineas = p.splitTextToSize(lista + '.', ANCHO - 20);
    p.text(lineas, M + 18, inf.y);
    inf.y += lineas.length * 4 + 8;
  } else {
    inf.subtitulo('Ningún producto activo tiene stock bajo.', M, inf.y);
    inf.y += 10;
  }

  // ── Asistencia y anulaciones ──
  const as = d.asistencia;
  const pasados = as.usados + as.noPresentados;
  const totalDenegados = as.denegados.reduce((a, x) => a + x.cantidad, 0);
  inf.tituloSeccion('Asistencia y anulaciones', 40);
  inf.cifras([
    { etiqueta: 'Asistencia', valor: pct(as.usados, pasados) },
    { etiqueta: 'No se presentaron', valor: entero(as.noPresentados) },
    { etiqueta: 'Accesos denegados', valor: entero(totalDenegados) },
    { etiqueta: 'Monto anulado', valor: soles(d.montoAnulado) },
  ]);
  inf.subtitulo(pasados > 0
    ? `De ${plural(pasados, 'boleto pagado', 'boletos pagados')} para funciones que ya pasaron, ${entero(as.usados)} ingresaron a la sala.`
    : 'Todavía no hay funciones pasadas con boletos vendidos.', M, inf.y);
  inf.y += 10;
  if (as.denegados.length > 0) {
    inf.tituloSeccion('Accesos denegados por motivo', as.denegados.length * 8.6);
    inf.filasConBarra(as.denegados.map(x => ({ nombre: x.motivo, detalle: '', valor: x.cantidad, valorTexto: plural(x.cantidad, 'vez', 'veces') })));
  }
  if (as.anuladasPorCajero.length > 0) {
    inf.tituloSeccion('Ventas anuladas por cajero', as.anuladasPorCajero.length * 8.6);
    inf.filasConBarra(as.anuladasPorCajero.map(x => ({
      nombre: x.cajero, detalle: plural(x.ventas, 'venta', 'ventas'), valor: x.monto, valorTexto: soles(x.monto),
    })));
  }

  // ── Últimas ventas ──
  if (d.ultimasVentas.length > 0) {
    inf.tituloSeccion('Últimas ventas', d.ultimasVentas.length * 6.6 + 18);
    const completadas = d.ultimasVentas.filter(v => v.status !== 'CANCELLED');
    inf.tabla(
      [
        { titulo: 'N.º', x: M }, { titulo: 'Fecha', x: M + 12 }, { titulo: 'Cliente', x: M + 52, ancho: 28 },
        { titulo: 'Cajero', x: M + 82, ancho: 24 }, { titulo: 'Tipo', x: M + 108, ancho: 26 },
        { titulo: 'Estado', x: M + 136 }, { titulo: 'Total', x: W - M, derecha: true },
      ],
      d.ultimasVentas.map(v => {
        const anulada = v.status === 'CANCELLED';
        const f = new Date(v.createdAt);
        return {
          celdas: [String(v.id),
            `${f.toLocaleDateString('es-PE', { day: 'numeric', month: 'short' }).replace('.', '')}, ${f.toLocaleTimeString('es-PE', { hour: 'numeric', minute: '2-digit', hour12: true })}`,
            v.username, esVentaWeb(v) ? VENTA_WEB : v.cashierName, TIPO[v.saleType] ?? v.saleType, anulada ? 'Anulada' : 'Completada', soles(v.total)],
          apagada: anulada,
          colores: [undefined, undefined, undefined, undefined, undefined, anulada ? ANULADA : undefined, undefined],
        };
      }),
      { etiqueta: `Total de ${plural(completadas.length, 'venta completada', 'ventas completadas')}`, valor: soles(completadas.reduce((a, v) => a + Number(v.total), 0)) });
  }

  inf.piePaginas('Cinesystem, resumen general');
  return inf.pdf;
}
