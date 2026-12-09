export interface SnackProduct {
  id: number;
  name: string;
  description: string;
  price: number;
  stock: number;
  category: string;
  status: string;
}

export interface SnackOrderItem {
  id: number;
  productName: string;
  quantity: number;
  unitPrice: number;
  subtotal: number;
}

export interface SnackOrderItemRequest {
  productId: number;
  quantity: number;
}

export interface SnackOrder {
  id: number;
  username: string;
  total: number;
  status: string;
  createdAt: string;
  items: SnackOrderItem[];
}

export interface SnackOrderRequest {
  userId: number;
  username: string;
  items: SnackOrderItemRequest[];
}