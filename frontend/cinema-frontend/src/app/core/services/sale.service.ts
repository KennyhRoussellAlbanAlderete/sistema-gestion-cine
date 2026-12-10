import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Sale, SaleRequest } from '../../models/sale.model';
import { API_URL } from '../api';

@Injectable({ providedIn: 'root' })
export class SaleService {

  private apiUrl = `${API_URL}/sales`;

  constructor(private http: HttpClient) {}

  getAll(): Observable<Sale[]> {
    return this.http.get<Sale[]>(this.apiUrl);
  }

  getById(id: number): Observable<Sale> {
    return this.http.get<Sale>(`${this.apiUrl}/${id}`);
  }

  getByUser(userId: number): Observable<Sale[]> {
    return this.http.get<Sale[]>(`${this.apiUrl}/user/${userId}`);
  }

  /** Ventas realizadas por un cajero específico */
  getByCashier(cashierId: number): Observable<Sale[]> {
    return this.http.get<Sale[]>(`${this.apiUrl}/cashier/${cashierId}`);
  }

  getSummary(): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/reports/summary`);
  }

  // ── Reportes respaldados por procedimientos almacenados ──
  getReportePeriodo(desde: string, hasta: string): Observable<any> {
    return this.http.get<any>(
      `${this.apiUrl}/reports/periodo?desde=${desde}&hasta=${hasta}`);
  }

  getIngresosDiarios(desde: string, hasta: string): Observable<any[]> {
    return this.http.get<any[]>(
      `${this.apiUrl}/reports/diarios?desde=${desde}&hasta=${hasta}`);
  }

  getRankingCajeros(desde: string, hasta: string): Observable<any[]> {
    return this.http.get<any[]>(
      `${this.apiUrl}/reports/cajeros?desde=${desde}&hasta=${hasta}`);
  }

  create(request: SaleRequest): Observable<Sale> {
    return this.http.post<Sale>(this.apiUrl, request);
  }

  cancel(id: number): Observable<Sale> {
    return this.http.put<Sale>(`${this.apiUrl}/${id}/cancel`, {});
  }

  delete(id: number): Observable<string> {
    return this.http.delete(`${this.apiUrl}/${id}`,
      { responseType: 'text' });
  }
}
