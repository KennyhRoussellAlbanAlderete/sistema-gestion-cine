import { ApplicationConfig } from '@angular/core';
import { provideRouter, withHashLocation } from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { routes } from './app.routes';
import { authInterceptor } from './core/interceptors/auth.interceptor';
import { MODO_DEMO, interceptoresDemo } from './core/demo/modo';

export const appConfig: ApplicationConfig = {
  providers: [
    // En la demo de GitHub Pages las rutas van tras '#': Pages no sabe servir rutas de una SPA
    MODO_DEMO ? provideRouter(routes, withHashLocation()) : provideRouter(routes),
    provideHttpClient(
      withInterceptors([authInterceptor, ...interceptoresDemo])
    )
  ]
};