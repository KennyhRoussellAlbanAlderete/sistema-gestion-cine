import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Ticket, TicketRequest } from '../../models/ticket.model';
import { API_URL } from '../api';

@Injectable({ providedIn: 'root' })
export class TicketService {

  private apiUrl = `${API_URL}/tickets`;

  constructor(private http: HttpClient) {}

  getAll(): Observable<Ticket[]> {
    return this.http.get<Ticket[]>(this.apiUrl);
  }

  getByUser(userId: number): Observable<Ticket[]> {
    return this.http.get<Ticket[]>(`${this.apiUrl}/user/${userId}`);
  }

  getByShowing(showingId: number): Observable<Ticket[]> {
  return this.http.get<Ticket[]>(
    `${this.apiUrl}/showing/${showingId}`);
}

  /** Asientos ocupados de una función (endpoint público, sin datos de otros clientes). */
  getOccupiedSeats(showingId: number): Observable<string[]> {
    return this.http.get<string[]>(`${this.apiUrl}/showing/${showingId}/seats`);
  }

  purchase(request: TicketRequest): Observable<Ticket> {
    return this.http.post<Ticket>(this.apiUrl, request);
  }

  cancel(id: number): Observable<Ticket> {
    return this.http.put<Ticket>(`${this.apiUrl}/${id}/cancel`, {});
  }
}