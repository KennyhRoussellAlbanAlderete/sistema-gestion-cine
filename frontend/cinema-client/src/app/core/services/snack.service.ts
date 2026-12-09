import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { SnackProduct, SnackOrder,
         SnackOrderRequest } from '../../models/snack.model';

@Injectable({ providedIn: 'root' })
export class SnackService {

  private apiUrl = 'http://localhost:8080/api';

  constructor(private http: HttpClient) {}

  getActiveProducts(): Observable<SnackProduct[]> {
    return this.http.get<SnackProduct[]>(`${this.apiUrl}/snacks/active`);
  }

  getProductsByCategory(category: string): Observable<SnackProduct[]> {
    return this.http.get<SnackProduct[]>(
      `${this.apiUrl}/snacks/category/${category}`);
  }

  getMyOrders(userId: number): Observable<SnackOrder[]> {
    return this.http.get<SnackOrder[]>(
      `${this.apiUrl}/snack-orders/user/${userId}`);
  }

  createOrder(request: SnackOrderRequest): Observable<SnackOrder> {
    return this.http.post<SnackOrder>(
      `${this.apiUrl}/snack-orders`, request);
  }

  cancelOrder(id: number): Observable<SnackOrder> {
    return this.http.put<SnackOrder>(
      `${this.apiUrl}/snack-orders/${id}/cancel`, {});
  }
}