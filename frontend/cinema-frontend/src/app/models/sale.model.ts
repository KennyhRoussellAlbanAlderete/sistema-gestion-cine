export interface SnackItem {
  id: number;
  productName: string;
  quantity: number;
  unitPrice: number;
  subtotal: number;
}

export interface SaleTicketDetail {
  ticketId: number;
  movieTitle: string;
  room: string;
  showDate: string;
  showTime: string;
  seat: string;
  price: number;
}

export interface SaleSnackDetail {
  snackOrderId: number;
  total: number;
  items: SnackItem[];
}

export interface Sale {
  id: number;
  username: string;
  cashierName: string;
  saleType: string;
  medioPago?: string | null;
  pagoId?: number | null;
  motivoAnulacion?: string | null;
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