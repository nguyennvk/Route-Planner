import { Injectable, inject } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from './api';
import { Live } from './live';
import { Session } from './session';

// The one place a session ends, so every way out does the same cleanup. Not inside Session.clear(): Live
// already injects Session, so Session injecting Live would be a circular dependency
@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly api = inject(Api);
  private readonly session = inject(Session);
  private readonly live = inject(Live);
  private readonly router = inject(Router);

  // The Log out buttons: tell the server first, then leave
  logout(): void {
    const refreshToken = this.session.refreshToken();
    if (refreshToken) {
      // Best effort: the server revokes the token family, but leaving must work even if that call fails
      this.api.logout(refreshToken).subscribe({ error: () => undefined });
    }
    this.endSession('/');
  }

  // Also used when the server refused the refresh token: nothing left to revoke there
  endSession(redirectTo: string): void {
    this.session.clear();
    this.live.disconnect();     // the open WebSocket was authenticated as this user
    void this.router.navigate([redirectTo]);
  }
}
