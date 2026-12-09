export interface AccessLog {
  id: number;
  ticketId: number;
  movieTitle: string;
  room: string;
  seat: string;
  username: string;
  validatedBy: string;
  validatedAt: string;
  status: string;
  denialReason: string;
}

export interface AccessRequest {
  ticketId: number;
  validatedBy: string;   // username del portero (ya no es ID)
}