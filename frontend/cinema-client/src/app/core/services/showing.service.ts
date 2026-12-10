import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Showing } from '../../models/showing.model';
import { API_URL } from '../api';

@Injectable({ providedIn: 'root' })
export class ShowingService {

  private apiUrl = `${API_URL}/showings`;

  constructor(private http: HttpClient) {}

  getAll(): Observable<Showing[]> {
    return this.http.get<Showing[]>(this.apiUrl);
  }

  getById(id: number): Observable<Showing> {
    return this.http.get<Showing>(`${this.apiUrl}/${id}`);
  }

  getByMovie(movieId: number): Observable<Showing[]> {
    return this.http.get<Showing[]>(`${this.apiUrl}/movie/${movieId}`);
  }
}