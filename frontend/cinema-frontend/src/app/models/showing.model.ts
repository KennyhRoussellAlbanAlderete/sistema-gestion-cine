export interface Showing {
  id: number;
  movieId?: number;
  movieTitle: string;
  room: string;
  showDate: string;
  showTime: string;
  capacity: number;
  availableSeats: number;
  price: number;
  status: string;
}

/** Plantilla de programación automática: genera funciones para los próximos días. */
export interface Programacion {
  id?: number;
  movieId: number;
  movieTitle: string;
  room: string;
  /** 1 = lunes ... 7 = domingo */
  dias: number[];
  showTime: string;
  price: number;
  capacity: number;
  desde: string;
  hasta?: string | null;
  activa: boolean;
}
