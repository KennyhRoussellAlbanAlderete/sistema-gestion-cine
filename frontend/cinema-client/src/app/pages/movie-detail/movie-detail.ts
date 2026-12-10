import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, ActivatedRoute, Router } from '@angular/router';
import { NavbarComponent } from '../../shared/navbar/navbar';
import { MovieService } from '../../core/services/movie.service';
import { ShowingService } from '../../core/services/showing.service';
import { Movie } from '../../models/movie.model';
import { Showing } from '../../models/showing.model';
import { FechaPipe, HoraPipe } from '../../shared/pipes/formato';

@Component({
  selector: 'app-movie-detail',
  standalone: true,
  imports: [FechaPipe, HoraPipe, CommonModule, RouterModule, NavbarComponent],
  templateUrl: './movie-detail.html',
  styleUrl: './movie-detail.css'
})
export class MovieDetailComponent implements OnInit {

  movie: Movie | null = null;
  showings: Showing[] = [];
  /** Funciones agrupadas por día y sala, como en la cartelera de un cine. */
  dias: { fecha: string; etiqueta: string; salas: { sala: string; precio: number; funciones: Showing[] }[] }[] = [];
  loading: boolean = true;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private movieService: MovieService,
    private showingService: ShowingService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.loadMovie(id);
  }

  loadMovie(id: number): void {
    this.movieService.getById(id).subscribe({
      next: (movie) => {
        this.movie = movie;
        this.loadShowings();
        this.cdr.detectChanges();
      },
      error: () => {
        this.router.navigate(['/home']);
      }
    });
  }

  loadShowings(): void {
    this.showingService.getByMovie(this.movie!.id).subscribe({
      next: (showings) => {
        const ahora = new Date();
        this.showings = showings
          .filter(s =>
            s.status === 'SCHEDULED' &&
            s.availableSeats > 0 &&
            this.inicio(s) > ahora)
          .sort((a, b) => this.inicio(a).getTime() - this.inicio(b).getTime());
        this.agrupar();
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.loading = false;
        this.cdr.detectChanges();
      }
    });
  }

  private inicio(s: Showing): Date {
    const [y, m, d] = String(s.showDate).split('-').map(Number);
    const [hh, mm] = String(s.showTime).split(':').map(Number);
    return new Date(y, m - 1, d, hh, mm);
  }

  private agrupar(): void {
    const hoy = new Date();
    const clave = (d: Date) => `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
    const manana = new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate() + 1);
    const porDia = new Map<string, Showing[]>();
    for (const s of this.showings) {
      const lista = porDia.get(String(s.showDate)) ?? [];
      lista.push(s);
      porDia.set(String(s.showDate), lista);
    }
    this.dias = [...porDia.entries()].map(([fecha, funciones]) => {
      const d = this.inicio(funciones[0]);
      const etiqueta = clave(d) === clave(hoy) ? 'Hoy' : clave(d) === clave(manana) ? 'Mañana' : '';
      const porSala = new Map<string, Showing[]>();
      for (const f of funciones) {
        porSala.set(f.room, [...(porSala.get(f.room) ?? []), f]);
      }
      return {
        fecha,
        etiqueta,
        salas: [...porSala.entries()].map(([sala, fs]) => ({ sala, precio: Number(fs[0].price), funciones: fs })),
      };
    });
  }

  /** Aviso visual cuando quedan pocos asientos. */
  pocosAsientos(s: Showing): boolean {
    return s.availableSeats <= 10;
  }

  goToCheckout(showingId: number): void {
    this.router.navigate(['/checkout', showingId]);
  }

  getMovieIcon(genre: string): string {
    const icons: { [key: string]: string } = {
      'Accion':          '💥',
      'Animacion':       '🎨',
      'Ciencia Ficcion': '🚀',
      'Comedia':         '😂',
      'Drama':           '🎭',
      'Terror':          '👻',
      'Romance':         '❤️',
      'Thriller':        '🔪'
    };
    return icons[genre || ''] || '🎬';
  }
}