import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API_URL } from '../api';

export type EstadoPago =
  'PENDIENTE' | 'PROCESANDO' | 'APROBADO' | 'CANCELADO' | 'EXPIRADO' | 'REEMBOLSADO' | 'REEMBOLSO_PENDIENTE';

export interface ConceptoPago {
  titulo: string;
  cantidad: number;
  precioUnitario: number;
}

export interface Pago {
  id: number;
  monto: number;
  moneda: string;
  descripcion: string;
  estado: EstadoPago;
  proveedor: 'SIMULADO' | 'MERCADOPAGO';
  urlPago?: string | null;
  metodo?: string | null;
  detalle?: string | null;
  intentosRechazados: number;
  saleId?: number | null;
  motivoReembolso?: string | null;
  ticketIds: number[];
  snackOrderId?: number | null;
  venceEn: string;
  creadoEn: string;
  conceptos: ConceptoPago[];
}

/** Datos que viajan al backend en la pasarela de prueba: nunca el número completo de la tarjeta. */
export interface TarjetaDePrueba {
  titular: string;
  ultimos4: string;
  marca: string;
}

@Injectable({ providedIn: 'root' })
export class PaymentService {

  private apiUrl = `${API_URL}/payments`;

  constructor(private http: HttpClient) {}

  /** Abre el pago de lo reservado; el monto lo calcula el servidor. */
  iniciar(ticketIds: number[], snackOrderId: number | null): Observable<Pago> {
    return this.http.post<Pago>(this.apiUrl, { ticketIds, snackOrderId });
  }

  consultar(id: number, paymentId?: string | null): Observable<Pago> {
    let params = new HttpParams();
    if (paymentId) params = params.set('paymentId', paymentId);
    return this.http.get<Pago>(`${this.apiUrl}/${id}`, { params });
  }

  pagarConPasarelaDePrueba(id: number, tarjeta: TarjetaDePrueba): Observable<Pago> {
    return this.http.post<Pago>(`${this.apiUrl}/${id}/simulador`, tarjeta);
  }

  cancelar(id: number): Observable<Pago> {
    return this.http.put<Pago>(`${this.apiUrl}/${id}/cancel`, {});
  }
}
