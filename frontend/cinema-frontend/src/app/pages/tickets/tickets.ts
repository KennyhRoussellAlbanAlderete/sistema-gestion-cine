import { Component, OnInit, ChangeDetectorRef, inject } from '@angular/core';
import { SidebarComponent } from '../../shared/sidebar/sidebar';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { TicketService } from '../../core/services/ticket.service';
import { ShowingService } from '../../core/services/showing.service';
import { UserService } from '../../core/services/user.service';
import { SnackService } from '../../core/services/snack.service';
import { SaleService } from '../../core/services/sale.service';
import { Ticket } from '../../models/ticket.model';
import { Showing } from '../../models/showing.model';
import { User } from '../../models/user.model';
import { SnackProduct, SnackOrder } from '../../models/snack.model';
import { AuthService } from '../../core/services/auth.service';
import { TablaPaginada, PaginadorComponent } from '../../shared/tabla/tabla';
import { FechaPipe, HoraPipe, EstadoPipe } from '../../shared/pipes/formato';

@Component({
  selector: 'app-tickets',
  standalone: true,
  imports: [RouterModule, PaginadorComponent, FechaPipe, HoraPipe, EstadoPipe, CommonModule, SidebarComponent, FormsModule],
  templateUrl: './tickets.html',
  styleUrl: './tickets.css'
})
export class TicketsComponent implements OnInit {
  /** Acciones destructivas solo para administradores (el backend también lo exige). */
  readonly esAdmin = inject(AuthService).isAdmin();


  tickets: Ticket[] = [];
  tabla = new TablaPaginada<Ticket>(
    t => `${t.id} ${t.movieTitle} ${t.room} ${t.seat} ${t.username}`,
    t => t.status);
  readonly filtrosEstado = [
    { valor: '', etiqueta: 'Todos' },
    { valor: 'RESERVED', etiqueta: 'Reservados' },
    { valor: 'ACTIVE', etiqueta: 'Activos' },
    { valor: 'USED', etiqueta: 'Usados' },
    { valor: 'CANCELLED', etiqueta: 'Cancelados' },
  ];
  showings: Showing[] = [];
  users: User[] = [];
  clients: User[] = [];
  occupiedSeats: string[] = [];
  selectedSeats: string[] = [];
  showModal: boolean = false;
  alertMessage: string = '';
  alertType: string = '';

  // Paso del modal: 1=asientos, 2=dulcería, 3=confirmar
  step: number = 1;

  // Dulcería
  snackProducts: SnackProduct[] = [];
  snackCart: { product: SnackProduct; quantity: number }[] = [];
  addSnacks: boolean = false;

  rows: string[] = ['A','B','C','D','E','F','G','H'];
  cols: number[] = [1,2,3,4,5,6,7,8,9,10];

