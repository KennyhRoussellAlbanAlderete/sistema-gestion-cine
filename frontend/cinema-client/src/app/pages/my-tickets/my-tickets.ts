import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { NavbarComponent } from '../../shared/navbar/navbar';
import { RouterModule } from '@angular/router';
import { SnackService } from '../../core/services/snack.service';
import { SnackOrder } from '../../models/snack.model';
import { TicketService } from '../../core/services/ticket.service';
import { AuthService } from '../../core/services/auth.service';
import { UserService } from '../../core/services/user.service';
import { Ticket } from '../../models/ticket.model';
import { FechaPipe, HoraPipe, EstadoPipe } from '../../shared/pipes/formato';

@Component({
  selector: 'app-my-tickets',
  standalone: true,
  imports: [FechaPipe, HoraPipe, EstadoPipe, CommonModule, NavbarComponent, RouterModule],
  templateUrl: './my-tickets.html',
  styleUrl: './my-tickets.css'
})
export class MyTicketsComponent implements OnInit {

  tickets: Ticket[] = [];
  loading = true;
  alertMessage = '';
  alertType = '';

  // ── Órdenes dulcería ──
  snackOrders: SnackOrder[] = [];
  loadingOrders = false;

  // CONFIRMED = pedido pagado: antes quedaba fuera de la lista y "desaparecía" tras la compra.
  get activeOrders():    SnackOrder[] { return this.snackOrders.filter(o => o.status === 'PENDING' || o.status === 'CONFIRMED'); }
  get cancelledOrders(): SnackOrder[] { return this.snackOrders.filter(o => o.status === 'CANCELLED'); }

  loadSnackOrders(): void {
    const userId = this.authService.getUserId();
    if (!userId) return;
    this.loadingOrders = true;
    this.snackService.getMyOrders(userId).subscribe({
      next: (data: SnackOrder[]) => {
        this.snackOrders = data.reverse();
        this.loadingOrders = false;
        this.cdr.detectChanges();
      },
      error: () => { this.loadingOrders = false; this.cdr.detectChanges(); }
    });
  }

  openOrderQr(order: SnackOrder): void {
    this.qrTicket = null;
    this.showQrModal = true;
    this.qrCodeData = '';
    this.qrOrderId = order.id;
    setTimeout(() => this.generateOrderQR(order.id), 80);
  }

  qrOrderId: number = 0;

  generateOrderQR(orderId: number): void {
    try {
      const qrGen = (window as any).qrcode;
      if (!qrGen) return;
      const qr = qrGen(0, 'M');
      qr.addData(`CINESYSTEM-ORDER-${orderId}`);
      qr.make();
      this.qrCodeData = qr.createDataURL(6, 1);
      this.cdr.detectChanges();
    } catch (e) { console.warn('QR error:', e); }
  }

  // ── Confirm modal ──
  showConfirm    = false;
  confirmTitle   = '';
  confirmMsg     = '';
  confirmIcon    = 'ti-alert-triangle';
  confirmAction: (() => void) | null = null;

  // ── QR modal ──
  showQrModal  = false;
  qrTicket: Ticket | null = null;
  qrCodeData   = '';

