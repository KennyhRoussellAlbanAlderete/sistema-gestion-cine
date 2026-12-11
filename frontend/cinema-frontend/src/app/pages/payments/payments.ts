import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { SidebarComponent } from '../../shared/sidebar/sidebar';
import { Pago, PaymentService } from '../../core/services/payment.service';
import { EstadoPipe, FechaPipe } from '../../shared/pipes/formato';
import { PaginadorComponent, TablaPaginada } from '../../shared/tabla/tabla';

/** Agrupa los estados en lo que soporte necesita mirar. */
function grupo(p: Pago): string {
  switch (p.estado) {
    case 'APROBADO': return 'cobrado';
    case 'REEMBOLSADO': return 'devuelto';
    case 'CANCELADO':
    case 'EXPIRADO': return 'sin-cobro';
    default: return 'en-curso';   // PENDIENTE, PROCESANDO, REEMBOLSO_PENDIENTE
  }
}

const HORA = new Intl.DateTimeFormat('es-PE', { hour: 'numeric', minute: '2-digit', hour12: true });

@Component({
  selector: 'app-payments',
  standalone: true,
  imports: [CommonModule, FormsModule, SidebarComponent, PaginadorComponent, EstadoPipe, FechaPipe],
  templateUrl: './payments.html',
  styleUrl: './payments.css'
})
export class PaymentsComponent implements OnInit {

  pagos: Pago[] = [];
  cargando = true;
  proveedor = '';
  alerta = '';
  tipoAlerta = '';
  reintentando: number | null = null;

  tabla = new TablaPaginada<Pago>(
    p => `${p.id} ${p.username} ${p.descripcion} ${p.pagoExternoId ?? ''} ${p.saleId ?? ''} ${p.metodo ?? ''}`,
    grupo, 15);

  readonly filtros = [
    { valor: '', etiqueta: 'Todos' },
    { valor: 'cobrado', etiqueta: 'Cobrados' },
    { valor: 'en-curso', etiqueta: 'En curso' },
    { valor: 'devuelto', etiqueta: 'Devueltos' },
    { valor: 'sin-cobro', etiqueta: 'Sin cobro' },
  ];

  constructor(private service: PaymentService, private cdr: ChangeDetectorRef) {}

  ngOnInit(): void {
    this.cargar();
    this.service.proveedor().subscribe({
      next: r => { this.proveedor = r.proveedor === 'MERCADOPAGO' ? 'Mercado Pago (prueba)' : 'Pasarela de prueba'; this.cdr.detectChanges(); },
      error: () => {}
    });
  }

  cargar(): void {
    this.service.listar().subscribe({
      next: (p) => {
        this.pagos = p;
        this.tabla.datos = p;
        this.cargando = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.cargando = false;
        this.mostrar('No se pudieron cargar los pagos', 'danger');
      }
    });
  }

  get cobrado(): number {
    return this.suma(p => p.estado === 'APROBADO');
  }

  get devuelto(): number {
    return this.suma(p => p.estado === 'REEMBOLSADO');
  }

  get porResolver(): number {
    return this.pagos.filter(p => ['PROCESANDO', 'REEMBOLSO_PENDIENTE'].includes(p.estado)).length;
  }

  get tasaRechazo(): string {
    const intentos = this.pagos.reduce((n, p) => n + p.intentosRechazados + (p.pagadoEn ? 1 : 0), 0);
    const rechazos = this.pagos.reduce((n, p) => n + p.intentosRechazados, 0);
    return intentos === 0 ? '—' : Math.round(rechazos / intentos * 100) + '%';
  }

  puedeReintentar(p: Pago): boolean {
    return ['PENDIENTE', 'PROCESANDO', 'REEMBOLSO_PENDIENTE'].includes(p.estado);
  }

  /** Lo que soporte necesita leer de cada pago, en una línea. */
  nota(p: Pago): string {
    if (p.estado === 'REEMBOLSADO' || p.estado === 'REEMBOLSO_PENDIENTE') return p.motivoReembolso ?? '';
    const rechazos = p.intentosRechazados > 0
      ? `${p.intentosRechazados} intento${p.intentosRechazados > 1 ? 's' : ''} rechazado${p.intentosRechazados > 1 ? 's' : ''}` : '';
    if (p.estado === 'APROBADO') return rechazos ? `Aprobado tras ${rechazos}` : '';
    return [p.detalle, rechazos].filter(Boolean).join('; ');
  }

  hora(valor: string): string {
    const d = new Date(valor);
    return isNaN(d.getTime()) ? '' : HORA.format(d);
  }

  badge(estado: string): string {
    switch (estado) {
      case 'APROBADO': return 'badge-success';
      case 'REEMBOLSADO': return 'badge-info';
      case 'PENDIENTE':
      case 'PROCESANDO':
      case 'REEMBOLSO_PENDIENTE': return 'badge-warning';
      default: return 'badge-muted';
    }
  }

  reintentar(p: Pago): void {
    this.reintentando = p.id;
    this.service.reintentar(p.id).subscribe({
      next: (r) => {
        this.reintentando = null;
        this.mostrar(`Pago ${p.id}: ${new EstadoPipe().transform(r.estado).toLowerCase()}`, 'success');
        this.cargar();
      },
      error: (err) => {
        this.reintentando = null;
        this.mostrar(err?.error?.error || 'No se pudo reintentar', 'danger');
      }
    });
  }

  private suma(f: (p: Pago) => boolean): number {
    return this.pagos.filter(f).reduce((s, p) => s + Number(p.monto), 0);
  }

  private mostrar(mensaje: string, tipo: string): void {
    this.alerta = mensaje;
    this.tipoAlerta = tipo;
    this.cdr.detectChanges();
    setTimeout(() => { this.alerta = ''; this.cdr.detectChanges(); }, 4000);
  }
}
