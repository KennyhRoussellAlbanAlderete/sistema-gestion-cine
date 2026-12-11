import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  {
    path: '',
    redirectTo: '/home',
    pathMatch: 'full'
  },
  {
    path: 'home',
    loadComponent: () =>
      import('./pages/home/home')
        .then(m => m.HomeComponent)
  },
  {
    path: 'movie/:id',
    loadComponent: () =>
      import('./pages/movie-detail/movie-detail')
        .then(m => m.MovieDetailComponent)
  },
  {
    path: 'checkout/:showingId',
    loadComponent: () =>
      import('./pages/checkout/checkout')
        .then(m => m.CheckoutComponent),
    canActivate: [authGuard]
  },
{
  path: 'checkout-snacks',
  loadComponent: () =>
    import('./pages/checkout/checkout')
      .then(m => m.CheckoutComponent),
  canActivate: [authGuard]
},

  {
    path: 'pago/:id',
    loadComponent: () =>
      import('./pages/pago/pago')
        .then(m => m.PagoComponent),
    canActivate: [authGuard]
  },
  {
    path: 'snacks',
    loadComponent: () =>
      import('./pages/snacks/snacks')
        .then(m => m.SnacksComponent),
    canActivate: [authGuard]
  },
  {
    path: 'my-tickets',
    loadComponent: () =>
      import('./pages/my-tickets/my-tickets')
        .then(m => m.MyTicketsComponent),
    canActivate: [authGuard]
  },
  {
    path: 'profile',
    loadComponent: () =>
      import('./pages/profile/profile')
        .then(m => m.ProfileComponent),
    canActivate: [authGuard]
  },
  {
    path: 'login',
    loadComponent: () =>
      import('./pages/login/login')
        .then(m => m.LoginComponent)
  },
  {
    path: '**',
    redirectTo: '/home'
  }
];