  constructor(
    private ticketService: TicketService,
    private snackService: SnackService,
    private authService: AuthService,
    private userService: UserService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void { this.loadTickets(); this.loadSnackOrders(); }

  loadTickets(): void {
    this.loading = true;
    const userId = this.authService.getUserId();
    if (!userId || userId === 0) {
      // Sesión iniciada antes de que el login devolviera el id: se resuelve con el propio usuario.
      this.userService.getByUsername(this.authService.getUsername()).subscribe({
        next: (user: any) => {
          this.authService.setUserId(user.id);
          this.loadTickets();
        },
        error: () => { this.loading = false; this.showAlert('Error al cargar boletos', 'danger'); this.cdr.detectChanges(); }
      });
      return;
    }
    this.ticketService.getByUser(userId).subscribe({
      next: (data: any[]) => {
        this.tickets = data;
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.loading = false;
        this.showAlert('Error al cargar boletos', 'danger');
        this.cdr.detectChanges();
      }
    });
  }

  mostrarHistorial = false;

  private inicio(t: Ticket): Date {
    const [y, m, d] = String(t.showDate).split('-').map(Number);
    const [hh, mm] = String(t.showTime).split(':').map(Number);
    return new Date(y, m - 1, d, hh || 0, mm || 0);
  }

  /** Boletos pagados de funciones que aún no terminan (margen de 3 h), de la más próxima a la más lejana. */
  get activeTickets(): Ticket[] {
    const limite = Date.now() - 3 * 60 * 60 * 1000;
    return this.tickets
      .filter(t => t.status === 'ACTIVE' && this.inicio(t).getTime() > limite)
      .sort((a, b) => this.inicio(a).getTime() - this.inicio(b).getTime());
  }

  /** Usados, cancelados y funciones ya pasadas, del más reciente al más antiguo. */
  get historyTickets(): Ticket[] {
    const proximos = new Set(this.activeTickets.map(t => t.id));
    return this.tickets
      .filter(t => !proximos.has(t.id) && t.status !== 'RESERVED')
      .sort((a, b) => this.inicio(b).getTime() - this.inicio(a).getTime());
  }

  /** Funciones canceladas por el cine que aún no ocurrían: una sola alerta por función. */
  get funcionesCanceladas(): Ticket[] {
    const vistos = new Set<string>();
    return this.tickets
      .filter(t => t.status === 'CANCELLED' && t.motivoCancelacion === 'Función cancelada'
        && this.inicio(t).getTime() > Date.now() - 24 * 60 * 60 * 1000)
      .filter(t => {
        const clave = `${t.movieTitle}|${t.showDate}|${t.showTime}`;
        if (vistos.has(clave)) return false;
        vistos.add(clave);
        return true;
      });
  }

  /** 'Hoy' / 'Mañana' para resaltar las funciones cercanas. */
  etiquetaDia(t: Ticket): string {
    const d = this.inicio(t);
    const hoy = new Date();
    const manana = new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate() + 1);
    const mismoDia = (a: Date, b: Date) => a.toDateString() === b.toDateString();
    return mismoDia(d, hoy) ? 'Hoy' : mismoDia(d, manana) ? 'Mañana' : '';
  }

  // ── QR ──
  openQr(ticket: Ticket): void {
    this.qrTicket   = ticket;
    this.showQrModal = true;
    this.qrCodeData  = '';
    setTimeout(() => this.generateQR(ticket.id), 80);
  }

  closeQr(): void {
    this.showQrModal = false;
    this.qrTicket   = null;
    this.qrCodeData  = '';
  }

  generateQR(ticketId: number): void {
    try {
      const qrGen = (window as any).qrcode;
      if (!qrGen) return;
      const qr = qrGen(0, 'M');
      qr.addData(`CINESYSTEM-TICKET-${ticketId}`);
      qr.make();
      this.qrCodeData = qr.createDataURL(6, 1);
      this.cdr.detectChanges();
    } catch (e) {
      console.warn('QR error:', e);
    }
  }

  // ── Cancelar ──
  cancelTicket(id: number): void {
    this.openConfirm(
      'Cancelar boleto',
      '¿Seguro que deseas cancelar este boleto? No se realizan reembolsos.',
      () => this._doCancelTicket(id),
      'ti-ticket-off'
    );
  }
  _doCancelTicket(id: number): void {
    this.ticketService.cancel(id).subscribe({
      next: () => {
        this.showAlert('Boleto cancelado correctamente', 'success');
        this.loadTickets();
      },
      error: () => this.showAlert('Error al cancelar boleto', 'danger')
    });
  }

  openConfirm(title: string, msg: string, action: () => void, icon = 'ti-alert-triangle'): void {
    this.confirmTitle  = title;
    this.confirmMsg    = msg;
    this.confirmAction = action;
    this.confirmIcon   = icon;
    this.showConfirm   = true;
  }
  closeConfirm(): void { this.showConfirm = false; this.confirmAction = null; }
  runConfirm(): void   { if (this.confirmAction) this.confirmAction(); this.closeConfirm(); }

  showAlert(message: string, type: string): void {
    this.alertMessage = message;
    this.alertType    = type;
    setTimeout(() => { this.alertMessage = ''; this.cdr.detectChanges(); }, 4000);
  }
}
