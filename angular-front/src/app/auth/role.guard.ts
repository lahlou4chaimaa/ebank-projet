import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** Garde de navigation (confort UX). La vraie sécurité est appliquée côté serveur. */
export const roleGuard =
  (role: 'CLIENT' | 'CONSEILLER'): CanActivateFn =>
    () => {
      const auth = inject(AuthService);
      return auth.roles().includes(role) || inject(Router).createUrlTree(['/']);
    };

export const homeGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return router.createUrlTree([auth.isAdvisor() ? '/advisor' : '/my-requests']);
};
