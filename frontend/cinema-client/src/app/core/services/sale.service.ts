import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface SaleTicketDetail {
  ticketId: number;
  movieTitle: string;
  room: string;
  showDate: string;
  showTime: string;
  seat: string;
  price: number;
}

export interface SnackItem {
  id: number;
  productName: string;
  quantity: number;
  unitPrice: number;
  subtotal: number;
}

export interface SaleSnackDetail {
  snackOrderId: number;
  total: number;
  items: SnackItem[];
}

export interface ClientSale {
  id: number;
  username: string;
  cashierName: string;
  saleType: string;
  total: number;
  status: string;
  createdAt: string;
  tickets: SaleTicketDetail[];
  snacks: SaleSnackDetail[];
}

export interface SaleRequest {
  userId: number;
  username: string;
  cashierId: number;
  cashierName: string;
  ticketIds: number[];
  snackOrderId: number | null;
}

@Injectable({ providedIn: 'root' })
export class SaleService {

  private apiUrl = 'http://localhost:8080/api/sales';

  constructor(private http: HttpClient) {}

  create(request: SaleRequest): Observable<any> {
    return this.http.post<any>(this.apiUrl, request);
  }

  getByClient(userId: number): Observable<ClientSale[]> {
    return this.http.get<ClientSale[]>(
      `${this.apiUrl}/user/${userId}`);
  }
}