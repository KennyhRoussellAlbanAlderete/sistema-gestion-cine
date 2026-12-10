import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { SnackProduct, SnackOrder,
         SnackOrderRequest } from '../../models/snack.model';
import { API_URL } from '../api';

@Injectable({
  providedIn: 'root'
})
export class SnackService {

  private apiUrl = API_URL;

  constructor(private http: HttpClient) {}

  // Productos
  getAllProducts(): Observable<SnackProduct[]> {
    return this.http.get<SnackProduct[]>(`${this.apiUrl}/snacks`);
  }

  getActiveProducts(): Observable<SnackProduct[]> {
    return this.http.get<SnackProduct[]>(`${this.apiUrl}/snacks/active`);
  }

  createProduct(product: SnackProduct): Observable<SnackProduct> {
    return this.http.post<SnackProduct>(`${this.apiUrl}/snacks`, product);
  }

  updateProduct(id: number, product: SnackProduct): Observable<SnackProduct> {
    return this.http.put<SnackProduct>(
      `${this.apiUrl}/snacks/${id}`, product);
  }

  deleteProduct(id: number): Observable<string> {
    return this.http.delete(`${this.apiUrl}/snacks/${id}`,
      { responseType: 'text' });
  }

  // Ordenes
  getAllOrders(): Observable<SnackOrder[]> {
    return this.http.get<SnackOrder[]>(`${this.apiUrl}/snack-orders`);
  }

  createOrder(request: SnackOrderRequest): Observable<SnackOrder> {
    return this.http.post<SnackOrder>(
      `${this.apiUrl}/snack-orders`, request);
  }

  /** Confirma una orden de dulcería — el cajero la despacha al cliente */
  confirmOrder(id: number): Observable<SnackOrder> {
    return this.http.put<SnackOrder>(
      `${this.apiUrl}/snack-orders/${id}/confirm`, {});
  }

  cancelOrder(id: number): Observable<SnackOrder> {
    return this.http.put<SnackOrder>(
      `${this.apiUrl}/snack-orders/${id}/cancel`, {});
  }

  deleteOrder(id: number): Observable<string> {
    return this.http.delete(`${this.apiUrl}/snack-orders/${id}`,
      { responseType: 'text' });
  }
}
