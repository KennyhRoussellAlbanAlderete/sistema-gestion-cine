import { Component, Input } from '@angular/core';
import { NgIf, NgClass } from '@angular/common';

/**
 * Póster de la película. Usa la imagen real si existe; si no (o si falla al cargar),
 * compone un póster tipográfico con la paleta y el motivo de su género.
 */
@Component({
  selector: 'app-poster',
  standalone: true,
  imports: [NgIf, NgClass],
  template: `
    <div class="poster" [ngClass]="'g-' + genero" [class.sin-titulo]="!mostrarTitulo"
         role="img" [attr.aria-label]="'Póster de ' + titulo">
      <img *ngIf="imagen && !fallo" [src]="imagen" [alt]="''" (error)="fallo = true" loading="lazy">
      <ng-container *ngIf="!imagen || fallo">
        <div class="motivo" aria-hidden="true"></div>
        <span class="titulo" *ngIf="mostrarTitulo" [class.largo]="titulo.length > 14"
              [class.muy-largo]="titulo.length > 22">{{ titulo }}</span>
      </ng-container>
    </div>
  `,
  styles: [`
    :host { display: block; }
    .poster {
      position: relative;
      aspect-ratio: 2 / 3;
      border-radius: 6px;
      overflow: hidden;
      container-type: inline-size;
      background: var(--p-base);
      color: var(--p-tinta);
      isolation: isolate;
    }
    img { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: cover; }
    .motivo { position: absolute; inset: 0; z-index: -1; }
    .titulo {
      position: absolute;
      left: 8cqw; right: 8cqw; bottom: 8cqw;
      font-family: var(--font-display);
      font-weight: 900;
      font-size: 19cqw;
      line-height: 0.86;
      text-transform: uppercase;
      letter-spacing: 0.005em;
      overflow-wrap: anywhere;
      text-wrap: balance;
    }
    .titulo.largo { font-size: 15cqw; }
    .titulo.muy-largo { font-size: 12cqw; }

    /* Paleta y motivo por género: cada uno con una forma que se lee de lejos */
    .g-accion { --p-base: #7A1E12; --p-acento: #E8572A; --p-tinta: #FCE9DC; }
    .g-accion .motivo { background: repeating-linear-gradient(115deg, transparent 0 9cqw, var(--p-acento) 9cqw 13cqw); opacity: .55;
      mask-image: linear-gradient(to bottom, #000 0 45%, transparent 78%); }

    .g-drama { --p-base: #1E2547; --p-acento: #C9A86A; --p-tinta: #F2E8D5; }
    .g-drama .motivo { background: radial-gradient(circle at 70% 28%, var(--p-acento) 0 30cqw, transparent 30.5cqw); opacity: .9; }

    .g-ciencia-ficcion { --p-base: #0E3B43; --p-acento: #4FD1C5; --p-tinta: #E2FBF8; }
    .g-ciencia-ficcion .motivo { background: repeating-radial-gradient(circle at 50% 32%, var(--p-acento) 0 1.2cqw, transparent 1.2cqw 7cqw);
      opacity: .5; mask-image: radial-gradient(circle at 50% 32%, #000 0 40cqw, transparent 62cqw); }

    .g-comedia { --p-base: #E9AE2B; --p-acento: #1F1A12; --p-tinta: #1F1A12; }
    .g-comedia .motivo { background: radial-gradient(circle, var(--p-acento) 0 2.6cqw, transparent 2.8cqw) 0 0 / 14cqw 14cqw;
      opacity: .18; mask-image: linear-gradient(to bottom, #000 0 55%, transparent 80%); }

    .g-suspenso { --p-base: #22262E; --p-acento: #8A96A8; --p-tinta: #EDF0F4; }
    .g-suspenso .motivo { background: repeating-linear-gradient(0deg, transparent 0 6cqw, var(--p-acento) 6cqw 8cqw);
      opacity: .35; mask-image: linear-gradient(100deg, transparent 20%, #000 60%); }

    .g-terror { --p-base: #1A0F12; --p-acento: #B3263B; --p-tinta: #EADBDD; }
    .g-terror .motivo { background: linear-gradient(90deg, transparent 0 47%, var(--p-acento) 47% 53%, transparent 53%);
      mask-image: linear-gradient(to bottom, #000 0 35%, transparent 70%); }

    .g-animacion { --p-base: #5B2A86; --p-acento: #FF8FB1; --p-tinta: #FFF1F6; }
    .g-animacion .motivo { background:
      radial-gradient(circle at 30% 30%, var(--p-acento) 0 20cqw, transparent 20.5cqw),
      radial-gradient(circle at 72% 46%, #FFD166 0 14cqw, transparent 14.5cqw); }

    .g-romance { --p-base: #8C2F4B; --p-acento: #F4A7B9; --p-tinta: #FFF0F3; }
    .g-romance .motivo { background:
      radial-gradient(circle at 40% 32%, var(--p-acento) 0 18cqw, transparent 18.5cqw),
      radial-gradient(circle at 60% 32%, rgba(255,240,243,.55) 0 18cqw, transparent 18.5cqw); }

    .g-otro { --p-base: #2A2230; --p-acento: #F2B33D; --p-tinta: #F2ECF4; }
    .g-otro .motivo { background: radial-gradient(circle at 50% 30%, var(--p-acento) 0 2cqw, transparent 2.2cqw) 0 0 / 12cqw 12cqw; opacity: .4;
      mask-image: linear-gradient(to bottom, #000 0 50%, transparent 75%); }
  `],
})
export class PosterComponent {
  @Input({ required: true }) titulo = '';
  @Input() genero = 'otro';
  @Input() imagen: string | null | undefined;
  /** En miniaturas muy chicas el título no se lee: se muestra solo la composición. */
  @Input() mostrarTitulo = true;
  fallo = false;

  @Input('genre') set genre(valor: string | null | undefined) {
    const g = (valor ?? '').toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '').trim();
    const mapa: Record<string, string> = {
      'accion': 'accion', 'drama': 'drama', 'ciencia ficcion': 'ciencia-ficcion', 'comedia': 'comedia',
      'suspenso': 'suspenso', 'thriller': 'suspenso', 'terror': 'terror', 'animacion': 'animacion', 'romance': 'romance',
    };
    this.genero = mapa[g] ?? 'otro';
  }
}
