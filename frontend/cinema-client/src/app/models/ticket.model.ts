export interface Ticket {
  id: number;
  movieTitle: string;
  room: string;
  showDate: string;
  showTime: string;
  seat: string;
  price: number;
  status: string;
  username: string;
  purchasedAt: string;
}

export interface TicketRequest {
  showingId: number;
  userId: number;
  username: string;
  seat: string;
}