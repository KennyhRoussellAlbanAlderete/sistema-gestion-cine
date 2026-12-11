import { ApplicationConfig } from '@angular/core';
import { provideRouter, withHashLocation } from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { routes } from './app.routes';
import { authInterceptor } from './core/interceptors/auth.interceptor';
import { MODO_DEMO, interceptoresDemo } from './core/demo/modo';

// Datos de idioma para mostrar fechas en español (p. ej. la fecha del dashboard).
registerLocaleData(localeEs, 'es');

export const appConfig: ApplicationConfig = {
  providers: [
    // En la demo de GitHub Pages las rutas van tras '#': Pages no sabe servir rutas de una SPA
    MODO_DEMO ? provideRouter(routes, withHashLocation()) : provideRouter(routes),
    provideHttpClient(
      withInterceptors([authInterceptor, ...interceptoresDemo])
    )
  ]
};