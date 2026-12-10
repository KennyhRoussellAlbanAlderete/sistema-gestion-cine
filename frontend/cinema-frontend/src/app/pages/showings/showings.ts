import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { SidebarComponent } from '../../shared/sidebar/sidebar';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ShowingService } from '../../core/services/showing.service';
import { MovieService } from '../../core/services/movie.service';
import { Programacion, Showing } from '../../models/showing.model';
import { Movie } from '../../models/movie.model';
import { FechaPipe, HoraPipe, EstadoPipe } from '../../shared/pipes/formato';
import { TablaPaginada, PaginadorComponent } from '../../shared/tabla/tabla';

const fecha = new FechaPipe();
const hora = new HoraPipe();

const SALAS = ['Sala 1', 'Sala 2', 'Sala 3', 'Sala 4', 'Sala VIP'];

@Component({
  selector: 'app-showings',
  standalone: true,
  imports: [FechaPipe, HoraPipe, EstadoPipe, CommonModule, SidebarComponent, FormsModule, PaginadorComponent],
  templateUrl: './showings.html',
  styleUrl: './showings.css'
})
export class ShowingsComponent implements OnInit {

  readonly salas = SALAS;
  readonly diasSemana = [
    { n: 1, corto: 'L', largo: 'lunes' }, { n: 2, corto: 'M', largo: 'martes' },
    { n: 3, corto: 'M', largo: 'miércoles' }, { n: 4, corto: 'J', largo: 'jueves' },
    { n: 5, corto: 'V', largo: 'viernes' }, { n: 6, corto: 'S', largo: 'sábado' },
    { n: 7, corto: 'D', largo: 'domingo' },
  ];

  vista: 'funciones' | 'programacion' = 'funciones';

  showings: Showing[] = [];
  movies: Movie[] = [];
  programaciones: Programacion[] = [];

  tabla = new TablaPaginada<Showing>(
    s => `${s.id} ${s.movieTitle} ${s.room} ${s.showDate}`,
    s => s.status, 15);
  readonly filtrosEstado = [
    { valor: 'SCHEDULED', etiqueta: 'Programadas' },
    { valor: 'FINISHED', etiqueta: 'Finalizadas' },
    { valor: 'CANCELLED', etiqueta: 'Canceladas' },
    { valor: '', etiqueta: 'Todas' },
  ];

  showModal = false;
  isEditing = false;
  alertMessage = '';
  alertType = '';
  selectedMovieId = 0;
  currentShowing: Showing = this.emptyShowing();

  // Programación
  showModalProg = false;
  prog: Programacion = this.emptyProgramacion();
  generando = false;

  isLoading = false;

  // ── Confirm modal ──
  showConfirm   = false;
  confirmTitle  = '';
  confirmMsg    = '';
  confirmIcon   = 'ti-alert-triangle';
  confirmBoton  = 'Confirmar';
  confirmAction : (() => void) | null = null;

  openConfirm(title: string, msg: string, action: () => void, boton = 'Confirmar'): void {
    this.confirmTitle  = title;
    this.confirmMsg    = msg;
    this.confirmAction = action;
    this.confirmBoton  = boton;
    this.showConfirm   = true;
  }
  closeConfirm(): void { this.showConfirm = false; this.confirmAction = null; }
  runConfirm()  : void { if (this.confirmAction) this.confirmAction(); this.closeConfirm(); }

  constructor(
    private showingService: ShowingService,
    private movieService: MovieService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.tabla.estado = 'SCHEDULED';
    this.loadShowings();
    this.loadMovies();
    this.loadProgramaciones();
  }

  private inicio(s: { showDate: string; showTime: string }): number {
    return new Date(`${s.showDate}T${String(s.showTime).slice(0, 5)}`).getTime();
  }

  loadShowings(): void {
    this.isLoading = this.showings.length === 0;
    this.showingService.getAll().subscribe({
      next: (data) => {
        this.isLoading = false;
        // Programadas: la más próxima primero. El resto: la más reciente primero.
        this.showings = [...data].sort((a, b) =>
          a.status === 'SCHEDULED' && b.status === 'SCHEDULED'
            ? this.inicio(a) - this.inicio(b)
            : this.inicio(b) - this.inicio(a));
        this.tabla.datos = this.showings;
        this.cdr.detectChanges();
      },
      error: () => {
        this.isLoading = false;
        this.showAlert('Error al cargar funciones', 'danger');
      }
    });
  }

