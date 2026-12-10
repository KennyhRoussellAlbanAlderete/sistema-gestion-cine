import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Programacion, Showing } from '../../models/showing.model';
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

  /** Cancela la función; sale-service anula sus ventas y reservas automáticamente. */
  cancel(id: number): Observable<Showing> {
    return this.http.put<Showing>(`${this.apiUrl}/${id}/cancel`, {});
  }

  getProgramaciones(): Observable<Programacion[]> {
    return this.http.get<Programacion[]>(`${this.apiUrl}/programaciones`);
  }

  createProgramacion(p: Programacion): Observable<Programacion> {
    return this.http.post<Programacion>(`${this.apiUrl}/programaciones`, p);
  }

  updateProgramacion(id: number, p: Programacion): Observable<Programacion> {
    return this.http.put<Programacion>(`${this.apiUrl}/programaciones/${id}`, p);
  }

  deleteProgramacion(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/programaciones/${id}`);
  }

  /** Genera ya las funciones que faltan para los próximos días. */
  generarFunciones(): Observable<{ creadas: number; finalizadas: number }> {
    return this.http.post<{ creadas: number; finalizadas: number }>(`${this.apiUrl}/programaciones/generar`, {});
  }
}
