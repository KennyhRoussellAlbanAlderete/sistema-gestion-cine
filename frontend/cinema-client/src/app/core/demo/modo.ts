import { HttpInterceptorFn } from '@angular/common/http';

/**
 * Modo demo (GitHub Pages). En el build normal no hace nada: la configuración "demo" de
 * angular.json reemplaza este archivo por modo.demo.ts, que agrega la API simulada.
 */
export const MODO_DEMO = false;
export const interceptoresDemo: HttpInterceptorFn[] = [];
/** Nombre de la clave de sesión en localStorage. */
export const clave = (nombre: string) => nombre;
