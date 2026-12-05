import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Observable, catchError, finalize, shareReplay, switchMap, throwError } from 'rxjs';
import { Api } from './api';
import { Auth } from './auth';
import { LoginResponse } from './models';
import { Session } from './session';

// These answer 401 for their own reasons (wrong password, bad refresh token), so they must not trigger a refresh
const PUBLIC_PATHS = ['/auth/login', '/auth/register', '/auth/refresh', '/auth/logout'];

// Refresh tokens rotate: using one twice fails. Parallel requests that all get a 401 therefore
// have to share a single refresh call instead of each starting their own.
let refreshInFlight: Observable<LoginResponse> | null = null;

// Plays the role of a servlet filter, but on the way out of the client instead of into the server
// Share and tracking links work without a login. Sending an expired token there would make Spring answer 401 anyway
// (a bad bearer token is rejected before permitAll is checked), and the refresh path below would end on /login
// The demo planner is public too: a stale token from an old session mustn't break it
const TOKEN_LINK_PREFIXES = ['/api/v1/shared/', '/api/v1/track/', '/api/v1/demo/'];

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (PUBLIC_PATHS.some((path) => req.url.endsWith(path)) || TOKEN_LINK_PREFIXES.some((prefix) => req.url.includes(prefix))) {
    return next(req);
  }

  const session = inject(Session);
  const api = inject(Api);
  const auth = inject(Auth);

  const withToken = (request: HttpRequest<unknown>, token: string | null) =>
    token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request;

  return next(withToken(req, session.accessToken())).pipe(
    catchError((error: unknown) => {
      const refreshToken = session.refreshToken();
      if (!(error instanceof HttpErrorResponse) || error.status !== 401 || !refreshToken) {
        return throwError(() => error);
      }

      refreshInFlight ??= api.refresh(refreshToken).pipe(
        finalize(() => (refreshInFlight = null)),
        shareReplay(1),
      );

      return refreshInFlight.pipe(
        catchError((refreshError: unknown) => {
          // Only end the session this refresh belonged to. If the user logged out (or in again) meanwhile,
          // there's nothing to end, and sending them to /login would be wrong
          if (session.refreshToken() === refreshToken) auth.endSession('/login');
          return throwError(() => refreshError);
        }),
        switchMap((tokens) => {
          // The session may have changed while the refresh was in flight. Store the new tokens only if it's still
          // the session that asked: the old refresh token, or these tokens already stored by a parallel request
          // sharing this refresh. Otherwise the user logged out (storing would log them back in) or another
          // user logged in (storing would swap accounts)
          const current = session.refreshToken();
          if (current !== refreshToken && current !== tokens.refreshToken) {
            return throwError(() => error);
          }
          session.store(tokens);
          // A second 401 here reaches the caller as a normal error: the session itself is still good
          return next(withToken(req, tokens.accessToken));
        }),
      );
    }),
  );
};
