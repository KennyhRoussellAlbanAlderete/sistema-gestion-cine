import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { NavbarComponent } from '../../shared/navbar/navbar';
import { MovieService } from '../../core/services/movie.service';
import { ShowingService } from '../../core/services/showing.service';
import { Movie } from '../../models/movie.model';
import { Showing } from '../../models/showing.model';

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [CommonModule, RouterModule, NavbarComponent],
  templateUrl: './home.html',
  styleUrl: './home.css'
})
export class HomeComponent implements OnInit {

  movies: Movie[] = [];
  showings: Showing[] = [];
  selectedGenre: string = 'Todos';
  genres: string[] = ['Todos'];
  loading: boolean = true;

  constructor(
    private movieService: MovieService,
    private showingService: ShowingService,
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
        this.showings = showings.filter(
          s => s.status === 'SCHEDULED' && s.availableSeats > 0);
        this.cdr.detectChanges();
      }
    });
  }

  get filteredMovies(): Movie[] {
    if (this.selectedGenre === 'Todos') return this.movies;
    return this.movies.filter(m => m.genre === this.selectedGenre);
  }

  hasShowings(movieTitle: string): boolean {
    return this.showings.some(s => s.movieTitle === movieTitle);
  }

  getShowingCount(movieTitle: string): number {
  return this.showings.filter(
    s => s.movieTitle === movieTitle).length;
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
    return icons[genre] || '🎬';
  }

  setGenre(genre: string): void {
    this.selectedGenre = genre;
  }
}