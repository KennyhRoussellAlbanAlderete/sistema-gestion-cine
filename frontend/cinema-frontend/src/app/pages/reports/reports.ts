import { Component, OnInit, OnDestroy, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { SidebarComponent } from '../../shared/sidebar/sidebar';
import { SaleService } from '../../core/services/sale.service';
import { MovieService } from '../../core/services/movie.service';
import { TicketService } from '../../core/services/ticket.service';
import { SnackService } from '../../core/services/snack.service';
import { UserService } from '../../core/services/user.service';
import { Sale } from '../../models/sale.model';
import { forkJoin, Subscription } from 'rxjs';
import { ShowingService } from '../../core/services/showing.service';
import { AccessService } from '../../core/services/access.service';
import { calcularResumen, ResumenGeneral, VENTA_WEB } from '../../shared/informes/informe-datos';
import { informeGeneral, informePeriodo, FuentesInforme } from '../../shared/informes/informe-pdf';
import { FechaPipe, EstadoPipe } from '../../shared/pipes/formato';

@Component({
  selector: 'app-reports',
  standalone: true,
  imports: [FechaPipe, EstadoPipe, CommonModule, FormsModule, SidebarComponent],
  templateUrl: './reports.html',
  styleUrl: './reports.css'
})
export class ReportsComponent implements OnInit, OnDestroy {

  private sub!: Subscription;

  // Resumen general
  totalRevenue: number = 0;
  totalSales: number = 0;
  totalTicketsSold: number = 0;
  totalSnackOrders: number = 0;
  totalUsers: number = 0;
  totalMovies: number = 0;

  // Películas más vendidas
  topMovies: { title: string; count: number; revenue: number }[] = [];

  // Productos más vendidos
  topSnacks: { name: string; quantity: number }[] = [];

  // Ventas por tipo
  ticketSales: number = 0;
  snackSales: number = 0;
  mixedSales: number = 0;

  // Últimas ventas
  recentSales: Sale[] = [];

  // ── Reporte por período (procedimientos almacenados) ──────
  periodoDesde: string = '';
  periodoHasta: string = '';
  periodoResumen: any = null;
  periodoDiarios: any[] = [];
  periodoCajeros: any[] = [];
  periodoLoading: boolean = false;
  periodoError: string = '';

  resumen: ResumenGeneral | null = null;
  /** Usuarios de caja y administración: los demás nombres en el ranking son compras web antiguas. */
  nombresPersonal: string[] = [];

  loading: boolean = true;
  generatingPdf: boolean = false;
  reportDate: string = '';

  constructor(
    private saleService: SaleService,
    private movieService: MovieService,
    private ticketService: TicketService,
    private snackService: SnackService,
    private userService: UserService,
    private showingService: ShowingService,
    private accessService: AccessService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.reportDate = new Date().toLocaleDateString('es-PE', {
      year: 'numeric',
      month: 'long',
      day: 'numeric',
      hour: '2-digit',
      minute: '2-digit'
    });
    this.loadReports();
  }

  ngOnDestroy(): void {
    // Evitamos fugas de memoria (Memory Leaks)
    if (this.sub) {
      this.sub.unsubscribe();
    }
  }

  loadReports(): void {
    this.sub = forkJoin({
      sales: this.saleService.getAll(),
      tickets: this.ticketService.getAll(),
      snackOrders: this.snackService.getAllOrders(),
      products: this.snackService.getAllProducts(),
      showings: this.showingService.getAll(),
      access: this.accessService.getAll(),
      users: this.userService.getAll(),
      movies: this.movieService.getAll()
    }).subscribe({
      next: (data) => {
        // Mismos cálculos que el PDF: solo ventas completadas y boletos pagados
        const r = calcularResumen({
          ventas: data.sales || [],
          boletos: data.tickets || [],
          pedidos: (data.snackOrders || []) as any,
          productos: data.products || [],
          funciones: data.showings || [],
          accesos: data.access || [],
          peliculas: data.movies || [],
          usuarios: (data.users || []).length,
        });
        this.nombresPersonal = (data.users || [])
          .filter((u: any) => !String(u.role).includes('CLIENT'))
          .map((u: any) => u.username);
        this.resumen = r;
        this.totalRevenue = r.ingresos;
        this.totalSales = r.ventasCompletadas;
        this.totalTicketsSold = r.boletosVendidos;
        this.totalSnackOrders = r.pedidosDulceria;
        this.totalUsers = r.usuarios;
        this.totalMovies = r.peliculas;
        this.recentSales = r.ultimasVentas as Sale[];
        this.ticketSales = r.porTipo.boletos;
        this.snackSales = r.porTipo.dulceria;
        this.mixedSales = r.porTipo.mixtas;
        this.topMovies = r.topPeliculas.map(m => ({ title: m.title, count: m.count, revenue: m.revenue }));
        this.topSnacks = r.dulceria.topProductos;
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        console.error('Error cargando reportes:', err);
        this.loading = false;
        this.cdr.detectChanges();
      }
    });
  }

  loadReportePeriodo(): void {
    if (!this.periodoDesde || !this.periodoHasta) {
      this.periodoError = 'Selecciona ambas fechas';
      return;
    }
    this.periodoError = '';
    this.periodoLoading = true;
    this.periodoResumen = null;
    this.periodoDiarios = [];
    this.periodoCajeros = [];

    // Las tres llamadas al SP en paralelo
    forkJoin({
      resumen: this.saleService.getReportePeriodo(
        this.periodoDesde, this.periodoHasta),
      diarios: this.saleService.getIngresosDiarios(
        this.periodoDesde, this.periodoHasta),
      cajeros: this.saleService.getRankingCajeros(
        this.periodoDesde, this.periodoHasta)
    }).subscribe({
      next: (data) => {
        this.periodoResumen = data.resumen;
        this.periodoDiarios = data.diarios || [];
        this.periodoCajeros = data.cajeros || [];
        this.periodoLoading = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.periodoError = 'Error al consultar el período';
        this.periodoLoading = false;
        this.cdr.detectChanges();
      }
    });
  }

  /** Las fuentes del PDF se descargan solo la primera vez que se genera un informe. */
  private fuentesPdf?: Promise<FuentesInforme>;
  private cargarFuentes(): Promise<FuentesInforme> {
    const base64 = async (url: string) => {
      const bytes = new Uint8Array(await (await fetch(url)).arrayBuffer());
      let binario = '';
      for (let i = 0; i < bytes.length; i += 0x8000) {
        binario += String.fromCharCode(...bytes.subarray(i, i + 0x8000));
      }
      return btoa(binario);
    };
    this.fuentesPdf ??= Promise.all([
      base64('fonts/BigShoulders-ExtraBold.ttf'),
      base64('fonts/InstrumentSans-Regular.ttf'),
      base64('fonts/InstrumentSans-SemiBold.ttf'),
    ]).then(([display, regular, semibold]) => ({ display, regular, semibold }));
    return this.fuentesPdf;
  }

  async generatePeriodPdf(): Promise<void> {
    if (!this.periodoResumen) return;
    this.generatingPdf = true;
    this.cdr.detectChanges();
    try {
      const pdf = informePeriodo(await this.cargarFuentes(), {
        desde: this.periodoDesde,
        hasta: this.periodoHasta,
        generado: new Date(),
        resumen: this.periodoResumen,
        diarios: this.periodoDiarios,
        // Las compras web antiguas guardaban al cliente como cajero: se agrupan como canal web
        cajeros: this.agruparCanalWeb(this.periodoCajeros),
      });
      pdf.save(`informe-ventas-${this.periodoDesde}-al-${this.periodoHasta}.pdf`);
    } catch (error) {
      console.error('Error generando PDF de período:', error);
    } finally {
      this.generatingPdf = false;
      this.cdr.detectChanges();
    }
  }

  private agruparCanalWeb(cajeros: any[]): any[] {
    const personal = new Set(this.nombresPersonal);
    const web = { cashier_name: VENTA_WEB, ventas_realizadas: 0, monto_total_vendido: 0 };
    const resto: any[] = [];
    for (const c of cajeros) {
      if (c.cashier_name === VENTA_WEB || (personal.size > 0 && !personal.has(c.cashier_name))) {
        web.ventas_realizadas += Number(c.ventas_realizadas) || 0;
        web.monto_total_vendido += Number(c.monto_total_vendido) || 0;
      } else {
        resto.push(c);
      }
    }
    return [...resto, ...(web.ventas_realizadas > 0 ? [web] : [])]
      .sort((a, b) => Number(b.monto_total_vendido) - Number(a.monto_total_vendido));
  }

  async generatePdf(): Promise<void> {
    if (!this.resumen) return;
    this.generatingPdf = true;
    this.cdr.detectChanges();
    try {
      const pdf = informeGeneral(await this.cargarFuentes(), { ...this.resumen, generado: new Date() });
      pdf.save(`resumen-general-${new Date().toLocaleDateString('en-CA')}.pdf`);
    } catch (error) {
      console.error('Error generando PDF:', error);
    } finally {
      this.generatingPdf = false;
      this.cdr.detectChanges();
    }
  }

  get ocupacionPct(): number {
    const t = this.resumen?.ocupacion.total;
    return t && t.capacidad ? Math.round(t.vendidos / t.capacidad * 100) : 0;
  }

  getBarWidth(value: number, max: number): string {
    if (max === 0) return '0%';
    return `${(value / max) * 100}%`;
  }

  getSaleTypeBadge(type: string): string {
    const badges: { [key: string]: string } = {
      'TICKET': 'badge-info',
      'SNACK':  'badge-warning',
      'MIXED':  'badge-primary'
    };
    return badges[type] || 'badge-info';
  }
}