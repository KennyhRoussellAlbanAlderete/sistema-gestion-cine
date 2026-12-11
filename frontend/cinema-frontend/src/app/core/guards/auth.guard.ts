import { inject } from '@angular/core';
import { CanActivateFn, Router, ActivatedRouteSnapshot } from '@angular/router';
import { AuthService } from '../services/auth.service';

const ROLE_ROUTES: Record<string, string[]> = {
  ROLE_ADMIN:   ['dashboard','movies','showings','tickets','snacks','access','users','sales','payments','reports','audit'],
  ROLE_CASHIER: ['tickets','snacks','sales'],
  ROLE_DOORMAN: ['access'],
};

export const authGuard: CanActivateFn = (route: ActivatedRouteSnapshot) => {
  const authService = inject(AuthService);
  const router      = inject(Router);

  if (!authService.getToken()) {
    router.navigate(['/login']);
    return false;
  }

  const role      = authService.getRole();
  const allowed   = ROLE_ROUTES[role] ?? [];
  const routePath = route.routeConfig?.path ?? '';

  if (!allowed.includes(routePath)) {
    router.navigate([`/${allowed[0] ?? 'login'}`]);
    return false;
  }

  return true;
};
