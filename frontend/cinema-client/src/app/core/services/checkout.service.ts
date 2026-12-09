import { Injectable } from '@angular/core';
import { CheckoutSession } from '../../models/checkout.model';

@Injectable({ providedIn: 'root' })
export class CheckoutService {

  private session: CheckoutSession = this.emptySession();

  emptySession(): CheckoutSession {
    return {
      showingId: 0,
      userId: 0,
      seats: [],
      ticketIds: [],
      snackOrderId: null,
      totalTickets: 0,
      totalSnacks: 0
    };
  }

  setSession(session: Partial<CheckoutSession>): void {
    this.session = { ...this.session, ...session };
  }

  getSession(): CheckoutSession {
    return this.session;
  }

  clearSession(): void {
    this.session = this.emptySession();
  }

  addTicketId(id: number): void {
    this.session.ticketIds.push(id);
  }

  setSnackOrder(id: number, total: number): void {
    this.session.snackOrderId = id;
    this.session.totalSnacks = total;
  }

  isComplete(): boolean {
    return this.session.ticketIds.length > 0;
  }
}