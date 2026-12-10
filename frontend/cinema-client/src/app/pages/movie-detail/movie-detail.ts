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
    this.showingService.getAll().subscribe({
      next: (showings) => {
        this.showings = showings.filter(s =>
          s.movieTitle === this.movie?.title &&
          s.status === 'SCHEDULED' &&
          s.availableSeats > 0);
        this.loading = false;
        this.cdr.detectChanges();
      }
    });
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