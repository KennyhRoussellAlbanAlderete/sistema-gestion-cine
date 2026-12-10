import { Component, OnInit, ChangeDetectorRef, inject } from '@angular/core';
import { SidebarComponent } from '../../shared/sidebar/sidebar';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AccessService } from '../../core/services/access.service';
import { TicketService } from '../../core/services/ticket.service';
import { AuthService } from '../../core/services/auth.service';
import { AccessLog, AccessRequest } from '../../models/access.model';
import { Ticket } from '../../models/ticket.model';
import { EstadoPipe } from '../../shared/pipes/formato';

@Component({
  selector: 'app-access',
  standalone: true,
  imports: [EstadoPipe, CommonModule, SidebarComponent, FormsModule],
  templateUrl: './access.html',
  styleUrl: './access.css'
})
export class AccessComponent implements OnInit {
  /** Acciones destructivas solo para administradores (el backend también lo exige). */
  readonly esAdmin = inject(AuthService).isAdmin();


  logs: AccessLog[] = [];
  tickets: Ticket[] = [];
  showModal: boolean = false;
  alertMessage: string = '';
  alertType: string = '';
  totalGranted: number = 0;
  totalDenied: number = 0;

  accessRequest: AccessRequest = {
    ticketId: 0, validatedBy: ''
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
    private accessService: AccessService,
    private ticketService: TicketService,
    private authService: AuthService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadLogs();
  }

  loadLogs(): void {
    this.isLoading = true;
    this.accessService.getAll().subscribe({
      next: (data) => {
        this.isLoading = false;
        this.logs = data.reverse();
        this.totalGranted = data.filter(l => l.status === 'GRANTED').length;
        this.totalDenied = data.filter(l => l.status === 'DENIED').length;
        this.cdr.detectChanges();
      },
      error: () => this.showAlert('Error al cargar accesos', 'danger')
    });
  }

  openModal(): void {
    this.accessRequest.validatedBy = this.authService.getUsername();
    this.accessRequest.ticketId = 0;
    this.ticketIdInput = '';
    this.showModal = true;
  }

  ticketIdInput: string = '';
  isValidating  = false;
  modalError    = '';
  modalSuccess  = '';

  onTicketIdInput(): void {
    const n = parseInt(this.ticketIdInput, 10);
    this.accessRequest.ticketId = isNaN(n) ? 0 : n;
  }

  closeModal(): void {
    this.showModal    = false;
    this.isValidating = false;
    this.modalError   = '';
    this.modalSuccess = '';
    this.ticketIdInput = '';
    this.accessRequest.ticketId = 0;
  }

  validateAccess(): void {
    this.isValidating = true;
    this.modalError   = '';
    this.modalSuccess = '';
    this.accessService.validate(this.accessRequest).subscribe({
      next: (result) => {
        this.isValidating = false;
        if (result.status === 'GRANTED') {
          this.modalSuccess = '✅ Acceso PERMITIDO — Boleto #' + this.accessRequest.ticketId;
          setTimeout(() => {
            this.closeModal();
            this.loadLogs();
          }, 1800);
        } else {
          this.modalError = '❌ Acceso DENEGADO: ' + (result.denialReason || 'Boleto no válido');
        }
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.isValidating = false;
        this.modalError   = err?.error?.message || 'Boleto no encontrado o ya utilizado';
        this.cdr.detectChanges();
      }
    });
  }

  deleteLog(id: number): void {
    this.openConfirm(
      'Eliminar registro',
      '¿Seguro que deseas eliminar este registro de acceso del historial?',
      () => this._doDeleteLog(id)
    );
  }
  _doDeleteLog(id: number): void {
    this.accessService.delete(id).subscribe({
      next: () => {
        this.showAlert('Registro eliminado correctamente', 'success');
        this.loadLogs();
      },
      error: () => this.showAlert('Error al eliminar', 'danger')
    });
  }

  getBadgeClass(status: string): string {
    return status === 'GRANTED' ? 'badge-success' : 'badge-danger';
  }

  showAlert(message: string, type: string): void {
    this.alertMessage = message;
    this.alertType = type;
    setTimeout(() => {
      this.alertMessage = '';
      this.cdr.detectChanges();
    }, 4000);
  }
}