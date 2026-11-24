import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Session } from './session';

// Only decides what to show. The API still checks the token on every request, as SecurityConfig does.
// Remembers where they were going, so logging in returns them there (an invitation link, for one)
export const requireLogin: CanActivateFn = (_route, state) =>
  inject(Session).loggedIn() || inject(Router).createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });

// Only a path inside this app: "//evil.com" or "https://…" would make the login page an open redirect
export function safeReturnUrl(url: string | null | undefined): string {
  return url && url.startsWith('/') && !url.startsWith('//') && !url.startsWith('/\\') ? url : '/app';
}

export const requireLogout: CanActivateFn = () =>
  !inject(Session).loggedIn() || inject(Router).createUrlTree(['/app']);
