import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule, DatePipe } from '@angular/common';
import { RouterModule } from '@angular/router';
import { SidebarComponent } from '../../shared/sidebar/sidebar';
import { MovieService } from '../../core/services/movie.service';
import { ShowingService } from '../../core/services/showing.service';
import { TicketService } from '../../core/services/ticket.service';
import { UserService } from '../../core/services/user.service';
import { SaleService } from '../../core/services/sale.service';
import { Sale } from '../../models/sale.model';
import { Showing } from '../../models/showing.model';
import { forkJoin } from 'rxjs';
import { HoraPipe, EstadoPipe } from '../../shared/pipes/formato';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [HoraPipe, EstadoPipe, CommonModule, RouterModule, SidebarComponent, DatePipe],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css'
})
export class DashboardComponent implements OnInit {

  // ── Stats ──
  totalMovies:   number = 0;
  totalShowings: number = 0;
  totalTickets:  number = 0;
  totalUsers:    number = 0;
  revenueToday:  number = 0;
  revenueMonth:  number = 0;

  // ── Listas ──
  todayShowings: Showing[] = [];
  lastSales:     Sale[]    = [];

  today = new Date();
  isLoading = true;

  constructor(
    private movieService:   MovieService,
    private showingService: ShowingService,
    private ticketService:  TicketService,
    private userService:    UserService,
    private saleService:    SaleService,
    private cdr:            ChangeDetectorRef
  ) {}

  ngOnInit(): void { this.loadStats(); }

  loadStats(): void {
    this.isLoading = true;
    // Fecha LOCAL: toISOString() usa UTC y en Lima, desde las 7 p. m., devolvía el día siguiente.
    const t = new Date();
    const todayStr = `${t.getFullYear()}-${String(t.getMonth() + 1).padStart(2, '0')}-${String(t.getDate()).padStart(2, '0')}`;

    forkJoin({
      movies:   this.movieService.getAll(),
      showings: this.showingService.getAll(),
      tickets:  this.ticketService.getAll(),
      users:    this.userService.getAll(),
      sales:    this.saleService.getAll(),
      todayShowings: this.showingService.getByDate(todayStr),
    }).subscribe({
      next: (data) => {
        this.totalMovies   = data.movies.length;
        this.totalShowings = data.showings.length;
        this.totalTickets  = data.tickets.length;
        this.totalUsers    = data.users.length;

        // Últimas 5 ventas
        this.lastSales = [...data.sales]
          .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
          .slice(0, 5);

        // Ingresos de hoy
        const todayPrefix = todayStr;
        this.revenueToday = data.sales
          .filter(s => s.status !== 'CANCELLED' && s.createdAt?.startsWith(todayPrefix))
          .reduce((sum, s) => sum + (s.total || 0), 0);

        // Ingresos del mes
        const monthPrefix = todayStr.substring(0, 7); // YYYY-MM
        this.revenueMonth = data.sales
          .filter(s => s.status !== 'CANCELLED' && s.createdAt?.startsWith(monthPrefix))
          .reduce((sum, s) => sum + (s.total || 0), 0);

        // Funciones de hoy
        this.todayShowings = data.todayShowings.slice(0, 5);

        this.isLoading = false;
        this.cdr.detectChanges();
      },
      error: () => { this.isLoading = false; this.cdr.detectChanges(); }
    });
  }

  getSaleIcon(type: string): string {
    return type === 'TICKET' ? 'ti-ticket' : type === 'SNACK' ? 'ti-shopping-cart' : 'ti-receipt';
  }

  getSaleBadge(type: string): string {
    return type === 'TICKET' ? 'badge-info' : type === 'SNACK' ? 'badge-warning' : 'badge-success';
  }

  getStatusBadge(status: string): string {
    const m: Record<string,string> = {
      COMPLETED:'badge-success', ACTIVE:'badge-success',
      CANCELLED:'badge-danger',  PENDING:'badge-warning',
      SCHEDULED:'badge-info',    FINISHED:'badge-primary'
    };
    return m[status] || 'badge-info';
  }
}
