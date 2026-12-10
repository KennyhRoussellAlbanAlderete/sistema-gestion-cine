import { Component, OnInit, ChangeDetectorRef, inject } from '@angular/core';
import { SidebarComponent } from '../../shared/sidebar/sidebar';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { SaleService } from '../../core/services/sale.service';
import { UserService } from '../../core/services/user.service';
import { TicketService } from '../../core/services/ticket.service';
import { SnackService } from '../../core/services/snack.service';
import { Sale, SaleRequest } from '../../models/sale.model';
import { User } from '../../models/user.model';
import { Ticket } from '../../models/ticket.model';
import { SnackOrder } from '../../models/snack.model';
import { TablaPaginada, PaginadorComponent } from '../../shared/tabla/tabla';
import { FechaPipe, HoraPipe, EstadoPipe } from '../../shared/pipes/formato';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-sales',
  standalone: true,
  imports: [PaginadorComponent, FechaPipe, HoraPipe, EstadoPipe, CommonModule, SidebarComponent, FormsModule],
  templateUrl: './sales.html',
  styleUrl: './sales.css'
})
export class SalesComponent implements OnInit {
  /** Acciones destructivas solo para administradores (el backend también lo exige). */
  readonly esAdmin = inject(AuthService).isAdmin();


  sales: Sale[] = [];
  tabla = new TablaPaginada<Sale>(
    v => `${v.id} ${v.username} ${v.cashierName}`,
    v => v.status);
  readonly filtrosEstado = [
    { valor: '', etiqueta: 'Todas' },
    { valor: 'COMPLETED', etiqueta: 'Completadas' },
    { valor: 'CANCELLED', etiqueta: 'Anuladas' },
  ];
  /** Boletos reservados y pedidos pendientes de todos los clientes; se filtran por el cliente elegido. */
  private ticketsReservados: Ticket[] = [];
  private pedidosPendientes: SnackOrder[] = [];
  users: User[] = [];
  tickets: Ticket[] = [];
  snackOrders: SnackOrder[] = [];
  selectedSale: Sale | null = null;
  qrCodeData: string = '';
  showModal: boolean = false;
  showDetailModal: boolean = false;
  showPrintModal: boolean = false;
  alertMessage: string = '';
  alertType: string = '';

  saleRequest: SaleRequest = {
    userId: 0,
    username: '',
    cashierId: 0,
    cashierName: '',
    ticketIds: [],
    snackOrderId: null
  };

  selectedTicketIds: number[] = [];


  isLoading = false;

  // ── Confirm modal ──
  showConfirm   = false;
  confirmTitle  = '';
  confirmMsg    = '';
  confirmIcon   = 'ti-alert-triangle';
  confirmAction : (() => void) | null = null;

  openConfirm(title: string, msg: string, action: () => void, icon = 'ti-alert-triangle'): void {
    this.confirmTitle  = title;
    this.confirmMsg    = msg;
    this.confirmAction = action;
    this.confirmIcon   = icon;
    this.showConfirm   = true;
  }
  closeConfirm(): void { this.showConfirm = false; this.confirmAction = null; }
  runConfirm()  : void { if (this.confirmAction) this.confirmAction(); this.closeConfirm(); }

  constructor(
    private saleService: SaleService,
    private userService: UserService,
    private ticketService: TicketService,
    private snackService: SnackService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadSales();
  }

  loadSales(): void {
    this.isLoading = true;
    this.saleService.getAll().subscribe({
      next: (data) => {
        this.isLoading = false;
        this.sales = [...data].sort((a, b) => b.id - a.id);
        this.tabla.datos = this.sales;
        this.cdr.detectChanges();
      },
      error: () => {
        this.isLoading = false;
        this.showAlert('Error al cargar ventas', 'danger');
      }
    });
  }

  openModal(): void {
    this.saleRequest = {
      userId: 0,
      username: '',
      cashierId: 0,
      cashierName: '',
      ticketIds: [],
      snackOrderId: null
    };
    this.selectedTicketIds = [];

    this.userService.getAll().subscribe({
      next: (data) => {
        // Solo clientes: el cajero es siempre quien inició sesión (lo toma el backend del token).
        this.users = data.filter(u => u.role === 'CLIENT' || u.role === 'ROLE_CLIENT');
        if (this.users.length > 0) {
          this.saleRequest.userId = this.users[0].id;
        }
        this.onClienteChange();
      }
    });

    this.ticketService.getAll().subscribe({
      next: (data) => {
        // sale-service solo cobra boletos RESERVADOS (los activos ya están pagados).
        this.ticketsReservados = data.filter(t => t.status === 'RESERVED');
        this.onClienteChange();
      }
    });

    this.snackService.getAllOrders().subscribe({
      next: (data) => {
        this.pedidosPendientes = data.filter(o => o.status === 'PENDING');
        this.onClienteChange();
      }
    });

    this.showModal = true;
  }

  closeModal(): void {
    this.showModal = false;
  }

  /** La venta debe ser de un solo cliente: muestra solo sus reservas y pedidos. */
  onClienteChange(): void {
    const cliente = this.users.find(u => Number(u.id) === Number(this.saleRequest.userId));
    const nombre = cliente?.username;
    this.tickets = this.ticketsReservados.filter(t => t.username === nombre);
    this.snackOrders = this.pedidosPendientes.filter(o => o.username === nombre);
    this.selectedTicketIds = [];
    this.saleRequest.snackOrderId = null;
    this.cdr.detectChanges();
  }

