import { HttpInterceptorFn } from '@angular/common/http';
import { demoInterceptor, mostrarAvisoDemo } from './demo.interceptor';

export const MODO_DEMO = true;
export const interceptoresDemo: HttpInterceptorFn[] = [demoInterceptor];
/** La web y el panel comparten dominio en GitHub Pages: cada uno guarda su propia sesión. */
export const clave = (nombre: string) => 'panel.' + nombre;

mostrarAvisoDemo('admin, cajero1 o portero1');
