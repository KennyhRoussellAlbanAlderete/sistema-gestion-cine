import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Movie } from '../../models/movie.model';
import { API_URL } from '../api';

@Injectable({ providedIn: 'root' })
export class MovieService {

  private apiUrl = `${API_URL}/movies`;

  constructor(private http: HttpClient) {}

  getAll(): Observable<Movie[]> {
    return this.http.get<Movie[]>(this.apiUrl);
  }

  getById(id: number): Observable<Movie> {
    return this.http.get<Movie>(`${this.apiUrl}/${id}`);
  }

  getActive(): Observable<Movie[]> {
    return this.http.get<Movie[]>(`${this.apiUrl}/active`);
  }
}