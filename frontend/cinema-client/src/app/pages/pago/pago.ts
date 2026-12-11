import { Component, OnDestroy, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { NavbarComponent } from '../../shared/navbar/navbar';
import { Pago, PaymentService } from '../../core/services/payment.service';

interface TarjetaEjemplo {
  etiqueta: string;
  titular: string;
  numero: string;
}

/**
 * Pantalla de pago. Con la pasarela de prueba el formulario está aquí mismo; con Mercado Pago el
 * cliente paga en su pestaña y esta página consulta el estado hasta que el pago se resuelve.
 */
@Component({
  selector: 'app-pago',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, NavbarComponent],
  templateUrl: './pago.html',
  styleUrl: './pago.css'
})
export class PagoComponent implements OnInit, OnDestroy {

  pago: Pago | null = null;
  cargando = true;
  enviando = false;
  error = '';
  /** Mercado Pago: el cliente ya abrió la pestaña de pago. */
  abrioPasarela = false;

  // Formulario de la pasarela de prueba
  numero = '';
  titular = '';
  vence = '';
  cvv = '';

  readonly ejemplos: TarjetaEjemplo[] = [
    { etiqueta: 'Aprobada', titular: 'APRO', numero: '4009 1753 3280 6176' },
    { etiqueta: 'Fondos insuficientes', titular: 'FUND', numero: '4009 1753 3280 6176' },
    { etiqueta: 'Rechazada por el banco', titular: 'OTHE', numero: '5031 7557 3453 0604' },
  ];

  restante = 0;
  private reloj: any = null;
  private sondeo: any = null;
  private paymentIdRetorno: string | null = null;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private pagos: PaymentService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    // Mercado Pago vuelve con ?payment_id=...; se usa para confirmar ese intento en particular
    this.paymentIdRetorno = this.route.snapshot.queryParamMap.get('payment_id');
    this.consultar(id);
    this.reloj = setInterval(() => this.tic(), 1000);
  }

  ngOnDestroy(): void {
    clearInterval(this.reloj);
    clearTimeout(this.sondeo);
  }

  get esPrueba(): boolean {
    return this.pago?.proveedor === 'SIMULADO';
  }

  get pendiente(): boolean {
    return this.pago?.estado === 'PENDIENTE';
  }

  get pagado(): boolean {
    return this.pago?.estado === 'APROBADO';
  }

  /** Devuelto sin que se emitiera la compra (la venta anulada después se ve en Mis boletos). */
  get devuelto(): boolean {
    return !!this.pago && ['REEMBOLSADO', 'REEMBOLSO_PENDIENTE'].includes(this.pago.estado) && !this.pago.saleId;
  }

  get rechazado(): boolean {
    return this.pendiente && (this.pago?.intentosRechazados ?? 0) > 0 && !!this.pago?.detalle;
  }

  get minutos(): string {
    return String(Math.floor(this.restante / 60));
  }

  get segundos(): string {
    return String(this.restante % 60).padStart(2, '0');
  }

  get marca(): string {
    const d = this.numero.replace(/\D/g, '');
    if (d.startsWith('4')) return 'visa';
    if (/^5[1-5]/.test(d) || /^2[2-7]/.test(d)) return 'mastercard';
    if (/^3[47]/.test(d)) return 'amex';
    return '';
  }

  get formularioCompleto(): boolean {
    const d = this.numero.replace(/\D/g, '');
    return d.length >= 15 && this.titular.trim().length > 0
      && /^\d{2}\/\d{2}$/.test(this.vence) && /^\d{3,4}$/.test(this.cvv);
  }

  usarEjemplo(e: TarjetaEjemplo): void {
    this.numero = e.numero;
    this.titular = e.titular;
    this.vence = '11/30';
    this.cvv = '123';
  }

  formatearNumero(valor: string): void {
    const d = valor.replace(/\D/g, '').slice(0, 16);
    this.numero = d.replace(/(\d{4})(?=\d)/g, '$1 ');
  }

  formatearVence(valor: string): void {
    const d = valor.replace(/\D/g, '').slice(0, 4);
    this.vence = d.length > 2 ? d.slice(0, 2) + '/' + d.slice(2) : d;
  }

  pagarConPrueba(): void {
    if (!this.pago || !this.formularioCompleto || this.enviando) return;
    this.enviando = true;
    this.error = '';
    const digitos = this.numero.replace(/\D/g, '');
    this.pagos.pagarConPasarelaDePrueba(this.pago.id, {
      titular: this.titular,
      ultimos4: digitos.slice(-4),
      marca: this.marca || 'tarjeta'
    }).subscribe({
      next: (p) => {
        this.enviando = false;
        this.actualizar(p);
        if (this.rechazado) this.cvv = '';
      },
      error: (err) => {
        this.enviando = false;
        this.error = err?.error?.error || 'No se pudo procesar el pago. Intenta de nuevo.';
        this.consultar(this.pago!.id);
      }
    });
  }

  abrirMercadoPago(): void {
    this.abrioPasarela = true;
    this.programarSondeo(3000);
  }

  cancelar(): void {
    if (!this.pago || this.enviando) return;
    this.enviando = true;
    this.pagos.cancelar(this.pago.id).subscribe({
      next: () => this.router.navigate(['/home']),
      error: (err) => {
        this.enviando = false;
        this.error = err?.error?.error || 'No se pudo cancelar el pago.';
        this.consultar(this.pago!.id);
      }
    });
  }

  private consultar(id: number): void {
    this.pagos.consultar(id, this.paymentIdRetorno).subscribe({
      next: (p) => {
        this.paymentIdRetorno = null;
        this.cargando = false;
        this.actualizar(p);
      },
      error: (err) => {
        this.cargando = false;
        this.error = err?.status === 404 || err?.status === 403
          ? 'No encontramos este pago.'
          : 'No se pudo consultar el pago. Revisa tu conexión.';
        this.cdr.detectChanges();
        if (this.pago) this.programarSondeo(5000);
      }
    });
  }

  private actualizar(p: Pago): void {
    this.pago = p;
    this.calcularRestante();
    clearTimeout(this.sondeo);
    // Mientras la pasarela o el sistema no terminen, se vuelve a consultar
    if (p.estado === 'PROCESANDO' || (p.estado === 'PENDIENTE' && !this.esPrueba)) {
      this.programarSondeo(this.abrioPasarela || p.estado === 'PROCESANDO' ? 3000 : 6000);
    }
    this.cdr.detectChanges();
  }

  private programarSondeo(ms: number): void {
    clearTimeout(this.sondeo);
    this.sondeo = setTimeout(() => this.pago && this.consultar(this.pago.id), ms);
  }

  private tic(): void {
    if (!this.pago || !this.pendiente) return;
    this.calcularRestante();
    if (this.restante === 0) {
      clearInterval(this.reloj);
      this.consultar(this.pago.id);   // el servidor lo da por vencido y libera los asientos
    }
    this.cdr.detectChanges();
  }

  private calcularRestante(): void {
    if (!this.pago) return;
    const vence = new Date(this.pago.venceEn).getTime();
    this.restante = Math.max(0, Math.floor((vence - Date.now()) / 1000));
  }
}
