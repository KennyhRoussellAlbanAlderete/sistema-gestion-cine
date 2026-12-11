import { HttpErrorResponse, HttpInterceptorFn, HttpResponse } from '@angular/common/http';
import { of, throwError, timer } from 'rxjs';
import { mergeMap } from 'rxjs/operators';
import { manejarPeticion, reiniciarDemo } from '../../../../../demo-api/api-demo';

/** Responde las llamadas a /api con la API simulada del navegador (solo en el build de demo). */
export const demoInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.includes('/api/')) return next(req);
  const r = manejarPeticion(req.method, req.urlWithParams, req.body, req.headers.get('Authorization'));
  // Una pequeña espera para que la interfaz se comporte como con el backend real
  return timer(120 + Math.random() * 180).pipe(mergeMap(() => r.status < 400
    ? of(new HttpResponse({ status: r.status, body: r.body, url: req.url }))
    : throwError(() => new HttpErrorResponse({ status: r.status, error: r.body, url: req.url, statusText: 'Error' }))));
};

/** Aviso fijo: es una demo, con qué usuarios entrar y cómo volver a empezar. */
export function mostrarAvisoDemo(usuarios: string): void {
  const crear = () => {
    const aviso = document.createElement('div');
    aviso.className = 'aviso-demo';
    aviso.setAttribute('role', 'note');
    aviso.innerHTML = `<strong>Demo</strong><span class="aviso-demo-texto" title="Usuarios: ${usuarios}">clave
      <code>cinema123</code></span><a href="../">Inicio</a><button type="button">Reiniciar datos</button>`;
    aviso.querySelector('button')!.addEventListener('click', () => {
      if (confirm('¿Volver a los datos iniciales de la demo? Se pierden las compras y cambios que hiciste.')) {
        reiniciarDemo();
        location.reload();
      }
    });
    const estilo = document.createElement('style');
    estilo.textContent = `
      .aviso-demo { position: fixed; right: 12px; bottom: 12px; z-index: 9999; white-space: nowrap;
        display: flex; align-items: center; gap: 10px; padding: 6px 12px; border-radius: 8px;
        background: #F2B33D; color: #2A1F1C; font: 500 12px/1.4 'Instrument Sans Variable', system-ui, sans-serif;
        box-shadow: 0 6px 20px rgba(0,0,0,.35); }
      .aviso-demo code { font: 600 12px ui-monospace, monospace; }
      .aviso-demo a, .aviso-demo button { color: #2A1F1C; font: inherit; font-weight: 700; text-decoration: underline;
        background: none; border: 0; padding: 0; cursor: pointer; }
      @media (max-width: 640px) { .aviso-demo-texto { display: none; } .aviso-demo { bottom: auto; top: 80px; } }`;
    document.head.appendChild(estilo);
    document.body.appendChild(aviso);
  };
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', crear);
  else crear();
}
