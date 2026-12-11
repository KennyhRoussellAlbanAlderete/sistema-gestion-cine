import { Pipe, PipeTransform } from '@angular/core';

/**
 * Formatos de presentación en español de Perú. Las fechas 'YYYY-MM-DD' se interpretan
 * como fecha local (no UTC) para que no se corran un día.
 */

function aFecha(valor: string | Date | null | undefined): Date | null {
  if (!valor) return null;
  if (valor instanceof Date) return valor;
  const soloFecha = /^(\d{4})-(\d{2})-(\d{2})$/.exec(valor);
  if (soloFecha) {
    return new Date(+soloFecha[1], +soloFecha[2] - 1, +soloFecha[3]);
  }
  const d = new Date(valor);
  return isNaN(d.getTime()) ? null : d;
}

const FMT_FECHA = new Intl.DateTimeFormat('es-PE', { weekday: 'short', day: 'numeric', month: 'short' });
const FMT_FECHA_LARGA = new Intl.DateTimeFormat('es-PE', { day: 'numeric', month: 'short', year: 'numeric' });
const FMT_HORA = new Intl.DateTimeFormat('es-PE', { hour: 'numeric', minute: '2-digit', hour12: true });

/** '2026-12-10' → 'mié, 10 dic'. Con 'larga': '10 dic 2026'. */
@Pipe({ name: 'fecha', standalone: true })
export class FechaPipe implements PipeTransform {
  transform(valor: string | Date | null | undefined, formato: 'corta' | 'larga' = 'corta'): string {
    const d = aFecha(valor);
    if (!d) return valor ? String(valor) : '';
    // Espacios no separables: la fecha no se parte en dos líneas dentro de las tablas.
    return (formato === 'larga' ? FMT_FECHA_LARGA : FMT_FECHA).format(d).replace(/\./g, '').replace(/\s/g, '\u00a0');
  }
}

/** '15:30:00' → '3:30 p. m.' */
@Pipe({ name: 'hora', standalone: true })
export class HoraPipe implements PipeTransform {
  transform(valor: string | null | undefined): string {
    if (!valor) return '';
    const m = /^(\d{1,2}):(\d{2})/.exec(valor);
    if (!m) return valor;
    return FMT_HORA.format(new Date(2000, 0, 1, +m[1], +m[2])).replace(/\s/g, '\u00a0');
  }
}

const ESTADOS: Record<string, string> = {
  ACTIVE: 'Activo',
  INACTIVE: 'Inactivo',
  RESERVED: 'Pendiente de pago',
  USED: 'Usado',
  CANCELLED: 'Cancelado',
  PENDING: 'Pendiente',
  CONFIRMED: 'Confirmado',
  COMPLETED: 'Completada',
  SCHEDULED: 'Programada',
  FINISHED: 'Finalizada',
  GRANTED: 'Permitido',
  DENIED: 'Denegado',
  CREATE: 'Creación',
  UPDATE: 'Modificación',
  DELETE: 'Eliminación',
  TICKET: 'Boletos',
  SNACK: 'Dulcería',
  MIXED: 'Boletos y dulcería',
  PENDIENTE: 'Pendiente',
  PROCESANDO: 'Emitiendo venta',
  APROBADO: 'Aprobado',
  CANCELADO: 'Cancelado',
  EXPIRADO: 'Vencido',
  REEMBOLSADO: 'Devuelto',
  REEMBOLSO_PENDIENTE: 'Devolución pendiente',
};

/** Traduce los estados que envía el backend (ACTIVE, CANCELLED...) para mostrarlos. */
@Pipe({ name: 'estado', standalone: true })
export class EstadoPipe implements PipeTransform {
  transform(valor: string | null | undefined): string {
    if (!valor) return '';
    return ESTADOS[valor.toUpperCase()] ?? valor;
  }
}

const ROLES: Record<string, string> = {
  ADMIN: 'Administrador',
  CASHIER: 'Cajero',
  DOORMAN: 'Portero',
  CLIENT: 'Cliente',
};

/** 'ROLE_ADMIN' o 'ADMIN' → 'Administrador' */
@Pipe({ name: 'rol', standalone: true })
export class RolPipe implements PipeTransform {
  transform(valor: string | null | undefined): string {
    if (!valor) return '';
    const clave = valor.toUpperCase().replace(/^ROLE_/, '');
    return ROLES[clave] ?? clave;
  }
}

export const FORMATO_PIPES = [FechaPipe, HoraPipe, EstadoPipe, RolPipe] as const;
