import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API_URL } from '../api';

export interface Pago {
  id: number;
  userId: number;
  username: string;
  monto: number;
  descripcion: string;
  estado: string;
  proveedor: string;
  pagoExternoId?: string | null;
  metodo?: string | null;
  detalle?: string | null;
  intentosRechazados: number;
  saleId?: number | null;
  reembolsoId?: string | null;
  motivoReembolso?: string | null;
  creadoEn: string;
  pagadoEn?: string | null;
  reembolsadoEn?: string | null;
}

@Injectable({ providedIn: 'root' })
export class PaymentService {

  private apiUrl = `${API_URL}/payments`;

  constructor(private http: HttpClient) {}

  listar(): Observable<Pago[]> {
    return this.http.get<Pago[]>(this.apiUrl);
  }

  reintentar(id: number): Observable<Pago> {
    return this.http.post<Pago>(`${this.apiUrl}/${id}/reintentar`, {});
  }

  proveedor(): Observable<{ proveedor: string }> {
    return this.http.get<{ proveedor: string }>(`${this.apiUrl}/proveedor`);
  }
}
