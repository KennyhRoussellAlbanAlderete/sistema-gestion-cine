import { Component, OnInit, OnDestroy, ChangeDetectorRef, ElementRef, ViewChild, inject } from '@angular/core';
import { SidebarComponent } from '../../shared/sidebar/sidebar';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AccessService } from '../../core/services/access.service';
import { AuthService } from '../../core/services/auth.service';
import { AccessLog } from '../../models/access.model';
import { EstadoPipe } from '../../shared/pipes/formato';
import { TablaPaginada, PaginadorComponent } from '../../shared/tabla/tabla';

/** Resultado que se muestra a pantalla completa tras validar. */
interface Resultado {
  permitido: boolean;
  titulo: string;
  detalle: string;
  log?: AccessLog;
}

@Component({
  selector: 'app-access',
  standalone: true,
  imports: [EstadoPipe, CommonModule, SidebarComponent, FormsModule, PaginadorComponent],
  templateUrl: './access.html',
  styleUrl: './access.css'
})
export class AccessComponent implements OnInit, OnDestroy {
  /** Acciones destructivas solo para administradores (el backend también lo exige). */
  readonly esAdmin = inject(AuthService).isAdmin();
  /** La cámara solo se ofrece donde el navegador sabe leer QR (Chrome en Android, por ejemplo). */
  readonly camaraDisponible = typeof window !== 'undefined' && 'BarcodeDetector' in window
    && !!navigator.mediaDevices?.getUserMedia;

  @ViewChild('entrada') entrada?: ElementRef<HTMLInputElement>;
  @ViewChild('video') video?: ElementRef<HTMLVideoElement>;

  logs: AccessLog[] = [];
  tabla = new TablaPaginada<AccessLog>(
    l => `${l.ticketId} ${l.movieTitle} ${l.room} ${l.seat} ${l.username} ${l.validatedBy}`,
    l => l.status);
  readonly filtrosEstado = [
    { valor: '', etiqueta: 'Todos' },
    { valor: 'GRANTED', etiqueta: 'Permitidos' },
    { valor: 'DENIED', etiqueta: 'Denegados' },
  ];

  alertMessage = '';
  alertType = '';
  isLoading = false;

  codigo = '';
  validando = false;
  resultado: Resultado | null = null;
  escaneando = false;
  private stream: MediaStream | null = null;
  private temporizador?: ReturnType<typeof setTimeout>;
  private bucleCamara?: ReturnType<typeof setInterval>;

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
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadLogs();
  }

  ngOnDestroy(): void {
    this.detenerCamara();
    clearTimeout(this.temporizador);
  }

  get totalGranted(): number { return this.tabla.contar('GRANTED'); }
  get totalDenied(): number { return this.tabla.contar('DENIED'); }

  loadLogs(): void {
    this.isLoading = this.logs.length === 0;
    this.accessService.getAll().subscribe({
      next: (data) => {
        this.isLoading = false;
        this.logs = [...data].sort((a, b) => b.id - a.id);
        this.tabla.datos = this.logs;
        this.cdr.detectChanges();
        this.enfocar();
      },
      error: () => {
        this.isLoading = false;
        this.showAlert('Error al cargar accesos', 'danger');
      }
    });
  }

  /**
   * Acepta el número de boleto o el contenido del QR ("CINESYSTEM-TICKET-42"),
   * así funciona igual con teclado, lector USB (que "teclea" el QR) o cámara.
   */
  private extraerId(texto: string): number | null {
    const t = texto.trim();
    const qr = /^CINESYSTEM-TICKET-(\d+)$/i.exec(t);
    const n = Number(qr ? qr[1] : t);
    return Number.isInteger(n) && n > 0 ? n : null;
  }

  validar(): void {
    if (this.validando) return;
    const id = this.extraerId(this.codigo);
    if (id === null) {
      this.mostrarResultado({
        permitido: false,
        titulo: 'Código no válido',
        detalle: /CINESYSTEM-ORDER-/i.test(this.codigo)
          ? 'Ese QR es de un pedido de dulcería, no de un boleto'
          : 'Escanea el QR del boleto o escribe su número',
      });
      return;
    }
    this.validando = true;
    this.accessService.validate({ ticketId: id, validatedBy: '' }).subscribe({
      next: (log) => {
        this.validando = false;
        const permitido = log.status === 'GRANTED';
        this.mostrarResultado({
          permitido,
          titulo: permitido ? 'Acceso permitido' : 'Acceso denegado',
          detalle: permitido
            ? `Boleto #${id}`
            : (log.denialReason || 'Boleto no válido'),
          log,
        });
        this.loadLogs();
      },
      error: (err) => {
        this.validando = false;
        this.mostrarResultado({
          permitido: false,
          titulo: err?.status === 404 ? 'Boleto no encontrado' : 'No se pudo validar',
          detalle: err?.error?.error || `Boleto #${id}`,
        });
      }
    });
  }

  private mostrarResultado(r: Resultado): void {
    this.resultado = r;
    this.codigo = '';
    this.cdr.detectChanges();
    clearTimeout(this.temporizador);
    // El verde se cierra solo para pasar rápido al siguiente; el rojo dura más para leer el motivo.
    this.temporizador = setTimeout(() => this.cerrarResultado(), r.permitido ? 2200 : 4500);
  }

  cerrarResultado(): void {
    clearTimeout(this.temporizador);
    this.resultado = null;
    this.cdr.detectChanges();
    if (this.escaneando) {
      this.iniciarLectura();
    } else {
      this.enfocar();
    }
  }

  private enfocar(): void {
    setTimeout(() => this.entrada?.nativeElement.focus(), 0);
  }

  // ── Cámara (opcional) ──
  async abrirCamara(): Promise<void> {
    try {
      this.stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
      this.escaneando = true;
      this.cdr.detectChanges();
      const v = this.video!.nativeElement;
      v.srcObject = this.stream;
      await v.play();
      this.iniciarLectura();
    } catch {
      this.detenerCamara();
      this.showAlert('No se pudo abrir la cámara. Revisa los permisos del navegador.', 'danger');
    }
  }

  private iniciarLectura(): void {
    clearInterval(this.bucleCamara);
    const detector = new (window as any).BarcodeDetector({ formats: ['qr_code'] });
    this.bucleCamara = setInterval(async () => {
      if (!this.video || this.validando || this.resultado) return;
      try {
        const codigos = await detector.detect(this.video.nativeElement);
        if (codigos.length > 0) {
          clearInterval(this.bucleCamara);
          this.codigo = codigos[0].rawValue;
          this.validar();
        }
      } catch { /* cuadro aún no disponible */ }
    }, 300);
  }

  detenerCamara(): void {
    clearInterval(this.bucleCamara);
    this.stream?.getTracks().forEach(t => t.stop());
    this.stream = null;
    this.escaneando = false;
    this.cdr.detectChanges();
    this.enfocar();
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
      error: (err) => this.showAlert(err?.error?.error || 'Error al eliminar', 'danger')
    });
  }

  getBadgeClass(status: string): string {
    return status === 'GRANTED' ? 'badge-success' : 'badge-danger';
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
