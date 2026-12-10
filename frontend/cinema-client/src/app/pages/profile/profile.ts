import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule, Router } from '@angular/router';
import { NavbarComponent } from '../../shared/navbar/navbar';
import { AuthService } from '../../core/services/auth.service';
import { UserService } from '../../core/services/user.service';
import { SaleService, ClientSale } from '../../core/services/sale.service';
import { FechaPipe, HoraPipe, EstadoPipe, RolPipe } from '../../shared/pipes/formato';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [FechaPipe, HoraPipe, EstadoPipe, RolPipe, CommonModule, FormsModule, RouterModule, NavbarComponent],
  templateUrl: './profile.html',
  styleUrl: './profile.css'
})
export class ProfileComponent implements OnInit {

  username: string = '';
  role: string = '';
  avatar: string = '';

  // Stats
  totalTickets: number = 0;
  activeTickets: number = 0;
  totalOrders: number = 0;
  totalSpent: number = 0;
  totalSales: number = 0;

  // Ventas
  sales: ClientSale[] = [];
  selectedFilter: string = 'TODOS';
  loading: boolean = true;
  userId: number = 0;

  constructor(
    private authService: AuthService,
    private userService: UserService,
    private saleService: SaleService,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.username = this.authService.getUsername();
    this.role = this.authService.getRole();
    this.avatar = this.username.charAt(0).toUpperCase();
    this.loadProfile();
  }

  loadProfile(): void {
    this.userService.getByUsername(this.username).subscribe({
      next: (user) => {
        this.userId = user.id;
        this.loadSales();
        this.cdr.detectChanges();
      },
      error: () => {
        this.loading = false;
        this.cdr.detectChanges();
      }
    });
  }

  loadSales(): void {
    this.saleService.getByClient(this.userId).subscribe({
      next: (sales) => {
        this.sales = sales.reverse();
        this.totalSales = sales.length;

        // Calcular stats
        this.totalTickets = sales.reduce(
          (sum, s) => sum + (s.tickets?.length || 0), 0);
        this.activeTickets = sales
          .filter(s => s.status === 'COMPLETED')
          .reduce((sum, s) => sum + (s.tickets?.length || 0), 0);
        this.totalOrders = sales.filter(
          s => s.saleType === 'SNACK' ||
               s.saleType === 'MIXED').length;
        this.totalSpent = sales
          .filter(s => s.status === 'COMPLETED')
          .reduce((sum, s) => sum + Number(s.total), 0);

        this.loading = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.loading = false;
        this.cdr.detectChanges();
      }
    });
  }

  get filteredSales(): ClientSale[] {
    if (this.selectedFilter === 'TODOS') return this.sales;
    return this.sales.filter(s => s.saleType === this.selectedFilter);
  }

  tipoVenta(type: string): string {
    return { TICKET: 'Boletos', SNACK: 'Dulcería', MIXED: 'Boletos y dulcería' }[type] ?? 'Compra';
  }

  getSaleIconClass(type: string): string {
    const icons: { [key: string]: string } = {
      'TICKET': 'ti-ticket',
      'SNACK':  'ti-paper-bag',
      'MIXED':  'ti-receipt'
    };
    return icons[type] || 'ti-receipt';
  }

  getSaleIcon(type: string): string {
    return this.getSaleIconClass(type);
  }

  getStatusBadge(status: string): string {
    return status === 'COMPLETED' ? 'badge-success' : 'badge-danger';
  }

  getSaleTypeBadge(type: string): string {
    const badges: { [key: string]: string } = {
      'TICKET': 'badge-info',
      'SNACK':  'badge-warning',
      'MIXED':  'badge-primary'
    };
    return badges[type] || 'badge-info';
  }

  logout(): void {
    this.authService.logout().subscribe({
      next: () => this.router.navigate(['/home']),
      error: () => this.router.navigate(['/home'])
    });
  }

  expandedSales: Set<number> = new Set();

toggleSale(saleId: number): void {
  if (this.expandedSales.has(saleId)) {
    this.expandedSales.delete(saleId);
  } else {
    this.expandedSales.add(saleId);
  }
  this.cdr.detectChanges();
}

isSaleExpanded(saleId: number): boolean {
  return this.expandedSales.has(saleId);
}

}