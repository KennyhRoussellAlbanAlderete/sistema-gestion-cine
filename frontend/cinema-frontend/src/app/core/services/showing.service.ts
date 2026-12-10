import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Showing } from '../../models/showing.model';
import { API_URL } from '../api';

@Injectable({
  providedIn: 'root'
})
export class ShowingService {

  private apiUrl = `${API_URL}/showings`;

  constructor(private http: HttpClient) {}

  getAll(): Observable<Showing[]> {
    return this.http.get<Showing[]>(this.apiUrl);
  }

  getById(id: number): Observable<Showing> {
    return this.http.get<Showing>(`${this.apiUrl}/${id}`);
  }

  /** Funciones activas desde hoy — útil para la vista de cartelera vigente */
  getScheduled(): Observable<Showing[]> {
    return this.http.get<Showing[]>(`${this.apiUrl}/scheduled`);
  }

  /** Funciones de una fecha específica (formato ISO: YYYY-MM-DD) */
  getByDate(date: string): Observable<Showing[]> {
    return this.http.get<Showing[]>(`${this.apiUrl}/date/${date}`);
  }

  create(showing: Showing): Observable<Showing> {
    return this.http.post<Showing>(this.apiUrl, showing);
  }

  update(id: number, showing: Showing): Observable<Showing> {
    return this.http.put<Showing>(`${this.apiUrl}/${id}`, showing);
  }

  delete(id: number): Observable<string> {
    return this.http.delete(`${this.apiUrl}/${id}`,
      { responseType: 'text' });
  }
}