  ticketRequest = {
    showingId: 0,
    userId: 0,
    cashierId: 0
  };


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
    private ticketService: TicketService,
    private showingService: ShowingService,
    private userService: UserService,
    private snackService: SnackService,
    private saleService: SaleService,
    public authService: AuthService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadTickets();
  }

  loadTickets(): void {
    this.isLoading = true;
    this.ticketService.getAll().subscribe({
      next: (data) => {
        this.isLoading = false;
        this.tickets = [...data].sort((a, b) => b.id - a.id);
        this.tabla.datos = this.tickets;
        this.cdr.detectChanges();
      },
      error: () => {
        this.isLoading = false;
        this.showAlert('Error al cargar boletos', 'danger');
      }
    });
  }

  loadSelects(): void {
    this.showingService.getAll().subscribe({
      next: (data) => {
        this.showings = data.filter(s =>
          s.status === 'SCHEDULED' && s.availableSeats > 0);
        if (this.showings.length > 0) {
          this.ticketRequest.showingId = this.showings[0].id;
          this.loadOccupiedSeats(this.showings[0].id);
        }
        this.cdr.detectChanges();
      }
    });

    this.userService.getAll().subscribe({
      next: (data) => {
        this.users = data;
        // Solo clientes en el combobox de Cliente
        this.clients = data.filter(u => u.role === 'ROLE_CLIENT' || u.role === 'CLIENT');
        if (this.clients.length > 0) {
          this.ticketRequest.userId = this.clients[0].id;
        }
        // Cajero = usuario logueado
        const loggedUsername = this.authService.getUsername();
        const cashier = data.find(u => u.username === loggedUsername);
        if (cashier) {
          this.ticketRequest.cashierId = cashier.id;
        } else if (data.length > 0) {
          this.ticketRequest.cashierId = data[0].id;
        }
        this.cdr.detectChanges();
      }
    });

    this.snackService.getAllProducts().subscribe({
      next: (data) => {
        this.snackProducts = data.filter(p => p.status === 'ACTIVE');
        this.cdr.detectChanges();
      }
    });
  }

  onShowingChange(): void {
    this.selectedSeats = [];
    this.loadOccupiedSeats(this.ticketRequest.showingId);
  }

  loadOccupiedSeats(showingId: number): void {
    this.ticketService.getByShowing(showingId).subscribe({
      next: (tickets) => {
        // Un asiento solo se libera si el boleto fue CANCELLED: los
        // reservados (pendientes de pago), activos y usados lo ocupan.
        this.occupiedSeats = tickets
          .filter(t => t.status !== 'CANCELLED')
          .map(t => t.seat);
        this.cdr.detectChanges();
      }
    });
  }

  isOccupied(seat: string): boolean {
    return this.occupiedSeats.includes(seat);
  }

  isSelected(seat: string): boolean {
    return this.selectedSeats.includes(seat);
  }

  getSeatClass(seat: string): string {
    if (this.isOccupied(seat)) return 'occupied';
    if (this.isSelected(seat)) return 'selected';
    return '';
  }

  getSeatId(row: string, col: number): string {
    return `${row}${col}`;
  }

  selectSeat(seat: string): void {
    if (this.isOccupied(seat)) return;
    const index = this.selectedSeats.indexOf(seat);
    if (index === -1) {
      this.selectedSeats.push(seat);
    } else {
      this.selectedSeats.splice(index, 1);
    }
    this.cdr.detectChanges();
  }

  // ===== DULCERÍA =====
  getQuantity(productId: number): number {
    const item = this.snackCart.find(c => c.product.id === productId);
    return item ? item.quantity : 0;
  }

  addToCart(product: SnackProduct): void {
    const item = this.snackCart.find(c => c.product.id === product.id);
    if (item) {
      item.quantity++;
    } else {
      this.snackCart.push({ product, quantity: 1 });
    }
    this.cdr.detectChanges();
  }

  removeFromCart(product: SnackProduct): void {
    const item = this.snackCart.find(c => c.product.id === product.id);
    if (item) {
      item.quantity--;
      if (item.quantity === 0) {
        this.snackCart = this.snackCart.filter(
          c => c.product.id !== product.id);
      }
    }
    this.cdr.detectChanges();
  }

  get snackTotal(): number {
    return this.snackCart.reduce(
      (sum, item) => sum + item.product.price * item.quantity, 0);
  }

  get selectedShowing(): Showing | undefined {
    return this.showings.find(
      s => Number(s.id) === Number(this.ticketRequest.showingId));
  }

  get ticketsTotal(): number {
    const showing = this.selectedShowing;
    return showing
      ? this.selectedSeats.length * Number(showing.price) : 0;
  }

  get grandTotal(): number {
    return this.ticketsTotal + this.snackTotal;
  }

  getSnackIcon(category: string): string {
    const icons: { [key: string]: string } = {
      'BEBIDA': '🥤', 'COMIDA': '🍿',
      'DULCE': '🍫', 'COMBO': '🎁'
    };
    return icons[category] || '🍽️';
  }

  // ===== NAVEGACIÓN =====
  openModal(): void {
    this.selectedSeats = [];
    this.occupiedSeats = [];
    this.snackCart = [];
    this.step = 1;
    this.addSnacks = false;
    this.ticketRequest = { showingId: 0, userId: 0, cashierId: 0 };
    this.loadSelects();
    this.showModal = true;
  }

  closeModal(): void {
    this.showModal = false;
    this.selectedSeats = [];
    this.snackCart = [];
    this.step = 1;
  }

  goToStep2(): void {
    if (this.selectedSeats.length === 0) {
      this.showAlert('Selecciona al menos un asiento', 'danger');
      return;
    }
    this.step = 2;
    this.cdr.detectChanges();
  }

  skipSnacks(): void {
    this.snackCart = [];
    this.step = 3;
    this.cdr.detectChanges();
  }

  goToStep3(): void {
    this.step = 3;
    this.cdr.detectChanges();
  }

  goBack(): void {
    this.step--;
    this.cdr.detectChanges();
  }

  // ===== COMPRA FINAL =====
  async saveTicket(): Promise<void> {
    if (this.selectedSeats.length === 0) {
      this.showAlert('Selecciona al menos un asiento', 'danger');
      return;
    }

    const ticketIds: number[] = [];
    let snackOrderId: number | null = null;
    let ventaEnviada = false;
    try {
      // Obtener username del usuario seleccionado (requerido por ticket-service)
      const selectedUser = this.users.find(
        u => Number(u.id) === Number(this.ticketRequest.userId));

      if (!selectedUser) {
        this.showAlert('Selecciona un usuario válido', 'danger');
        return;
      }

      // 1. Reservar boletos
      for (const seat of this.selectedSeats) {
        const ticket = await this.ticketService.purchase({
          showingId: this.ticketRequest.showingId,
          userId: this.ticketRequest.userId,
          username: selectedUser.username,
          seat: seat
        }).toPromise();
        if (ticket) ticketIds.push(ticket.id);
      }

      // 2. Crear orden dulcería si aplica
      if (this.snackCart.length > 0) {
        const order = await this.snackService.createOrder({
          userId: this.ticketRequest.userId,
          username: selectedUser.username,
          items: this.snackCart.map(c => ({
            productId: c.product.id,
            quantity: c.quantity
          }))
        }).toPromise();
        if (order) snackOrderId = order.id;
      }

      // 3. Crear UNA SOLA venta (si falla, sale-service ya revierte lo que alcanzó a activar)
      ventaEnviada = true;
      await this.saleService.create({
        userId: this.ticketRequest.userId,
        username: selectedUser.username,
        cashierId: this.ticketRequest.cashierId,
        cashierName: selectedUser.username,
        ticketIds: ticketIds,
        snackOrderId: snackOrderId
      }).toPromise();

      const type = snackOrderId ? 'mixta' : 'de boletos';
      this.showAlert(
        `Venta ${type} registrada correctamente`, 'success');
      this.closeModal();
      this.loadTickets();

    } catch (error: any) {
      // Si falló al reservar un asiento o crear el pedido, se liberan los asientos ya
      // reservados en vez de dejarlos bloqueados hasta que expiren (15 min).
      if (!ventaEnviada) {
        for (const id of ticketIds) {
          this.ticketService.cancel(id).subscribe({ error: () => {} });
        }
        if (snackOrderId) {
          this.snackService.cancelOrder(snackOrderId).subscribe({ error: () => {} });
        }
      }
      const detalle = error?.error?.message || error?.error?.error;
      this.showAlert(detalle ? `No se pudo completar la venta: ${detalle}` : 'Error al procesar la venta', 'danger');
      this.loadTickets();
    }
  }

  cancelTicket(id: number): void {
    this.openConfirm(
      'Liberar reserva',
      'La reserva aún no se ha pagado. ¿Liberar el asiento para que otro cliente pueda comprarlo?',
      () => this._doCancelTicket(id),
      'ti-ban'
    );
  }
  _doCancelTicket(id: number): void {
    this.ticketService.cancel(id).subscribe({
      next: () => {
        this.showAlert('Boleto cancelado correctamente', 'success');
        this.loadTickets();
      },
      error: (err) => this.showAlert(err?.error?.message || 'Error al cancelar boleto', 'danger')
    });
  }

  deleteTicket(id: number): void {
    this.openConfirm(
      'Eliminar boleto',
      '¿Seguro que deseas eliminar este boleto? Esta acción es irreversible.',
      () => this._doDeleteTicket(id)
    );
  }
  _doDeleteTicket(id: number): void {
    this.ticketService.delete(id).subscribe({
      next: () => {
        this.showAlert('Boleto eliminado correctamente', 'success');
        this.loadTickets();
      },
      error: () => this.showAlert('Error al eliminar boleto', 'danger')
    });
  }

  getBadgeClass(status: string): string {
    if (status === 'ACTIVE') return 'badge-success';
    if (status === 'RESERVED') return 'badge-warning';
    return 'badge-danger';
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