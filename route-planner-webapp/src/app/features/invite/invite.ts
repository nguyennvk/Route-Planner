import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { Api } from '../../core/api';
import { errorMessage } from '../../core/errors';
import { Session } from '../../core/session';
import { Brand } from '../../shared/brand';
import { FormRunner } from '../../shared/form-runner';

// /invite/{token}: the link in the invitation email. No guard: the page first says who invited you, then asks
// you to log in or sign up, and login/register come back here (returnUrl) to accept.
// Accepting joins the logged-in account, whatever its email: having the link is the proof
@Component({
  selector: 'app-invite',
  imports: [RouterLink, Brand],
  template: `
    <header class="top"><a routerLink="/" class="home"><app-brand /></a></header>
    <main class="wrap">
      @if (declined()) {
        <h1>Invitation declined</h1>
        <p class="muted lead">{{ preview.value()?.companyName }} won't add you. If that was a mistake, ask them to invite you again.</p>
        <a class="btn" [routerLink]="loggedIn() ? '/app' : '/'">Continue</a>
      } @else if (preview.hasValue()) {
        <h1>Join {{ preview.value().companyName }}</h1>
        <p class="muted lead">
          {{ preview.value().invitedByName }} invited you to join as a <span class="cap">{{ preview.value().role }}</span>.
        </p>
        @if (runner.error()) { <div class="banner banner-error" role="alert" style="margin-bottom:12px">{{ runner.error() }}</div> }
        @if (loggedIn()) {
          <div class="actions">
            <button type="button" class="btn" [disabled]="runner.busy()" (click)="decline()">Decline</button>
            <button type="button" class="btn btn-primary" [disabled]="runner.busy()" (click)="accept()">{{ runner.busy() ? 'Joining…' : 'Accept and join' }}</button>
          </div>
          <p class="small muted note">You'll join with the account you're logged in to now. Make sure that you are logged in with the account with the exact email.</p>
        } @else {
          <p>Log in or create an account to accept.</p>
          <div class="actions">
            <a class="btn" routerLink="/login" [queryParams]="{ returnUrl: here() }">Log in</a>
            <a class="btn btn-primary" routerLink="/register" [queryParams]="{ returnUrl: here(), email: preview.value().email, role: preview.value().role === 'driver' ? 'driver' : null }">Create account</a>
          </div>
          <p class="small muted note"><button type="button" class="link-btn" [disabled]="runner.busy()" (click)="decline()">Not for you? Decline</button></p>
        }
      } @else if (preview.error()) {
        <h1>This invitation can't be used</h1>
        <div class="banner banner-error" role="alert">{{ problem() }}</div>
        <a class="btn" style="margin-top:16px" [routerLink]="loggedIn() ? '/app' : '/'">Continue</a>
      } @else {
        <span class="skeleton" role="status" aria-label="Loading"></span>
      }
    </main>
  `,
  styles: `
    .top { display: flex; align-items: center; padding: 14px 20px; background: var(--surface); border-bottom: 1px solid var(--line); }
    .home { color: inherit; text-decoration: none; }
    .wrap { max-width: 520px; margin: 0 auto; padding: 40px 20px; }
    h1 { font-size: 26px; font-weight: 800; letter-spacing: -0.01em; }
    .lead { margin: 6px 0 18px; }
    .actions { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 12px; }
    .note { margin-top: 14px; }
    .cap { text-transform: capitalize; }
    .link-btn { padding: 0; border: 0; background: none; color: inherit; cursor: pointer; text-decoration: underline; text-underline-offset: 2px; font: inherit; }
  `,
})
export class Invite {
  private readonly api = inject(Api);
  private readonly session = inject(Session);
  private readonly router = inject(Router);

  // The :token path segment, through withComponentInputBinding()
  readonly token = input.required<string>();

  protected readonly loggedIn = this.session.loggedIn;
  protected readonly here = computed(() => `/invite/${encodeURIComponent(this.token())}`);
  protected readonly preview = rxResource({ params: () => this.token(), stream: ({ params: token }) => this.api.previewInvitation(token) });
  protected readonly runner = new FormRunner();
  protected readonly declined = signal(false);

  // 404: wrong, used, or replaced by a newer invitation (inviting again changes the link). 409: the server says
  // which (expired, already accepted…)
  protected readonly problem = computed(() => {
    const error = this.preview.error();
    const cause = error instanceof Error && error.cause ? error.cause : error;
    if (cause instanceof HttpErrorResponse && cause.status === 404) {
      return "This link doesn't work. It may have been replaced by a newer invitation. Ask the owner to send a new one.";
    }
    return errorMessage(error);
  });

  protected accept(): void {
    this.runner.run(this.api.acceptInvitation(this.token()), (joined) => {
      void this.router.navigate(['/app', joined.companyId, 'dashboard']);
    }, undefined, { 404: "This link doesn't work any more. Ask the owner to send a new one." });
  }

  protected decline(): void {
    this.runner.run(this.api.declineInvitation(this.token()), () => this.declined.set(true));
  }
}
