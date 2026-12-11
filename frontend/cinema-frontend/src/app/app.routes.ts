import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  {
    path: '',
    redirectTo: '/login',
    pathMatch: 'full'
  },
  {
    path: 'login',
    loadComponent: () =>
      import('./pages/login/login')
        .then(m => m.LoginComponent)
  },
  {
    path: 'dashboard',
    loadComponent: () =>
      import('./pages/dashboard/dashboard')
        .then(m => m.DashboardComponent),
    canActivate: [authGuard]
  },
  {
    path: 'movies',
    loadComponent: () =>
      import('./pages/movies/movies')
        .then(m => m.MoviesComponent),
    canActivate: [authGuard]
  },
  {
    path: 'showings',
    loadComponent: () =>
      import('./pages/showings/showings')
        .then(m => m.ShowingsComponent),
    canActivate: [authGuard]
  },
  {
    path: 'tickets',
    loadComponent: () =>
      import('./pages/tickets/tickets')
        .then(m => m.TicketsComponent),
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
    path: 'access',
    loadComponent: () =>
      import('./pages/access/access')
        .then(m => m.AccessComponent),
    canActivate: [authGuard]
  },
  {
  path: 'sales',
  loadComponent: () =>
    import('./pages/sales/sales')
      .then(m => m.SalesComponent),
  canActivate: [authGuard]
  },
  {
    path: 'payments',
    loadComponent: () =>
      import('./pages/payments/payments')
        .then(m => m.PaymentsComponent),
    canActivate: [authGuard]
  },
  {
  path: 'reports',
  loadComponent: () =>
    import('./pages/reports/reports')
      .then(m => m.ReportsComponent),
  canActivate: [authGuard]
  },
  {
  path: 'audit',
  loadComponent: () =>
    import('./pages/audit/audit')
      .then(m => m.AuditComponent),
  canActivate: [authGuard]
  },
  {
    path: 'users',
    loadComponent: () =>
      import('./pages/users/users')
        .then(m => m.UsersComponent),
    canActivate: [authGuard]
  },
  {
    path: '**',
    redirectTo: '/login'
  }
];