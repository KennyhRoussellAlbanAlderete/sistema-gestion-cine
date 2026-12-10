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
import jsPDF from 'jspdf';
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

  loading: boolean = true;
  generatingPdf: boolean = false;
  reportDate: string = '';

  constructor(
    private saleService: SaleService,
    private movieService: MovieService,
    private ticketService: TicketService,
    private snackService: SnackService,
    private userService: UserService,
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
      summary: this.saleService.getSummary(),
      sales: this.saleService.getAll(),
      tickets: this.ticketService.getAll(),
      snackOrders: this.snackService.getAllOrders(),
      users: this.userService.getAll(),
      movies: this.movieService.getAll()
    }).subscribe({
      next: (data) => {
        // Validación defensiva contra valores nulos/indefinidos
        this.totalRevenue = data.summary?.totalRevenue || 0;
        this.totalSales = data.summary?.totalSales || 0;
        this.totalTicketsSold = data.tickets?.length || 0;
        this.totalSnackOrders = data.snackOrders?.length || 0;
        this.totalUsers = data.users?.length || 0;
        this.totalMovies = data.movies?.length || 0;

        const salesList = data.sales || [];
        this.recentSales = [...salesList]
          .sort((a, b) =>
            new Date(b.createdAt).getTime() -
            new Date(a.createdAt).getTime())
          .slice(0, 10);

        this.ticketSales = salesList.filter(s => s.saleType === 'TICKET').length;
        this.snackSales = salesList.filter(s => s.saleType === 'SNACK').length;
        this.mixedSales = salesList.filter(s => s.saleType === 'MIXED').length;

        // Películas más vendidas
        const movieCount: { [key: string]: { count: number; revenue: number } } = {};
        const activeTickets = (data.tickets || []).filter(t => t.status !== 'CANCELLED');

        activeTickets.forEach(ticket => {
          if (ticket.movieTitle) {
            if (!movieCount[ticket.movieTitle]) {
              movieCount[ticket.movieTitle] = { count: 0, revenue: 0 };
            }
            movieCount[ticket.movieTitle].count++;
            // Evitamos NaN forzando una evaluación numérica segura
            movieCount[ticket.movieTitle].revenue += Number(ticket.price || 0);
          }
        });

        this.topMovies = Object.entries(movieCount)
          .map(([title, itemData]) => ({
            title,
            count: itemData.count,
            revenue: itemData.revenue
          }))
          .sort((a, b) => b.count - a.count)
          .slice(0, 5);

        // Productos más solicitados
        const snackCount: { [key: string]: number } = {};
        (data.snackOrders || []).forEach(order => {
          if (order.items) {
            order.items.forEach(item => {
              if (item.productName) {
                if (!snackCount[item.productName]) {
                  snackCount[item.productName] = 0;
                }
                snackCount[item.productName] += Number(item.quantity || 0);
              }
            });
          }
        });

        this.topSnacks = Object.entries(snackCount)
          .map(([name, quantity]) => ({ name, quantity }))
          .sort((a, b) => b.quantity - a.quantity)
          .slice(0, 5);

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

  async generatePeriodPdf(): Promise<void> {
    if (!this.periodoResumen) return;
    this.generatingPdf = true;
    this.cdr.detectChanges();

    try {
      const pdf = new jsPDF('p', 'mm', 'a4');
      const pageW = pdf.internal.pageSize.getWidth();
      const pageH = pdf.internal.pageSize.getHeight();
      const margin = 18;
      const contentW = pageW - margin * 2;
      let y = 0;

      const RED:   [number,number,number] = [204, 10, 30];
      const RED2:  [number,number,number] = [160,  8, 24];
      const DARK:  [number,number,number] = [20,  20, 20];
      const MID:   [number,number,number] = [60,  60, 60];
      const GRAY:  [number,number,number] = [130,130,130];
      const LGRAY: [number,number,number] = [245,245,245];
      const MGRAY: [number,number,number] = [220,220,220];
      const WHITE: [number,number,number] = [255,255,255];
      const GREEN: [number,number,number] = [22, 163, 74];
      const AMBER: [number,number,number] = [202,138,  4];
      const BLUE:  [number,number,number] = [37, 99, 235];

      const fmt = (n: number) => `S/ ${Number(n||0).toFixed(2)}`;
      const trunc = (s: string, max: number) =>
        s && s.length > max ? s.substring(0, max - 1) + '…' : (s || '');

      const checkPage = (needed: number) => {
        if (y + needed > pageH - 20) { pdf.addPage(); y = 0; drawPageHeader(); }
      };

      const sectionTitle = (title: string) => {
        checkPage(16);
        pdf.setFillColor(...LGRAY);
        pdf.rect(margin, y, contentW, 10, 'F');
        pdf.setFillColor(...RED);
        pdf.rect(margin, y, 3, 10, 'F');
        pdf.setTextColor(...DARK);
        pdf.setFontSize(10);
        pdf.setFont('helvetica', 'bold');
        pdf.text(title.toUpperCase(), margin + 7, y + 6.8);
        y += 14;
      };

      const tableHeader = (cols: {label:string; x:number; align?:string}[], rowH=8) => {
        pdf.setFillColor(...DARK);
        pdf.rect(margin, y, contentW, rowH, 'F');
        pdf.setTextColor(...WHITE);
        pdf.setFontSize(7.5);
        pdf.setFont('helvetica', 'bold');
        cols.forEach(c => {
          const opts: any = c.align === 'right' ? { align: 'right' } : {};
          pdf.text(c.label, c.x, y + rowH - 2.2, opts);
        });
        y += rowH;
      };

      const tableRow = (
        cells: {text:string; x:number; color?:[number,number,number]; bold?:boolean; align?:string}[],
        idx: number, rowH=7
      ) => {
        checkPage(rowH + 2);
        if (idx % 2 === 0) {
          pdf.setFillColor(...LGRAY);
          pdf.rect(margin, y, contentW, rowH, 'F');
        }
        pdf.setFontSize(8);
        cells.forEach(c => {
          pdf.setTextColor(...(c.color ?? MID));
          pdf.setFont('helvetica', c.bold ? 'bold' : 'normal');
          const opts: any = c.align === 'right' ? { align: 'right' } : {};
          pdf.text(c.text, c.x, y + rowH - 2, opts);
        });
        y += rowH;
      };

      const drawPageHeader = () => {
        pdf.setFillColor(...DARK);
        pdf.rect(0, 0, pageW, 14, 'F');
        pdf.setFillColor(...RED);
        pdf.rect(0, 0, 4, 14, 'F');
        pdf.setTextColor(...WHITE);
        pdf.setFontSize(8);
        pdf.setFont('helvetica', 'bold');
        pdf.text('CINESYSTEM', margin + 2, 9);
        pdf.setFont('helvetica', 'normal');
        pdf.setTextColor(...GRAY);
        pdf.text(`Reporte por Período: ${this.periodoDesde} → ${this.periodoHasta}`, margin + 32, 9);
        pdf.setTextColor(...GRAY);
        pdf.text(this.reportDate, pageW - margin, 9, { align: 'right' });
        y = 20;
      };

      // ── PORTADA ──────────────────────────────────────────────
      pdf.setFillColor(...RED);
      pdf.rect(0, 0, pageW, 68, 'F');
      pdf.setFillColor(...RED2);
      pdf.rect(pageW - 28, 0, 28, 68, 'F');
      pdf.setTextColor(...WHITE);
      pdf.setFontSize(28);
      pdf.setFont('helvetica', 'bold');
      pdf.text('CINESYSTEM', margin, 28);
      pdf.setFillColor(...WHITE);
      pdf.rect(margin, 31, 38, 1, 'F');
      pdf.setFontSize(11);
      pdf.setFont('helvetica', 'normal');
      pdf.setTextColor(255, 200, 200);
      pdf.text('Sistema de Gestión de Cine', margin, 40);
      pdf.setFontSize(9);
      pdf.setTextColor(255, 230, 230);
      pdf.text(`REPORTE POR PERÍODO: ${this.periodoDesde}  →  ${this.periodoHasta}`, margin, 50);
      pdf.setFontSize(8);
      pdf.setTextColor(255, 210, 210);
      pdf.text(`Generado el ${this.reportDate}`, margin, 60);

      // KPI total en esquina
      pdf.setFillColor(...RED2);
      pdf.roundedRect(pageW - margin - 48, 10, 48, 48, 4, 4, 'F');
      pdf.setTextColor(...WHITE);
      pdf.setFontSize(7);
      pdf.setFont('helvetica', 'normal');
      pdf.text('INGRESOS DEL PERÍODO', pageW - margin - 24, 20, { align: 'center' });
      pdf.setFontSize(13);
      pdf.setFont('helvetica', 'bold');
      pdf.text(fmt(this.periodoResumen.ingresos_totales || 0), pageW - margin - 24, 34, { align: 'center' });
      pdf.setFontSize(7.5);
      pdf.setFont('helvetica', 'normal');
      pdf.setTextColor(255, 220, 220);
      pdf.text(`${this.periodoResumen.total_ventas || 0} venta(s)`, pageW - margin - 24, 44, { align: 'center' });

      y = 78;

      // ── KPIs del período ─────────────────────────────────────
      sectionTitle('Resumen del período');

      const pkpis = [
        { label: 'Ventas completadas', value: String(this.periodoResumen.total_ventas || 0),       color: RED },
        { label: 'Ingresos totales',   value: fmt(this.periodoResumen.ingresos_totales || 0),      color: GREEN },
        { label: 'Ticket promedio',    value: fmt(this.periodoResumen.ticket_promedio || 0),        color: BLUE },
      ];
      const pkpiW = contentW / 3 - 3;
      pkpis.forEach((k, i) => {
        const xk = margin + i * (pkpiW + 4.5);
        pdf.setFillColor(...WHITE);
        pdf.setDrawColor(...MGRAY);
        pdf.setLineWidth(0.3);
        pdf.roundedRect(xk, y, pkpiW, 22, 2, 2, 'FD');
        pdf.setFillColor(...k.color);
        pdf.roundedRect(xk, y, 3, 22, 2, 2, 'F');
        pdf.setTextColor(...DARK);
        pdf.setFontSize(13); pdf.setFont('helvetica', 'bold');
        pdf.text(k.value, xk + 8, y + 11);
        pdf.setFontSize(7); pdf.setFont('helvetica', 'normal');
        pdf.setTextColor(...GRAY);
        pdf.text(k.label, xk + 8, y + 18);
      });
      y += 30;

      // Desglose boletos vs dulcería
      const dw = contentW / 2 - 3;
      const desglose = [
        { label: 'Ingresos por boletos',  value: fmt(this.periodoResumen.ingresos_boletos || 0),  color: BLUE },
        { label: 'Ingresos por dulcería', value: fmt(this.periodoResumen.ingresos_dulceria || 0), color: AMBER },
      ];
      desglose.forEach((d, i) => {
        const xd = margin + i * (dw + 6);
        pdf.setFillColor(...LGRAY);
        pdf.roundedRect(xd, y, dw, 16, 2, 2, 'F');
        pdf.setFillColor(...d.color);
        pdf.roundedRect(xd, y, 3, 16, 2, 2, 'F');
        pdf.setTextColor(...GRAY); pdf.setFontSize(7.5); pdf.setFont('helvetica','normal');
        pdf.text(d.label, xd + 8, y + 7);
        pdf.setTextColor(...DARK); pdf.setFontSize(11); pdf.setFont('helvetica','bold');
        pdf.text(d.value, xd + 8, y + 14);
      });
      y += 24;

      // Tabla ingresos diarios
      if (this.periodoDiarios.length > 0) {
        sectionTitle('Ingresos por día');
        const dC1 = margin + 2, dC2 = margin + 60, dC3 = pageW - margin - 1;
        tableHeader([
          { label: 'Fecha',           x: dC1 },
          { label: 'Cantidad de ventas', x: dC2 },
          { label: 'Ingreso del día', x: dC3, align: 'right' },
        ]);
        this.periodoDiarios.forEach((d, i) => {
          tableRow([
            { text: String(d.fecha || ''),             x: dC1, color: MID },
            { text: String(d.cantidad_ventas || 0),    x: dC2, color: GRAY },
            { text: fmt(d.ingreso_dia),                x: dC3, color: GREEN, bold: true, align: 'right' },
          ], i);
        });
        y += 4;
      }

      // Tabla ranking cajeros
      if (this.periodoCajeros.length > 0) {
        sectionTitle('Ranking de cajeros');
        const cC1 = margin + 2, cC2 = margin + 16, cC3 = margin + 90, cC4 = pageW - margin - 1;
        tableHeader([
          { label: '#',      x: cC1 },
          { label: 'Cajero', x: cC2 },
          { label: 'Ventas', x: cC3 },
          { label: 'Total',  x: cC4, align: 'right' },
        ]);
        this.periodoCajeros.forEach((c, i) => {
          const rankColor: [number,number,number] =
            i === 0 ? AMBER : i === 1 ? [107,114,128] : i === 2 ? [120,53,15] : GRAY;
          tableRow([
            { text: String(i + 1),                    x: cC1, color: rankColor, bold: true },
            { text: trunc(c.cashier_name || '', 28),  x: cC2, color: DARK },
            { text: String(c.ventas_realizadas || 0), x: cC3, color: GRAY },
            { text: fmt(c.monto_total_vendido),       x: cC4, color: RED, bold: true, align: 'right' },
          ], i);
        });
      }

      // Pie de página
      const totalPages = (pdf as any).internal.getNumberOfPages();
      for (let p = 1; p <= totalPages; p++) {
        pdf.setPage(p);
        pdf.setDrawColor(...MGRAY);
        pdf.setLineWidth(0.2);
        pdf.line(margin, pageH - 14, pageW - margin, pageH - 14);
        pdf.setFontSize(7);
        pdf.setFont('helvetica', 'normal');
        pdf.setTextColor(...GRAY);
        pdf.text('CINESYSTEM — Sistema de Gestión de Cine', margin, pageH - 8);
        pdf.text('Documento confidencial. Uso interno.', margin, pageH - 4);
        pdf.setFont('helvetica', 'bold');
        pdf.setTextColor(...RED);
        pdf.text(`Pág. ${p} / ${totalPages}`, pageW - margin, pageH - 8, { align: 'right' });
        pdf.setFont('helvetica', 'normal');
        pdf.setTextColor(...GRAY);
        pdf.text(this.reportDate, pageW - margin, pageH - 4, { align: 'right' });
      }

      const fileName = `reporte-periodo-${this.periodoDesde}-${this.periodoHasta}.pdf`;
      pdf.save(fileName);

    } catch (error) {
      console.error('Error generando PDF de período:', error);
    } finally {
      this.generatingPdf = false;
      this.cdr.detectChanges();
    }
  }

  async generatePdf(): Promise<void> {
    this.generatingPdf = true;
    this.cdr.detectChanges();

    try {
      const pdf = new jsPDF('p', 'mm', 'a4');
      const pageW = pdf.internal.pageSize.getWidth();
      const pageH = pdf.internal.pageSize.getHeight();
      const margin = 18;
      const contentW = pageW - margin * 2;
      let y = 0;

      // ── PALETA ──────────────────────────────────────────────
      const RED:   [number,number,number] = [204, 10, 30];
      const RED2:  [number,number,number] = [160,  8, 24];
      const DARK:  [number,number,number] = [20,  20, 20];
      const MID:   [number,number,number] = [60,  60, 60];
      const GRAY:  [number,number,number] = [130,130,130];
      const LGRAY: [number,number,number] = [245,245,245];
      const MGRAY: [number,number,number] = [220,220,220];
      const WHITE: [number,number,number] = [255,255,255];
      const GREEN: [number,number,number] = [22, 163, 74];
      const AMBER: [number,number,number] = [202,138,  4];
      const BLUE:  [number,number,number] = [37, 99, 235];

      // ── HELPERS ─────────────────────────────────────────────
      const fmt = (n: number) => `S/ ${Number(n||0).toFixed(2)}`;
      const trunc = (s: string, max: number) =>
        s && s.length > max ? s.substring(0, max - 1) + '…' : (s || '');

      const checkPage = (needed: number) => {
        if (y + needed > pageH - 20) { pdf.addPage(); y = 0; drawPageHeader(); }
      };

      // Línea separadora sutil
      const separator = (yy: number) => {
        pdf.setDrawColor(...MGRAY);
        pdf.setLineWidth(0.2);
        pdf.line(margin, yy, pageW - margin, yy);
      };

      // Título de sección
      const sectionTitle = (title: string, icon?: string) => {
        checkPage(16);
        pdf.setFillColor(...LGRAY);
        pdf.rect(margin, y, contentW, 10, 'F');
        pdf.setFillColor(...RED);
        pdf.rect(margin, y, 3, 10, 'F');
        pdf.setTextColor(...DARK);
        pdf.setFontSize(10);
        pdf.setFont('helvetica', 'bold');
        pdf.text((icon ? icon + '  ' : '') + title.toUpperCase(), margin + 7, y + 6.8);
        y += 14;
      };

      // Barra de progreso
      const progressBar = (
        xPos: number, yPos: number, w: number, h: number,
        value: number, max: number,
        color: [number,number,number]
      ) => {
        pdf.setFillColor(...MGRAY);
        pdf.roundedRect(xPos, yPos, w, h, h/2, h/2, 'F');
        const fill = max > 0 ? Math.max((value / max) * w, 1) : 0;
        if (fill > 0) {
          pdf.setFillColor(...color);
          pdf.roundedRect(xPos, yPos, fill, h, h/2, h/2, 'F');
        }
      };

      // Tabla — fila cabecera
      const tableHeader = (cols: {label:string; x:number; align?:string}[], rowH=8) => {
        pdf.setFillColor(...DARK);
        pdf.rect(margin, y, contentW, rowH, 'F');
        pdf.setTextColor(...WHITE);
        pdf.setFontSize(7.5);
        pdf.setFont('helvetica', 'bold');
        cols.forEach(c => {
          const opts: any = c.align === 'right' ? { align: 'right' } : {};
          pdf.text(c.label, c.x, y + rowH - 2.2, opts);
        });
        y += rowH;
      };

      // Tabla — fila de dato
      const tableRow = (
        cells: {text:string; x:number; color?:[number,number,number]; bold?:boolean; align?:string}[],
        idx: number, rowH=7
      ) => {
        checkPage(rowH + 2);
        if (idx % 2 === 0) {
          pdf.setFillColor(...LGRAY);
          pdf.rect(margin, y, contentW, rowH, 'F');
        }
        pdf.setFontSize(8);
        cells.forEach(c => {
          pdf.setTextColor(...(c.color ?? MID));
          pdf.setFont('helvetica', c.bold ? 'bold' : 'normal');
          const opts: any = c.align === 'right' ? { align: 'right' } : {};
          pdf.text(c.text, c.x, y + rowH - 2, opts);
        });
        y += rowH;
      };

      // Mini-badge de texto en PDF
      const badge = (text: string, xPos: number, yPos: number,
                     bg: [number,number,number], fg: [number,number,number]) => {
        const tw = pdf.getTextWidth(text);
        pdf.setFillColor(...bg);
        pdf.roundedRect(xPos - 1, yPos - 4, tw + 4, 5.5, 1, 1, 'F');
        pdf.setTextColor(...fg);
        pdf.setFontSize(7);
        pdf.setFont('helvetica', 'bold');
        pdf.text(text, xPos + 1, yPos);
      };

      // ── HEADER DE PÁGINA (páginas 2+) ───────────────────────
      const drawPageHeader = () => {
        pdf.setFillColor(...DARK);
        pdf.rect(0, 0, pageW, 14, 'F');
        pdf.setFillColor(...RED);
        pdf.rect(0, 0, 4, 14, 'F');
        pdf.setTextColor(...WHITE);
        pdf.setFontSize(8);
        pdf.setFont('helvetica', 'bold');
        pdf.text('CINESYSTEM', margin + 2, 9);
        pdf.setFont('helvetica', 'normal');
        pdf.setTextColor(...GRAY);
        pdf.text('Reporte general del Sistema', margin + 32, 9);
        pdf.setTextColor(...GRAY);
        pdf.text(this.reportDate, pageW - margin, 9, { align: 'right' });
        y = 20;
      };

      // ════════════════════════════════════════════════════════
      // PÁGINA 1 — PORTADA COMPLETA
      // ════════════════════════════════════════════════════════
      // Bloque rojo superior
      pdf.setFillColor(...RED);
      pdf.rect(0, 0, pageW, 68, 'F');

      // Acento decorativo esquina superior derecha
      pdf.setFillColor(...RED2);
      pdf.rect(pageW - 28, 0, 28, 68, 'F');
      pdf.setFillColor(255,255,255,0.05);

      // Nombre empresa
      pdf.setTextColor(...WHITE);
      pdf.setFontSize(28);
      pdf.setFont('helvetica', 'bold');
      pdf.text('CINESYSTEM', margin, 28);

      // Línea blanca decorativa bajo el nombre
      pdf.setFillColor(...WHITE);
      pdf.rect(margin, 31, 38, 1, 'F');

      // Subtítulo
      pdf.setFontSize(11);
      pdf.setFont('helvetica', 'normal');
      pdf.setTextColor(255, 200, 200);
      pdf.text('Sistema de Gestión de Cine', margin, 40);

      // Tipo de reporte
      pdf.setFontSize(9);
      pdf.setTextColor(255, 230, 230);
      pdf.text('REPORTE GENERAL DEL SISTEMA', margin, 50);

      // Fecha en la portada
      pdf.setFontSize(8);
      pdf.setTextColor(255, 210, 210);
      pdf.text(`Generado el ${this.reportDate}`, margin, 60);

      // Ingreso total — caja en esquina superior derecha
      pdf.setFillColor(...RED2);
      pdf.roundedRect(pageW - margin - 48, 10, 48, 48, 4, 4, 'F');
      pdf.setTextColor(...WHITE);
      pdf.setFontSize(7);
      pdf.setFont('helvetica', 'normal');
      pdf.text('INGRESOS TOTALES', pageW - margin - 24, 20, { align: 'center' });
      pdf.setFontSize(14);
      pdf.setFont('helvetica', 'bold');
      pdf.text(fmt(this.totalRevenue), pageW - margin - 24, 34, { align: 'center' });
      pdf.setFontSize(7.5);
      pdf.setFont('helvetica', 'normal');
      pdf.setTextColor(255, 220, 220);
      pdf.text(`${this.totalSales} venta(s) completada(s)`, pageW - margin - 24, 44, { align: 'center' });

      y = 78;

      // ── RESUMEN EJECUTIVO (6 KPIs en 2 filas de 3) ──────────
      sectionTitle('Resumen ejecutivo');

      const kpis = [
        { label: 'Total de ventas',      value: String(this.totalSales),        sub: 'transacciones',   color: RED },
        { label: 'Boletos vendidos',  value: String(this.totalTicketsSold),  sub: 'entradas',        color: RED },
        { label: 'Pedidos de dulcería',  value: String(this.totalSnackOrders),  sub: 'pedidos',         color: RED },
        { label: 'Usuarios',          value: String(this.totalUsers),        sub: 'registrados',     color: RED },
        { label: 'Películas',         value: String(this.totalMovies),       sub: 'en catálogo',     color: RED },
        { label: 'Ticket promedio',
          value: this.totalSales > 0
            ? fmt(this.totalRevenue / this.totalSales)
            : 'S/ 0.00',
          sub: 'por venta',
          color: RED },
      ];

      const kpiW = contentW / 3 - 3;
      const kpiH = 22;
      kpis.forEach((k, i) => {
        const col = i % 3;
        const row = Math.floor(i / 3);
        const xk = margin + col * (kpiW + 4.5);
        const yk = y + row * (kpiH + 4);
        pdf.setFillColor(...WHITE);
        pdf.setDrawColor(...MGRAY);
        pdf.setLineWidth(0.3);
        pdf.roundedRect(xk, yk, kpiW, kpiH, 2, 2, 'FD');
        // Acento de color izquierdo
        pdf.setFillColor(...k.color);
        pdf.roundedRect(xk, yk, 3, kpiH, 2, 2, 'F');
        // Valor principal
        pdf.setTextColor(...DARK);
        pdf.setFontSize(13);
        pdf.setFont('helvetica', 'bold');
        pdf.text(k.value, xk + 8, yk + 11);
        // Label
        pdf.setFontSize(7);
        pdf.setFont('helvetica', 'normal');
        pdf.setTextColor(...GRAY);
        pdf.text(k.label, xk + 8, yk + 17);
      });
      y += 2 * (kpiH + 4) + 6;

      // ── VENTAS POR TIPO ──────────────────────────────────────
      sectionTitle('Distribución de Ventas por tipo');

      const salesTypes = [
        { label: 'Solo boletos',  value: this.ticketSales, color: RED },
        { label: 'Solo dulcería', value: this.snackSales,  color: RED },
        { label: 'Ventas mixtas', value: this.mixedSales,  color: RED },
      ];
      const totalST = this.ticketSales + this.snackSales + this.mixedSales || 1;

      salesTypes.forEach(st => {
        checkPage(14);
        const pct = (st.value / totalST * 100).toFixed(1);
        const barX  = margin + 54;
        const barW2 = contentW - 54;
        const barH2 = 7;
        // Label y cantidad
        pdf.setFontSize(8.5);
        pdf.setFont('helvetica', 'normal');
        pdf.setTextColor(...MID);
        pdf.text(st.label, margin, y + 5.5);
        pdf.setFont('helvetica', 'bold');
        pdf.setTextColor(...DARK);
        pdf.text(String(st.value), margin + 44, y + 5.5);
        // Barra de fondo
        pdf.setFillColor(...MGRAY);
        pdf.roundedRect(barX, y, barW2, barH2, barH2/2, barH2/2, 'F');
        // Barra rellena
        const fillW = totalST > 0 ? Math.max((st.value / totalST) * barW2, 2) : 0;
        if (fillW > 0) {
          pdf.setFillColor(...RED);
          pdf.roundedRect(barX, y, fillW, barH2, barH2/2, barH2/2, 'F');
        }
        // Porcentaje DENTRO de la barra (blanco si cabe, gris oscuro si es muy corta)
        pdf.setFontSize(6.5);
        pdf.setFont('helvetica', 'bold');
        const pctText = `${pct}%`;
        const pctW = pdf.getTextWidth(pctText);
        if (fillW > pctW + 4) {
          pdf.setTextColor(...WHITE);
          pdf.text(pctText, barX + fillW - pctW - 2, y + barH2 - 1.8);
        } else {
          pdf.setTextColor(...MID);
          pdf.text(pctText, barX + fillW + 2, y + barH2 - 1.8);
        }
        y += 12;
      });
      y += 4;

      // ── PELÍCULAS MÁS VENDIDAS ───────────────────────────────
      sectionTitle('Películas más vendidas');

      if (this.topMovies.length === 0) {
        pdf.setFontSize(9); pdf.setTextColor(...GRAY);
        pdf.text('Sin datos disponibles', margin, y); y += 10;
      } else {
        const maxCount = this.topMovies[0]?.count || 1;
        const medals = ['🥇','🥈','🥉'];
        this.topMovies.forEach((movie, i) => {
          checkPage(18);
          // Fondo alterno
          if (i % 2 === 0) {
            pdf.setFillColor(...LGRAY);
            pdf.rect(margin, y, contentW, 16, 'F');
          }
          // Posición
          pdf.setFillColor(...(i === 0 ? [202,138,4] : i === 1 ? [107,114,128] : i === 2 ? [120,53,15] : MGRAY) as [number,number,number]);
          pdf.roundedRect(margin + 1, y + 2, 10, 12, 1.5, 1.5, 'F');
          pdf.setTextColor(...WHITE);
          pdf.setFontSize(8);
          pdf.setFont('helvetica', 'bold');
          pdf.text(String(i + 1), margin + 6, y + 9.5, { align: 'center' });
          // Título película
          pdf.setTextColor(...DARK);
          pdf.setFontSize(9);
          pdf.setFont('helvetica', 'bold');
          pdf.text(trunc(movie.title, 28), margin + 14, y + 7);
          // Cantidad boletos (derecha, misma línea que título)
          pdf.setTextColor(...GRAY);
          pdf.setFontSize(7.5);
          pdf.setFont('helvetica', 'normal');
          pdf.text(`${movie.count} boleto(s)`, pageW - margin - 1, y + 7, { align: 'right' });
          // Barra con monto incrustado
          const mvBarX = margin + 14;
          const mvBarW = contentW - 14;
          const mvBarH = 6;
          const mvFill = maxCount > 0 ? Math.max((movie.count / maxCount) * mvBarW, 2) : 0;
          pdf.setFillColor(...MGRAY);
          pdf.roundedRect(mvBarX, y + 8.5, mvBarW, mvBarH, mvBarH/2, mvBarH/2, 'F');
          if (mvFill > 0) {
            pdf.setFillColor(...RED);
            pdf.roundedRect(mvBarX, y + 8.5, mvFill, mvBarH, mvBarH/2, mvBarH/2, 'F');
          }
          // Monto DENTRO de la barra rellena
          const mvAmt = fmt(movie.revenue);
          const mvAmtW = pdf.getTextWidth(mvAmt);
          pdf.setFontSize(6.5);
          pdf.setFont('helvetica', 'bold');
          if (mvFill > mvAmtW + 4) {
            pdf.setTextColor(...WHITE);
            pdf.text(mvAmt, mvBarX + mvFill - mvAmtW - 2, y + 8.5 + mvBarH - 1.5);
          } else {
            pdf.setTextColor(...RED);
            pdf.text(mvAmt, mvBarX + mvFill + 2, y + 8.5 + mvBarH - 1.5);
          }
          y += 18;
        });
      }
      y += 4;

      // ── PRODUCTOS MÁS SOLICITADOS ────────────────────────────
      sectionTitle('Productos más solicitados (Dulcería)');

      if (this.topSnacks.length === 0) {
        pdf.setFontSize(9); pdf.setTextColor(...GRAY);
        pdf.text('Sin datos disponibles', margin, y); y += 10;
      } else {
        const maxQty = this.topSnacks[0]?.quantity || 1;
        this.topSnacks.forEach((snack, i) => {
          checkPage(14);
          if (i % 2 === 0) {
            pdf.setFillColor(...LGRAY);
            pdf.rect(margin, y, contentW, 12, 'F');
          }
          pdf.setFillColor(...AMBER);
          pdf.roundedRect(margin + 1, y + 1.5, 10, 9, 1.5, 1.5, 'F');
          pdf.setTextColor(...WHITE);
          pdf.setFontSize(8);
          pdf.setFont('helvetica', 'bold');
          pdf.text(String(i + 1), margin + 6, y + 8, { align: 'center' });
          pdf.setTextColor(...DARK);
          pdf.setFontSize(8.5);
          pdf.setFont('helvetica', 'bold');
          pdf.text(trunc(snack.name, 28), margin + 14, y + 7);
          // Cantidad (derecha, línea del nombre)
          pdf.setTextColor(...GRAY);
          pdf.setFontSize(7.5);
          pdf.setFont('helvetica', 'normal');
          pdf.text(`${snack.quantity} und.`, pageW - margin - 1, y + 7, { align: 'right' });
          // Barra con cantidad incrustada
          const skBarX = margin + 14;
          const skBarW = contentW - 14;
          const skBarH = 5.5;
          const skFill = maxQty > 0 ? Math.max((snack.quantity / maxQty) * skBarW, 2) : 0;
          pdf.setFillColor(...MGRAY);
          pdf.roundedRect(skBarX, y + 8.5, skBarW, skBarH, skBarH/2, skBarH/2, 'F');
          if (skFill > 0) {
            pdf.setFillColor(...AMBER);
            pdf.roundedRect(skBarX, y + 8.5, skFill, skBarH, skBarH/2, skBarH/2, 'F');
          }
          const skQtyTxt = `${snack.quantity} und.`;
          const skQtyW = pdf.getTextWidth(skQtyTxt);
          pdf.setFontSize(6);
          pdf.setFont('helvetica', 'bold');
          if (skFill > skQtyW + 4) {
            pdf.setTextColor(...WHITE);
            pdf.text(skQtyTxt, skBarX + skFill - skQtyW - 2, y + 8.5 + skBarH - 1.2);
          } else {
            pdf.setTextColor(...MID);
            pdf.text(skQtyTxt, skBarX + skFill + 2, y + 8.5 + skBarH - 1.2);
          }
          y += 17;
        });
      }
      y += 4;

      // ── ÚLTIMAS VENTAS ───────────────────────────────────────
      sectionTitle('Últimas 10 Ventas');

      // Columnas tabla ventas
      const C_ID    = margin + 2;
      const C_CLI   = margin + 14;
      const C_CAJA  = margin + 62;
      const C_TIPO  = margin + 100;
      const C_EST   = margin + 121;
      const C_FECHA = margin + 147;
      const C_TOT   = pageW - margin - 1;
      const ROW_H   = 9;

      tableHeader([
        { label: 'ID',      x: C_ID },
        { label: 'Cliente', x: C_CLI },
        { label: 'Cajero',  x: C_CAJA },
        { label: 'Tipo',    x: C_TIPO },
        { label: 'Estado',  x: C_EST },
        { label: 'Fecha',   x: C_FECHA },
        { label: 'Total',   x: C_TOT, align: 'right' },
      ], ROW_H);

      if (this.recentSales.length === 0) {
        pdf.setFontSize(8); pdf.setTextColor(...GRAY);
        pdf.text('Sin ventas registradas', margin, y + 5); y += 10;
      } else {
        this.recentSales.forEach((sale, i) => {
          checkPage(ROW_H + 2);
          const dt = sale.createdAt ? new Date(sale.createdAt) : new Date();
          const fecha = `${dt.getDate().toString().padStart(2,'0')}/${(dt.getMonth()+1).toString().padStart(2,'0')}/${dt.getFullYear()}`;
          const tipoColor: [number,number,number] =
            sale.saleType === 'TICKET' ? BLUE : sale.saleType === 'SNACK' ? AMBER : RED;
          const estColor: [number,number,number] =
            sale.status === 'COMPLETED' ? GREEN : sale.status === 'CANCELLED' ? [220,38,38] : AMBER;

          // Fondo alterno
          if (i % 2 === 0) {
            pdf.setFillColor(...LGRAY);
            pdf.rect(margin, y, contentW, ROW_H, 'F');
          }
          // Línea divisoria inferior suave
          pdf.setDrawColor(...MGRAY);
          pdf.setLineWidth(0.15);
          pdf.line(margin, y + ROW_H, pageW - margin, y + ROW_H);

          pdf.setFontSize(8);
          const yTxt = y + ROW_H - 2.5;

          // ID
          pdf.setTextColor(...GRAY); pdf.setFont('helvetica','normal');
          pdf.text(`#${sale.id}`, C_ID, yTxt);
          // Cliente
          pdf.setTextColor(...DARK); pdf.setFont('helvetica','bold');
          pdf.text(trunc(sale.username || 'Anónimo', 16), C_CLI, yTxt);
          // Cajero
          pdf.setTextColor(...MID); pdf.setFont('helvetica','normal');
          pdf.text(trunc(sale.cashierName || sale.username || '—', 16), C_CAJA, yTxt);
          // Tipo — mini badge de color
          pdf.setFontSize(7); pdf.setFont('helvetica','bold');
          const tipoTxt = sale.saleType || 'MIXED';
          const tipoTW = pdf.getTextWidth(tipoTxt);
          pdf.setFillColor(...tipoColor);
          pdf.roundedRect(C_TIPO - 1, y + 2, tipoTW + 4, 5, 1, 1, 'F');
          pdf.setTextColor(...WHITE);
          pdf.text(tipoTxt, C_TIPO + 1, y + 6);
          // Estado — mini badge
          const estTxt = sale.status || 'PENDING';
          const estTW = pdf.getTextWidth(estTxt);
          pdf.setFillColor(...estColor);
          pdf.roundedRect(C_EST - 1, y + 2, estTW + 4, 5, 1, 1, 'F');
          pdf.setTextColor(...WHITE);
          pdf.text(estTxt, C_EST + 1, y + 6);
          // Fecha
          pdf.setFontSize(8); pdf.setFont('helvetica','normal');
          pdf.setTextColor(...GRAY);
          pdf.text(fecha, C_FECHA, yTxt);
          // Total
          pdf.setTextColor(...RED); pdf.setFont('helvetica','bold');
          pdf.text(fmt(sale.total), C_TOT, yTxt, { align: 'right' });

          y += ROW_H;
        });

        // Fila de total general al final
        y += 2;
        pdf.setFillColor(...DARK);
        pdf.rect(margin, y, contentW, 9, 'F');
        pdf.setTextColor(...WHITE);
        pdf.setFontSize(8.5);
        pdf.setFont('helvetica', 'bold');
        pdf.text('TOTAL MOSTRADO', C_CLI, y + 6);
        const totalMostrado = this.recentSales
          .filter(s => s.status !== 'CANCELLED')
          .reduce((sum, s) => sum + Number(s.total || 0), 0);
        pdf.setTextColor(255, 200, 200);
        pdf.text(fmt(totalMostrado), C_TOT, y + 6, { align: 'right' });
        y += 12;
      }

      // ── REPORTE POR PERÍODO (si hay datos cargados) ──────────
      if (this.periodoResumen) {
        pdf.addPage();
        drawPageHeader();

        sectionTitle(`Reporte por Período: ${this.periodoDesde} → ${this.periodoHasta}`);

        // Tres KPIs del período
        const pkpis = [
          { label: 'Ventas completadas',  value: String(this.periodoResumen.total_ventas || 0),                               color: RED },
          { label: 'Ingresos totales',    value: fmt(this.periodoResumen.ingresos_totales || 0),                              color: GREEN },
          { label: 'Ticket promedio',     value: fmt(this.periodoResumen.ticket_promedio || 0),                               color: BLUE },
        ];
        const pkpiW = contentW / 3 - 3;
        pkpis.forEach((k, i) => {
          const xk = margin + i * (pkpiW + 4.5);
          pdf.setFillColor(...WHITE);
          pdf.setDrawColor(...MGRAY);
          pdf.setLineWidth(0.3);
          pdf.roundedRect(xk, y, pkpiW, 22, 2, 2, 'FD');
          pdf.setFillColor(...k.color);
          pdf.roundedRect(xk, y, 3, 22, 2, 2, 'F');
          pdf.setTextColor(...DARK);
          pdf.setFontSize(13); pdf.setFont('helvetica', 'bold');
          pdf.text(k.value, xk + 8, y + 11);
          pdf.setFontSize(7); pdf.setFont('helvetica', 'normal');
          pdf.setTextColor(...GRAY);
          pdf.text(k.label, xk + 8, y + 18);
        });
        y += 30;

        // Desglose boletos vs dulcería
        const desglose = [
          { label: 'Ingresos por boletos',  value: fmt(this.periodoResumen.ingresos_boletos || 0),  color: BLUE },
          { label: 'Ingresos por dulcería', value: fmt(this.periodoResumen.ingresos_dulceria || 0), color: AMBER },
        ];
        const dw = contentW / 2 - 3;
        desglose.forEach((d, i) => {
          const xd = margin + i * (dw + 6);
          pdf.setFillColor(...LGRAY);
          pdf.roundedRect(xd, y, dw, 16, 2, 2, 'F');
          pdf.setFillColor(...d.color);
          pdf.roundedRect(xd, y, 3, 16, 2, 2, 'F');
          pdf.setTextColor(...GRAY); pdf.setFontSize(7.5); pdf.setFont('helvetica','normal');
          pdf.text(d.label, xd + 8, y + 7);
          pdf.setTextColor(...DARK); pdf.setFontSize(11); pdf.setFont('helvetica','bold');
          pdf.text(d.value, xd + 8, y + 14);
        });
        y += 24;

        // Tabla ingresos diarios
        if (this.periodoDiarios.length > 0) {
          sectionTitle('Ingresos por día');
          const dC1 = margin + 2, dC2 = margin + 60, dC3 = pageW - margin - 1;
          tableHeader([
            { label: 'Fecha',            x: dC1 },
            { label: 'Cantidad de ventas',  x: dC2 },
            { label: 'Ingreso del día',  x: dC3, align: 'right' },
          ]);
          this.periodoDiarios.forEach((d, i) => {
            tableRow([
              { text: String(d.fecha || ''),                          x: dC1, color: MID },
              { text: String(d.cantidad_ventas || 0),                  x: dC2, color: GRAY },
              { text: fmt(d.ingreso_dia),                              x: dC3, color: GREEN, bold: true, align: 'right' },
            ], i);
          });
          y += 4;
        }

        // Tabla ranking cajeros
        if (this.periodoCajeros.length > 0) {
          sectionTitle('Ranking de cajeros');
          const cC1 = margin + 2, cC2 = margin + 16, cC3 = margin + 90, cC4 = pageW - margin - 1;
          tableHeader([
            { label: '#',         x: cC1 },
            { label: 'Cajero',    x: cC2 },
            { label: 'Ventas',    x: cC3 },
            { label: 'Total',     x: cC4, align: 'right' },
          ]);
          this.periodoCajeros.forEach((c, i) => {
            const rankColor: [number,number,number] =
              i === 0 ? AMBER : i === 1 ? [107,114,128] : i === 2 ? [120,53,15] : GRAY;
            tableRow([
              { text: String(i + 1),                          x: cC1, color: rankColor, bold: true },
              { text: trunc(c.cashier_name || '', 28),        x: cC2, color: DARK },
              { text: String(c.ventas_realizadas || 0),       x: cC3, color: GRAY },
              { text: fmt(c.monto_total_vendido),             x: cC4, color: RED, bold: true, align: 'right' },
            ], i);
          });
        }
      }

      // ── PIE DE PÁGINA EN TODAS LAS PÁGINAS ──────────────────
      const totalPages = (pdf as any).internal.getNumberOfPages();
      for (let p = 1; p <= totalPages; p++) {
        pdf.setPage(p);
        // Línea divisoria
        pdf.setDrawColor(...MGRAY);
        pdf.setLineWidth(0.2);
        pdf.line(margin, pageH - 14, pageW - margin, pageH - 14);
        // Contenido pie
        pdf.setFontSize(7);
        pdf.setFont('helvetica', 'normal');
        pdf.setTextColor(...GRAY);
        pdf.text('CINESYSTEM — Sistema de Gestión de Cine', margin, pageH - 8);
        pdf.text('Documento confidencial. Uso interno.', margin, pageH - 4);
        pdf.setFont('helvetica', 'bold');
        pdf.setTextColor(...RED);
        pdf.text(`Pág. ${p} / ${totalPages}`, pageW - margin, pageH - 8, { align: 'right' });
        pdf.setFont('helvetica', 'normal');
        pdf.setTextColor(...GRAY);
        pdf.text(this.reportDate, pageW - margin, pageH - 4, { align: 'right' });
      }

      const fileName = `reporte-cinesystem-${new Date().toLocaleDateString('en-CA')}.pdf`;
      pdf.save(fileName);

    } catch (error) {
      console.error('Error generando PDF:', error);
    } finally {
      this.generatingPdf = false;
      this.cdr.detectChanges();
    }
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