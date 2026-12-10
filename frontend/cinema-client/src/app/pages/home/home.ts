import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterModule } from '@angular/router';
import { NavbarComponent } from '../../shared/navbar/navbar';
import { PosterComponent } from '../../shared/poster/poster';
import { MovieService } from '../../core/services/movie.service';
import { ShowingService } from '../../core/services/showing.service';
import { Movie } from '../../models/movie.model';
import { Showing } from '../../models/showing.model';
import { FechaPipe, HoraPipe } from '../../shared/pipes/formato';

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [CommonModule, RouterModule, NavbarComponent, PosterComponent, FechaPipe, HoraPipe],
  templateUrl: './home.html',
  styleUrl: './home.css'
})
export class HomeComponent implements OnInit {

  movies: Movie[] = [];
  /** Funciones futuras con asientos, ordenadas de la más próxima a la más lejana. */
  showings: Showing[] = [];
  selectedGenre = 'Todos';
  genres: string[] = ['Todos'];
  loading = true;

  constructor(
    private movieService: MovieService,
    private showingService: ShowingService,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadData();
  }

  loadData(): void {
    this.movieService.getActive().subscribe({
      next: (movies) => {
        this.movies = movies;
        this.genres = ['Todos', ...new Set(movies.map(m => m.genre))];
        this.loading = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.loading = false;
        this.cdr.detectChanges();
      }
    });

    this.showingService.getAll().subscribe({
      next: (showings) => {
        const ahora = Date.now();
        this.showings = showings
          .filter(s => s.status === 'SCHEDULED' && s.availableSeats > 0 && this.inicio(s).getTime() > ahora)
          .sort((a, b) => this.inicio(a).getTime() - this.inicio(b).getTime());
        this.cdr.detectChanges();
      }
    });
  }

  private inicio(s: Showing): Date {
    const [y, m, d] = String(s.showDate).split('-').map(Number);
    const [hh, mm] = String(s.showTime).split(':').map(Number);
    return new Date(y, m - 1, d, hh, mm);
  }

  private esHoy(s: Showing): boolean {
    return this.inicio(s).toDateString() === new Date().toDateString();
  }

  private funcionesDe(movie: Movie): Showing[] {
    return this.showings.filter(s => s.movieId === movie.id || (!s.movieId && s.movieTitle === movie.title));
  }

  /** La película destacada es la que tiene la próxima función; si no hay funciones, la primera. */
  get destacada(): Movie | null {
    const proxima = this.showings.find(s => this.movies.some(m => m.id === s.movieId || m.title === s.movieTitle));
    if (proxima) {
      return this.movies.find(m => m.id === proxima.movieId || m.title === proxima.movieTitle) ?? null;
    }
    return this.movies[0] ?? null;
  }

  /** Horarios del día más próximo de la destacada (hoy, si hay). */
  get horariosDestacada(): { hoy: boolean; funciones: Showing[] } {
    const m = this.destacada;
    if (!m) return { hoy: false, funciones: [] };
    const todas = this.funcionesDe(m);
    if (todas.length === 0) return { hoy: false, funciones: [] };
    const dia = todas[0].showDate;
    return { hoy: this.esHoy(todas[0]), funciones: todas.filter(s => s.showDate === dia).slice(0, 6) };
  }

  get filteredMovies(): Movie[] {
    if (this.selectedGenre === 'Todos') return this.movies;
    return this.movies.filter(m => m.genre === this.selectedGenre);
  }

  proximaFuncion(movie: Movie): Showing | undefined {
    return this.funcionesDe(movie)[0];
  }

  etiquetaDia(s: Showing): string {
    if (this.esHoy(s)) return 'Hoy';
    const manana = new Date();
    manana.setDate(manana.getDate() + 1);
    return this.inicio(s).toDateString() === manana.toDateString() ? 'Mañana' : '';
  }

  comprar(s: Showing): void {
    this.router.navigate(['/checkout', s.id]);
  }

  setGenre(genre: string): void {
    this.selectedGenre = genre;
  }
}
