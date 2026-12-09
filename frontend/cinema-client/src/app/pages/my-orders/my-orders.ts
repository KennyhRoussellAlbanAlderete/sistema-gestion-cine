import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { NavbarComponent } from '../../shared/navbar/navbar';
import { SnackService } from '../../core/services/snack.service';
import { AuthService } from '../../core/services/auth.service';
import { UserService } from '../../core/services/user.service';
import { SnackOrder } from '../../models/snack.model';

@Component({
  selector: 'app-my-orders',
  standalone: true,
  imports: [CommonModule, RouterModule, NavbarComponent],
  templateUrl: './my-orders.html',
  styleUrl: './my-orders.css'
})
export class MyOrdersComponent implements OnInit {

  orders: SnackOrder[] = [];
  loading = true;
  alertMessage = '';
  alertType = '';

  // QR modal
  showQrModal = false;
  qrOrder: SnackOrder | null = null;
  qrCodeData = '';

  constructor(
    private snackService: SnackService,
    private authService: AuthService,
    private userService: UserService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadOrders();
  }

  loadOrders(): void {
    this.loading = true;
    const userId = this.authService.getUserId();

    if (userId && userId > 0) {
      this.fetchOrders(userId);
      return;
    }

    // Fallback: resolver userId por username
    const username = this.authService.getUsername();
    if (!username) {
      this.loading = false;
      this.cdr.detectChanges();
      return;
    }
    this.userService.getByUsername(username).subscribe({
      next: (user) => {
        this.authService.setUserId(user.id);
        this.fetchOrders(user.id);
      },
      error: () => {
        this.loading = false;
        this.cdr.detectChanges();
      }
    });
  }

  private fetchOrders(userId: number): void {
    this.snackService.getMyOrders(userId).subscribe({
      next: (data: SnackOrder[]) => {
        // Solo mostrar órdenes PENDING (aún no recogidas)
        this.orders = data
          .filter(o => o.status === 'PENDING')
          .sort((a, b) =>
            new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
          );
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.loading = false;
        this.showAlert('Error al cargar tus pedidos', 'danger');
        this.cdr.detectChanges();
      }
    });
  }

  openQr(order: SnackOrder): void {
    this.qrOrder   = order;
    this.qrCodeData = '';
    this.showQrModal = true;
    setTimeout(() => this.generateQR(order.id), 80);
  }

  closeQr(): void {
    this.showQrModal = false;
    this.qrOrder    = null;
    this.qrCodeData  = '';
  }

  generateQR(orderId: number): void {
    try {
      const qrGen = (window as any).qrcode;
      if (!qrGen) return;
      const qr = qrGen(0, 'M');
      qr.addData(`CINESYSTEM-ORDER-${orderId}`);
      qr.make();
      this.qrCodeData = qr.createDataURL(6, 1);
      this.cdr.detectChanges();
    } catch (e) {
      console.warn('QR error:', e);
    }
  }

  getItemsSummary(order: SnackOrder): string {
    return order.items.map(i => `${i.quantity}× ${i.productName}`).join(', ');
  }

  showAlert(message: string, type: string): void {
    this.alertMessage = message;
    this.alertType    = type;
    setTimeout(() => {
      this.alertMessage = '';
      this.cdr.detectChanges();
    }, 4000);
  }
}
