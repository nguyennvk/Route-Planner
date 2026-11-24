import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Session } from '../../core/session';
import { Invite } from './invite';

const PREVIEW = {
  companyId: 1, companyName: 'Maple Water Co.', invitedByName: 'Dana', email: 'sam@example.com',
  role: 'driver', expiresAt: '2026-11-30T00:00:00Z',
};

describe('Invite', () => {
  let backend: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    backend = TestBed.inject(HttpTestingController);
  });

  async function render(preview: { body?: object; status?: number } = { body: PREVIEW }) {
    const fixture = TestBed.createComponent(Invite);
    fixture.componentRef.setInput('token', 'tok123');
    TestBed.tick();
    const request = backend.expectOne('/api/v1/invitations/preview');
    expect(request.request.body).toEqual({ token: 'tok123' });   // in the body, never the URL
    if (preview.status) request.flush({ detail: 'This invitation was already accepted' }, { status: preview.status, statusText: 'x' });
    else request.flush(preview.body ?? null);
    await fixture.whenStable();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  const button = (element: HTMLElement, text: string) =>
    [...element.querySelectorAll<HTMLElement>('button, a')].find((b) => b.textContent?.includes(text))!;

  it('says who invited you before logging in, and sends login and sign-up back here', async () => {
    const { element } = await render();

    expect(element.querySelector('h1')?.textContent).toContain('Join Maple Water Co.');
    expect(element.textContent).toContain('Dana invited you');
    expect(button(element, 'Log in').getAttribute('href')).toContain('returnUrl=%2Finvite%2Ftok123');
    const signUp = button(element, 'Create account').getAttribute('href')!;
    expect(signUp).toContain('returnUrl=%2Finvite%2Ftok123');
    expect(signUp).toContain('email=sam@example.com');
    expect(signUp).toContain('role=driver');
  });

  it('accepts with the token when logged in and opens the company', async () => {
    TestBed.inject(Session).store({ accessToken: 'a', refreshToken: 'r', tokenType: 'Bearer', expiresIn: 1800 });
    const { fixture, element } = await render();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    button(element, 'Accept and join').click();
    const request = backend.expectOne('/api/v1/invitations/accept');
    expect(request.request.body).toEqual({ token: 'tok123' });
    request.flush(PREVIEW);
    await fixture.whenStable();

    expect(navigate).toHaveBeenCalledWith(['/app', 1, 'dashboard']);
  });

  it('explains a link that no longer works', async () => {
    const { element } = await render({ status: 404 });
    expect(element.textContent).toContain('replaced by a newer invitation');
  });

  it("shows the server's reason for an answered or expired invitation", async () => {
    const { element } = await render({ status: 409 });
    expect(element.textContent).toContain('already accepted');
  });
});
