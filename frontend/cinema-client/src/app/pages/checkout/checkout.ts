import { Component, OnInit, OnDestroy, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, ActivatedRoute, Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { NavbarComponent } from '../../shared/navbar/navbar';
import { ShowingService } from '../../core/services/showing.service';
import { TicketService } from '../../core/services/ticket.service';
import { SnackService } from '../../core/services/snack.service';
import { AuthService } from '../../core/services/auth.service';
import { UserService } from '../../core/services/user.service';
import { SaleService } from '../../core/services/sale.service';
import { CheckoutService } from '../../core/services/checkout.service';
import { Showing } from '../../models/showing.model';
import { SnackProduct, SnackOrderItemRequest } from '../../models/snack.model';
import { FechaPipe, HoraPipe } from '../../shared/pipes/formato';

@Component({
  selector: 'app-checkout',
  standalone: true,
  imports: [FechaPipe, HoraPipe, CommonModule, RouterModule, FormsModule, NavbarComponent],
  templateUrl: './checkout.html',
  styleUrl: './checkout.css'
})
export class CheckoutComponent implements OnInit, OnDestroy {

  // Pasos: 1=asientos, 2=dulcería, 3=confirmación
  step: number = 1;

  showing: Showing | null = null;
  selectedSeats: string[] = [];
  occupiedSeats: string[] = [];
  loading: boolean = true;
  processing: boolean = false;
  alertMessage: string = '';
  alertType: string = '';

  // Timer
  timeLeft: number = 300;
  timerInterval: any = null;
  timerStarted: boolean = false;

  // Dulcería
  snackProducts: SnackProduct[] = [];
  snackCart: { product: SnackProduct; quantity: number }[] = [];
  addingSnacks: boolean = false;

  rows: string[] = ['A','B','C','D','E','F','G','H'];
  cols: number[] = [1,2,3,4,5,6,7,8,9,10];

  currentUserId: number = 0;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private showingService: ShowingService,
    private ticketService: TicketService,
    private snackService: SnackService,
    private authService: AuthService,
    private userService: UserService,
    private saleService: SaleService,
    private checkoutService: CheckoutService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    const showingId = Number(
      this.route.snapshot.paramMap.get('showingId'));
    this.loadShowing(showingId);
    this.loadSnackProducts();
    this.loadUserId();
  }

  ngOnDestroy(): void {
    this.clearTimer();
  }

  loadShowing(id: number): void {
    this.showingService.getById(id).subscribe({
      next: (showing) => {
        this.showing = showing;
        this.loadOccupiedSeats(id);
        this.cdr.detectChanges();
      },
      error: () => this.router.navigate(['/home'])
    });
  }

  loadOccupiedSeats(showingId: number): void {
    this.ticketService.getOccupiedSeats(showingId).subscribe({
      next: (seats) => {
        this.occupiedSeats = seats;
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.loading = false;
        this.cdr.detectChanges();
      }
    });
  }

  loadSnackProducts(): void {
    this.snackService.getActiveProducts().subscribe({
      next: (products) => {
        this.snackProducts = products;
        this.cdr.detectChanges();
      }
    });
  }

  loadUserId(): void {
  const username = this.authService.getUsername();
  this.userService.getByUsername(username).subscribe({
    next: (user) => {
      this.currentUserId = user.id;
      console.log('userId cargado:', this.currentUserId);
      this.cdr.detectChanges();
    },
    error: (err) => {
      console.error('Error cargando userId:', err);
    }
  });
}

  // ===== ASIENTOS =====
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

  toggleSeat(seat: string): void {
    if (this.isOccupied(seat)) return;
    const index = this.selectedSeats.indexOf(seat);
    if (index === -1) {
      this.selectedSeats.push(seat);
      if (!this.timerStarted) this.startTimer();
    } else {
      this.selectedSeats.splice(index, 1);
      if (this.selectedSeats.length === 0) this.clearTimer();
    }
    this.cdr.detectChanges();
  }

  // ===== TIMER =====
  startTimer(): void {
    this.timerStarted = true;
    this.timeLeft = 300;
    this.timerInterval = setInterval(() => {
      this.timeLeft--;
      this.cdr.detectChanges();
      if (this.timeLeft <= 0) {
        this.clearTimer();
        this.selectedSeats = [];
        this.step = 1;
        this.showAlert(
          'Se acabó el tiempo. Vuelve a elegir tus asientos.', 'danger');
      }
    }, 1000);
  }

  clearTimer(): void {
    if (this.timerInterval) {
      clearInterval(this.timerInterval);
      this.timerInterval = null;
      this.timerStarted = false;
      this.timeLeft = 300;
    }
  }

  get timerMinutes(): string {
    return Math.floor(this.timeLeft / 60).toString().padStart(2, '0');
  }

  get timerSeconds(): string {
    return (this.timeLeft % 60).toString().padStart(2, '0');
  }

  get timerColor(): string {
    if (this.timeLeft > 120) return 'var(--texto-2)';
    if (this.timeLeft > 60) return 'var(--marquesina)';
    return '#E5484D';
  }

  get totalTicketsPrice(): number {
    return this.showing
      ? this.selectedSeats.length * Number(this.showing.price)
      : 0;
  }

  // ===== DULCERÍA =====
  getQuantity(productId: number): number {
    const item = this.snackCart.find(c => c.product.id === productId);
    return item ? item.quantity : 0;
  }

  addSnack(product: SnackProduct): void {
    const item = this.snackCart.find(c => c.product.id === product.id);
    if (item) {
      item.quantity++;
    } else {
      this.snackCart.push({ product, quantity: 1 });
    }
    this.cdr.detectChanges();
  }

  removeSnack(product: SnackProduct): void {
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

  get grandTotal(): number {
    return this.totalTicketsPrice + this.snackTotal;
  }

  getSnackIcon(category: string): string {
    const icons: { [key: string]: string } = {
      'BEBIDA': '🥤', 'COMIDA': '🍿',
      'DULCE': '🍫', 'COMBO': '🎁'
    };
    return icons[category] || '🍽️';
  }

  // ===== NAVEGACIÓN ENTRE PASOS =====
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
  async confirmPurchase(): Promise<void> {
    if (!this.showing || this.processing) return;
    this.processing = true;

    const ticketIds: number[] = [];
    let snackOrderId: number | null = null;
    let ventaEnviada = false;
    try {
      // 1. Reservar los asientos (el backend rechaza si alguien los tomó antes)
      for (const seat of this.selectedSeats) {
        const ticket = await this.ticketService.purchase({
          showingId: this.showing.id,
          userId: this.currentUserId,
          username: this.authService.getUsername(),
          seat: seat
        }).toPromise();
        if (ticket) ticketIds.push(ticket.id);
      }

      // 2. Crear orden de dulcería si aplica
      const username = this.authService.getUsername();
      if (this.snackCart.length > 0) {
        const items: SnackOrderItemRequest[] = this.snackCart.map(c => ({
          productId: c.product.id,
          quantity: c.quantity
        }));
        const order = await this.snackService.createOrder({
          userId: this.currentUserId,
          username: username,
          items
        }).toPromise();
        if (order) snackOrderId = order.id;
      }

      // 3. Crear UNA SOLA venta con todo (si falla, sale-service revierte lo que alcanzó a activar)
      ventaEnviada = true;
      await this.saleService.create({
        userId: this.currentUserId,
        username: username,
        cashierId: this.currentUserId,
        cashierName: username,
        ticketIds: ticketIds,
        snackOrderId: snackOrderId
      }).toPromise();

      this.processing = false;
      this.clearTimer();
      this.showAlert('¡Compra realizada exitosamente!', 'success');
      this.cdr.detectChanges();

      setTimeout(() => {
        this.router.navigate(['/my-tickets']);
      }, 2000);

    } catch (error: any) {
      this.processing = false;
      // Libera lo que se alcanzó a reservar para no bloquear asientos 15 minutos.
      if (!ventaEnviada) {
        for (const id of ticketIds) {
          this.ticketService.cancel(id).subscribe({ error: () => {} });
        }
        if (snackOrderId) {
          this.snackService.cancelOrder(snackOrderId).subscribe({ error: () => {} });
        }
      }
      const detalle = error?.error?.error;
      if (error?.status === 409) {
        // Alguien tomó un asiento mientras elegías: refresca el mapa y vuelve al paso 1.
        this.showAlert(detalle || 'Uno de tus asientos acaba de ser ocupado. Elige otro.', 'danger');
        this.selectedSeats = [];
        this.step = 1;
        this.loadOccupiedSeats(this.showing.id);
      } else {
        this.showAlert(detalle || 'No se pudo completar la compra. Inténtalo de nuevo.', 'danger');
      }
      this.cdr.detectChanges();
    }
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