  loadMovies(): void {
    this.movieService.getAll().subscribe({
      next: (data) => {
        this.movies = data;
        if (data.length > 0) this.selectedMovieId = data[0].id;
        this.cdr.detectChanges();
      },
      error: () => this.showAlert('Error al cargar películas', 'danger')
    });
  }

  loadProgramaciones(): void {
    this.showingService.getProgramaciones().subscribe({
      next: (data) => {
        this.programaciones = [...data].sort((a, b) =>
          a.room.localeCompare(b.room) || String(a.showTime).localeCompare(String(b.showTime)));
        this.cdr.detectChanges();
      },
      error: () => this.showAlert('Error al cargar la programación', 'danger')
    });
  }

  vendidos(s: Showing): number {
    return s.capacity - s.availableSeats;
  }

  // ── Funciones sueltas ──
  emptyShowing(): Showing {
    return {
      id: 0, movieTitle: '', room: 'Sala 1',
      showDate: '', showTime: '', capacity: 80,
      availableSeats: 0, price: 18.5, status: 'SCHEDULED'
    };
  }

  openModal(): void {
    this.isEditing = false;
    this.currentShowing = this.emptyShowing();
    if (this.movies.length > 0) this.selectedMovieId = this.movies[0].id;
    this.showModal = true;
  }

  editShowing(showing: Showing): void {
    this.isEditing = true;
    this.currentShowing = { ...showing, showTime: String(showing.showTime).slice(0, 5) };
    const movie = this.movies.find(m => m.id === showing.movieId || m.title === showing.movieTitle);
    if (movie) this.selectedMovieId = movie.id;
    this.showModal = true;
  }

  closeModal(): void {
    this.showModal = false;
  }

  saveShowing(): void {
    if (!this.currentShowing.showDate || !this.currentShowing.showTime ||
        !this.currentShowing.capacity || !this.currentShowing.price) {
      this.showAlert('Completa fecha, hora, capacidad y precio', 'danger');
      return;
    }
    const selectedMovie = this.movies.find(m => Number(m.id) === Number(this.selectedMovieId));
    if (!selectedMovie) {
      this.showAlert('Selecciona una película válida', 'danger');
      return;
    }
    const data: any = {
      ...this.currentShowing,
      movieId: selectedMovie.id,
      movieTitle: selectedMovie.title,
      availableSeats: this.isEditing ? this.currentShowing.availableSeats : this.currentShowing.capacity,
    };
    const peticion = this.isEditing
      ? this.showingService.update(this.currentShowing.id, data)
      : this.showingService.create(data);
    peticion.subscribe({
      next: () => {
        this.showAlert(this.isEditing ? 'Función actualizada' : 'Función creada', 'success');
        this.closeModal();
        this.loadShowings();
      },
      error: (err) => this.showAlert(err?.error?.error || 'No se pudo guardar la función', 'danger')
    });
  }

  cancelShowing(s: Showing): void {
    const n = this.vendidos(s);
    const detalle = n > 0
      ? `se dejará de vender y se anularán automáticamente las compras de sus ${n} boleto(s), con dulcería incluida. Los clientes verán "Función cancelada" en sus boletos.`
      : 'se dejará de vender. Todavía no tiene boletos vendidos.';
    this.openConfirm(
      `Cancelar ${s.movieTitle}`,
      `Para la función de ${s.room} del ${fecha.transform(s.showDate)} a las ${hora.transform(s.showTime)} ${detalle}`,
      () => this.showingService.cancel(s.id).subscribe({
        next: () => {
          this.showAlert(n > 0
            ? `Función cancelada. Se están anulando las compras de ${n} boleto(s).`
            : 'Función cancelada.', 'success');
          this.loadShowings();
          // La anulación corre en segundo plano (Kafka): se refresca para ver los asientos liberados.
          if (n > 0) setTimeout(() => this.loadShowings(), 3000);
        },
        error: (err) => this.showAlert(err?.error?.error || 'No se pudo cancelar la función', 'danger')
      }),
      'Cancelar función');
  }

  deleteShowing(s: Showing): void {
    this.openConfirm(
      'Eliminar función',
      `Se borrará ${s.movieTitle} (${s.room}, ${fecha.transform(s.showDate)}). Solo se pueden eliminar funciones sin boletos vendidos.`,
      () => this.showingService.delete(s.id).subscribe({
        next: () => {
          this.showAlert('Función eliminada', 'success');
          this.loadShowings();
        },
        error: (err) => this.showAlert(err?.error?.error || 'No se pudo eliminar la función', 'danger')
      }),
      'Eliminar');
  }

