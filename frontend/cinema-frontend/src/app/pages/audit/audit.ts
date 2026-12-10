import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TablaPaginada, PaginadorComponent } from '../../shared/tabla/tabla';
import { EstadoPipe } from '../../shared/pipes/formato';
import { SidebarComponent } from '../../shared/sidebar/sidebar';
import { AuditService } from '../../core/services/audit.service';
import { AuditLog } from '../../models/audit.model';

@Component({
  selector: 'app-audit',
  standalone: true,
  imports: [CommonModule, FormsModule, SidebarComponent, PaginadorComponent, EstadoPipe],
  templateUrl: './audit.html',
  styleUrl: './audit.css'
})
export class AuditComponent implements OnInit {

  logs: AuditLog[] = [];
  filteredLogs: AuditLog[] = [];
  /** Paginación sobre los registros ya filtrados (20 por página). */
  tabla = new TablaPaginada<AuditLog>(() => '', () => '', 20);
  loading: boolean = false;
  alertMessage: string = '';
  alertType: string = '';

  // Filtros
  filterService: string = '';
  filterAction: string = '';
  filterUser: string = '';

  services: string[] = [
    'auth-service', 'movie-service', 'showing-service',
    'ticket-service', 'snack-service', 'sale-service',
    'access-service'
  ];
  actions: string[] = ['CREATE', 'UPDATE', 'DELETE'];

  constructor(
    private auditService: AuditService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadAll();
  }

  loadAll(): void {
    this.loading = true;
    this.auditService.getAll().subscribe({
      next: (data) => {
        this.logs = [...data].sort((a, b) => b.id - a.id);
        this.applyFilters();
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.loading = false;
        this.showAlert('Error al cargar registros de auditoría', 'danger');
      }
    });
  }

  applyFilters(): void {
    this.filteredLogs = this.logs.filter(log => {
      const matchService = !this.filterService ||
        log.service === this.filterService;
      const matchAction = !this.filterAction ||
        log.action === this.filterAction;
      const q = this.filterUser.trim().toLowerCase();
      const matchUser = !q ||
        `${log.performedBy ?? ''} ${log.entity ?? ''} ${log.entityId ?? ''} ${log.details ?? ''}`
          .toLowerCase().includes(q);
      return matchService && matchAction && matchUser;
    });
    this.tabla.datos = this.filteredLogs;
    this.tabla.reiniciar();
    this.cdr.detectChanges();
  }

  clearFilters(): void {
    this.filterService = '';
    this.filterAction = '';
    this.filterUser = '';
    this.applyFilters();
  }

  getCount(action: string): number {
    return this.filteredLogs.filter(l => l.action === action).length;
  }

  getBadgeClass(action: string): string {
    const map: { [key: string]: string } = {
      'CREATE': 'badge-success',
      'UPDATE': 'badge-warning',
      'DELETE': 'badge-danger'
    };
    return map[action] || 'badge-info';
  }

  getServiceBadge(service: string): string {
    const map: { [key: string]: string } = {
      'auth-service':    '#6366f1',
      'movie-service':   '#0ea5e9',
      'showing-service': '#8b5cf6',
      'ticket-service':  '#f59e0b',
      'snack-service':   '#10b981',
      'sale-service':    '#e11d48',
      'access-service':  '#64748b'
    };
    return map[service] || '#374151';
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
