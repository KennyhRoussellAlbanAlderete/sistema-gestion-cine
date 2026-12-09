export interface CheckoutSession {
  showingId: number;
  userId: number;
  seats: string[];
  ticketIds: number[];
  snackOrderId: number | null;
  totalTickets: number;
  totalSnacks: number;
}