  getBadgeClass(status: string): string {
    return { SCHEDULED: 'badge-info', CANCELLED: 'badge-danger', FINISHED: 'badge-primary' }[status] || 'badge-info';
  }

  // ── Programación automática ──
  emptyProgramacion(): Programacion {
    return {
      movieId: 0, movieTitle: '', room: 'Sala 1', dias: [1, 2, 3, 4, 5, 6, 7],
      showTime: '20:30', price: 18.5, capacity: 80,
      desde: new Date().toLocaleDateString('en-CA'), hasta: null, activa: true,
    };
  }

  nuevaProgramacion(): void {
    this.prog = this.emptyProgramacion();
    if (this.movies.length > 0) this.prog.movieId = this.movies[0].id;
    this.showModalProg = true;
  }

  editarProgramacion(p: Programacion): void {
    this.prog = { ...p, dias: [...p.dias], showTime: String(p.showTime).slice(0, 5) };
    this.showModalProg = true;
  }

  alternarDia(n: number): void {
    this.prog.dias = this.prog.dias.includes(n)
      ? this.prog.dias.filter(d => d !== n)
      : [...this.prog.dias, n].sort();
  }

  textoDias(dias: number[]): string {
    const orden = [...dias].sort();
    if (orden.length === 7) return 'Todos los días';
    if (orden.join() === '1,2,3,4,5') return 'De lunes a viernes';
    if (orden.join() === '6,7') return 'Sábado y domingo';
    if (orden.join() === '5,6,7') return 'Viernes a domingo';
    return orden.map(d => this.diasSemana[d - 1].largo).join(', ');
  }

  guardarProgramacion(): void {
    const pelicula = this.movies.find(m => Number(m.id) === Number(this.prog.movieId));
    if (!pelicula) {
      this.showAlert('Selecciona una película', 'danger');
      return;
    }
    if (this.prog.dias.length === 0) {
      this.showAlert('Elige al menos un día de la semana', 'danger');
      return;
    }
    const datos: Programacion = {
      ...this.prog,
      movieId: pelicula.id,
      movieTitle: pelicula.title,
      hasta: this.prog.hasta || null,
    };
    const peticion = this.prog.id
      ? this.showingService.updateProgramacion(this.prog.id, datos)
      : this.showingService.createProgramacion(datos);
    peticion.subscribe({
      next: () => {
        this.showModalProg = false;
        this.loadProgramaciones();
        // Se generan de inmediato las funciones de la plantilla nueva o modificada.
        this.generar(true);
      },
      error: (err) => this.showAlert(err?.error?.error || 'No se pudo guardar la programación', 'danger')
    });
  }

  alternarActiva(p: Programacion): void {
    this.showingService.updateProgramacion(p.id!, { ...p, activa: !p.activa }).subscribe({
      next: () => {
        this.showAlert(p.activa ? 'Programación pausada: no se generarán más funciones' : 'Programación activada', 'success');
        this.loadProgramaciones();
        if (!p.activa) this.generar(true);
      },
      error: (err) => this.showAlert(err?.error?.error || 'No se pudo cambiar la programación', 'danger')
    });
  }

  eliminarProgramacion(p: Programacion): void {
    this.openConfirm(
      'Eliminar programación',
      `${p.movieTitle}, ${p.room} a las ${hora.transform(p.showTime)} Las funciones ya generadas se mantienen.`,
      () => this.showingService.deleteProgramacion(p.id!).subscribe({
        next: () => {
          this.showAlert('Programación eliminada', 'success');
          this.loadProgramaciones();
        },
        error: (err) => this.showAlert(err?.error?.error || 'No se pudo eliminar la programación', 'danger')
      }),
      'Eliminar');
  }

  generar(silencioso = false): void {
    this.generando = true;
    this.showingService.generarFunciones().subscribe({
      next: (r) => {
        this.generando = false;
        this.showAlert(r.creadas > 0
          ? `Se generaron ${r.creadas} función(es) para los próximos 7 días.`
          : (silencioso ? 'Programación guardada.' : 'La cartelera ya está completa para los próximos 7 días.'), 'success');
        this.loadShowings();
      },
      error: (err) => {
        this.generando = false;
        this.showAlert(err?.error?.error || 'No se pudieron generar las funciones', 'danger');
      }
    });
  }

  showAlert(message: string, type: string): void {
    this.alertMessage = message;
    this.alertType = type;
    this.cdr.detectChanges();
    setTimeout(() => {
      this.alertMessage = '';
      this.cdr.detectChanges();
    }, 5000);
  }
}
