import { Component, Input } from '@angular/core';
import { NgIf } from '@angular/common';

/**
 * Búsqueda, filtro por estado y paginación en el cliente para las tablas del panel.
 * Los listados del backend son pequeños (un cine), así que no hace falta paginar en el servidor.
 */
export class TablaPaginada<T> {
  datos: T[] = [];
  busqueda = '';
  estado = '';
  pagina = 1;

  constructor(
    private textoDe: (fila: T) => string,
    private estadoDe: (fila: T) => string = () => '',
    public porPagina = 10,
  ) {}

  get filtrados(): T[] {
    const q = this.normalizar(this.busqueda.trim());
    return this.datos.filter(f =>
      (!this.estado || this.estadoDe(f) === this.estado) &&
      (!q || this.normalizar(this.textoDe(f)).includes(q)));
  }

  get totalPaginas(): number {
    return Math.max(1, Math.ceil(this.filtrados.length / this.porPagina));
  }

  get visibles(): T[] {
    const pagina = Math.min(this.pagina, this.totalPaginas);
    const inicio = (pagina - 1) * this.porPagina;
    return this.filtrados.slice(inicio, inicio + this.porPagina);
  }

  get desde(): number {
    return this.filtrados.length === 0 ? 0 : (Math.min(this.pagina, this.totalPaginas) - 1) * this.porPagina + 1;
  }

  get hasta(): number {
    return Math.min(this.desde + this.porPagina - 1, this.filtrados.length);
  }

  contar(estado: string): number {
    return this.datos.filter(f => this.estadoDe(f) === estado).length;
  }

  irA(pagina: number): void {
    this.pagina = Math.min(Math.max(1, pagina), this.totalPaginas);
  }

  /** Llamar al cambiar búsqueda o filtro para no quedar en una página vacía. */
  reiniciar(): void {
    this.pagina = 1;
  }

  private normalizar(s: string): string {
    return s.toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
  }
}

@Component({
  selector: 'app-paginador',
  standalone: true,
  template: `
    <div class="paginador" *ngIf="tabla.filtrados.length > 0">
      <span class="paginador-info">
        {{ tabla.desde }}–{{ tabla.hasta }} de {{ tabla.filtrados.length }}
      </span>
      <div class="paginador-botones" *ngIf="tabla.totalPaginas > 1">
        <button type="button" class="btn btn-outline btn-sm" [disabled]="tabla.pagina <= 1"
                (click)="tabla.irA(tabla.pagina - 1)" aria-label="Página anterior">
          <i class="ti ti-chevron-left"></i>
        </button>
        <span class="paginador-pagina">{{ tabla.pagina }} / {{ tabla.totalPaginas }}</span>
        <button type="button" class="btn btn-outline btn-sm" [disabled]="tabla.pagina >= tabla.totalPaginas"
                (click)="tabla.irA(tabla.pagina + 1)" aria-label="Página siguiente">
          <i class="ti ti-chevron-right"></i>
        </button>
      </div>
    </div>
  `,
  imports: [NgIf],
})
export class PaginadorComponent {
  @Input({ required: true }) tabla!: TablaPaginada<any>;
}