  toggleTicket(ticketId: number): void {
    const index = this.selectedTicketIds.indexOf(ticketId);
    if (index === -1) {
      this.selectedTicketIds.push(ticketId);
    } else {
      this.selectedTicketIds.splice(index, 1);
    }
    this.cdr.detectChanges();
  }

  isTicketSelected(ticketId: number): boolean {
    return this.selectedTicketIds.includes(ticketId);
  }

  saveSale(): void {
    if (!this.saleRequest.userId) {
      this.showAlert('Selecciona un cliente', 'danger');
      return;
    }

    if (this.selectedTicketIds.length === 0 &&
        !this.saleRequest.snackOrderId) {
      this.showAlert(
        'Selecciona al menos un boleto o una orden', 'danger');
      return;
    }

    // Resolver username y cashierName (requeridos por sale-service)
    const user = this.users.find(u => Number(u.id) === Number(this.saleRequest.userId));

    if (!user) {
      this.showAlert('Cliente inválido', 'danger');
      return;
    }

    this.saleRequest.ticketIds = this.selectedTicketIds;
    this.saleRequest.username = user.username;

    this.saleService.create(this.saleRequest).subscribe({
      next: () => {
        this.showAlert('Venta registrada correctamente', 'success');
        this.closeModal();
        this.loadSales();
      },
      error: (err) => {
        const detalle = err?.error?.message || err?.error?.error;
        this.showAlert(detalle ? `No se pudo registrar: ${detalle}` : 'Error al registrar venta', 'danger');
      }
    });
  }

  viewDetail(sale: Sale): void {
    this.selectedSale = sale;
    this.showDetailModal = true;
  }

  closeDetailModal(): void {
    this.showDetailModal = false;
    this.selectedSale = null;
  }

  printSale(sale: Sale): void {
    this.selectedSale = sale;
    this.showPrintModal = true;
    this.generateQR(sale).then(() => {
      setTimeout(() => {
        window.print();
        this.showPrintModal = false;
      }, 600);
    });
  }

  async generateQR(sale: Sale): Promise<void> {
    const data = `CINESYSTEM-${sale.id}-${sale.createdAt?.split('T')[0] ?? ''}`;
    try {
      // qrcode-generator API: función global qrcode(typeNumber, errorLevel)
      const qrGen = (window as any).qrcode;
      if (qrGen) {
        const qr = qrGen(0, 'M');
        qr.addData(data);
        qr.make();
        // createDataURL(cellSize, margin) → devuelve data:image/gif;base64,...
        this.qrCodeData = qr.createDataURL(4, 1);
      } else {
        this.qrCodeData = '';
      }
    } catch (e) {
      console.warn('QR generation failed:', e);
      this.qrCodeData = '';
    }
  }

  getFooterMessage(): string {
    if (!this.selectedSale) return '¡Gracias por su preferencia!';
    const hasTickets = !!(this.selectedSale.tickets?.length);
    const hasSnacks  = !!(this.selectedSale.snacks?.length);
    if (hasTickets && hasSnacks) return '¡Que disfrute la función y los snacks!';
    if (hasTickets)              return '¡Que disfrute la función!';
    return '¡Que disfrute su pedido de dulcería!';
  }

  get isTicketSale():  boolean { return !!(this.selectedSale?.tickets?.length); }
  get isSnackSale():   boolean { return !!(this.selectedSale?.snacks?.length); }

  cancelSale(id: number): void {
    this.openConfirm(
      'Cancelar venta',
      '¿Seguro que deseas cancelar esta venta? Esta acción no se puede deshacer.',
      () => this._doCancelSale(id),
      'ti-ban'
    );
  }
  _doCancelSale(id: number): void {
    this.saleService.cancel(id).subscribe({
      next: () => {
        this.showAlert('Venta cancelada correctamente', 'success');
        this.loadSales();
      },
      error: (err) => this.showAlert(err?.error?.message || 'Error al cancelar venta', 'danger')
    });
  }

  deleteSale(id: number): void {
    this.openConfirm(
      'Eliminar venta',
      '¿Seguro que deseas eliminar esta venta? Los boletos y snacks asociados no se revertirán.',
      () => this._doDeleteSale(id)
    );
  }
  _doDeleteSale(id: number): void {
    this.saleService.delete(id).subscribe({
      next: () => {
        this.showAlert('Venta eliminada correctamente', 'success');
        this.loadSales();
      },
      error: () => this.showAlert('Error al eliminar venta', 'danger')
    });
  }

  getSaleTypeBadge(type: string): string {
    const badges: { [key: string]: string } = {
      'TICKET': 'badge-info',
      'SNACK':  'badge-warning',
      'MIXED':  'badge-primary'
    };
    return badges[type] || 'badge-info';
  }

  getBadgeClass(status: string): string {
    return status === 'COMPLETED' ? 'badge-success' : 'badge-danger';
  }

  get sale(): any {
    return this.selectedSale;
  }
  
  hasTickets(): boolean {
    return !!(this.selectedSale?.tickets?.length);
  }

  hasSnacks(): boolean {
    return !!(this.selectedSale?.snacks?.length);
  }

  /**
   * Calcula el subtotal acumulado de los boletos asociados a la venta actual
   * @param tickets Arreglo de boletos (Ticket)
   */
  getTicketsSubtotal(tickets: any[]): number {
    if (!tickets || tickets.length === 0) return 0;
    return tickets.reduce((sum, ticket) => sum + (ticket.price || 0), 0);
  }

  showAlert(message: string, type: string): void {
    this.alertMessage = message;
    this.alertType = type;
    this.cdr.detectChanges();
    setTimeout(() => {
      this.alertMessage = '';
      this.cdr.detectChanges();
    }, 4000);
  }
}