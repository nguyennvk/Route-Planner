import { Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Api } from '../../core/api';
import { CompanyContext } from '../../core/company-context';
import { errorMessage } from '../../core/errors';
import { Invitation, MEMBER_ROLES, Member, MemberRole } from '../../core/models';
import { formatDateTime } from '../../core/time';
import { Confirm } from '../../shared/confirm';
import { Field } from '../../shared/field';
import { FormRunner } from '../../shared/form-runner';
import { Icon } from '../../shared/icon';
import { LoadState } from '../../shared/load-state';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-team',
  imports: [ReactiveFormsModule, Confirm, Field, Icon, LoadState, Modal],
  template: `
    <div class="page">
      <div class="page-head">
        <div><h1>Team</h1><p>Invite people by email. They join once they accept, and drivers can then be assigned to shifts.</p></div>
        <button type="button" class="btn btn-primary" (click)="openAdd()"><app-icon name="plus" /> Invite member</button>
      </div>
      @if (actionError()) { <div class="banner banner-error" role="alert" style="margin-bottom:12px">{{ actionError() }}</div> }
      @if (notice()) { <div class="banner banner-ok" role="status" style="margin-bottom:12px">{{ notice() }}</div> }

      @if (invitations.hasValue() && invitations.value().length > 0) {
        <h2 class="section-title">Waiting for an answer</h2>
        <div class="table-wrap invites"><table class="data">
          <thead><tr><th>Email</th><th>Role</th><th>Status</th><th><span class="visually-hidden">Actions</span></th></tr></thead>
          <tbody>
            @for (invitation of invitations.value(); track invitation.invitationId) {
              <tr>
                <td>{{ invitation.email }}<span class="cell-sub">Sent {{ when(invitation.createdAt) }}</span></td>
                <td><span class="cap">{{ invitation.role }}</span></td>
                <td>
                  @if (invitation.expired) { <span class="badge badge-warn">Expired</span> }
                  @else { <span class="badge">Pending</span><span class="cell-sub">Until {{ when(invitation.expiresAt) }}</span> }
                </td>
                <td class="row-actions">
                  @if (invitation.expired) {
                    <button type="button" class="btn btn-small" (click)="resend(invitation)">Invite again</button>
                  }
                  <button type="button" class="btn btn-small btn-danger" (click)="revoking.set(invitation)">Revoke</button>
                </td>
              </tr>
            }
          </tbody>
        </table></div>
        <h2 class="section-title">Members</h2>
      }

      @if (members.hasValue()) {
        <div class="table-wrap"><table class="data">
          <thead><tr><th>Name</th><th>Role</th><th>Status</th><th><span class="visually-hidden">Actions</span></th></tr></thead>
          <tbody>
            @for (member of members.value(); track member.userId) {
              <tr>
                <td>{{ member.fullName }}<span class="cell-sub">{{ member.email }}</span></td>
                <td>
                  @if (isMe(member)) {
                    <span class="cap">{{ member.role }}</span>
                  } @else {
                    <select class="input role" [value]="member.role" [attr.aria-label]="'Role for ' + member.fullName" (change)="setRole(member, $any($event.target).value)">
                      @for (role of roles; track role) { <option [value]="role" [selected]="role === member.role">{{ role }}</option> }
                    </select>
                  }
                </td>
                <td>
                  @if (member.active) { <span class="badge badge-ok">Active</span> } @else { <span class="badge">Inactive</span> }
                </td>
                <td class="row-actions">
                  @if (isMe(member)) {
                    <span class="small muted">You</span>
                  } @else {
                    <button type="button" class="btn btn-small" (click)="toggleActive(member)">{{ member.active ? 'Deactivate' : 'Reactivate' }}</button>
                    <button type="button" class="btn btn-small btn-danger" (click)="removing.set(member)">Remove</button>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table></div>
      } @else {
        <app-load-state [error]="members.error()" (retry)="members.reload()" />
      }
    </div>

    <app-modal [open]="adding()" heading="Invite member" (closed)="adding.set(false)">
      <form [formGroup]="form" (ngSubmit)="add()" novalidate>
        @if (runner.error()) { <div class="banner banner-error" role="alert" style="margin-bottom:12px">{{ runner.error() }}</div> }
        <div class="form-grid">
          <app-field class="span-2" label="Email" [control]="form.controls.email"><input class="input" type="email" formControlName="email" /></app-field>
          <app-field class="span-2" label="Role" [control]="form.controls.role">
            <select class="input" formControlName="role">
              @for (role of roles; track role) { <option [value]="role">{{ role }}</option> }
            </select>
          </app-field>
        </div>
        <p class="small muted signup-link">They'll see the invitation after logging in with this email. No account yet? Send drivers this sign-up link: <span class="mono">{{ driverSignupUrl }}</span></p>
        <div class="form-actions">
          <button type="button" class="btn" (click)="adding.set(false)">Cancel</button>
          <button class="btn btn-primary" [disabled]="runner.busy()">{{ runner.busy() ? 'Inviting…' : 'Send invitation' }}</button>
        </div>
      </form>
    </app-modal>

    <app-confirm [open]="removing() !== null" heading="Remove from company?" [message]="removeMessage()" action="Remove member"
      [busy]="runner.busy()" [error]="runner.error()" (cancelled)="removing.set(null)" (confirmed)="remove()" />

    <app-confirm [open]="revoking() !== null" heading="Revoke invitation?" [message]="revokeMessage()" action="Revoke"
      [busy]="runner.busy()" [error]="runner.error()" (cancelled)="revoking.set(null)" (confirmed)="revoke()" />
  `,
  styles: `
    .role { width: auto; min-width: 120px; min-height: 32px; padding-block: 3px 1px; text-transform: capitalize; }
    .cap { text-transform: capitalize; }
    .signup-link { margin-top: 12px; overflow-wrap: anywhere; }
    .section-title { font-size: 15px; font-weight: 700; margin: 18px 0 8px; }
    .invites { margin-bottom: 8px; }
  `,
})
export class Team {
  private readonly api = inject(Api);
  private readonly ctx = inject(CompanyContext);

  protected readonly roles = MEMBER_ROLES;
  protected readonly driverSignupUrl = new URL('register?role=driver', document.baseURI).href;
  protected readonly members = rxResource({ params: () => this.ctx.id(), stream: ({ params: id }) => this.api.members(id) });
  protected readonly invitations = rxResource({ params: () => this.ctx.id(), stream: ({ params: id }) => this.api.invitations(id) });
  private readonly me = rxResource({ stream: () => this.api.me() });

  // CompanyService refuses changes to your own membership, so don't offer them
  protected isMe(member: Member): boolean {
    return this.me.hasValue() && this.me.value().id === member.userId;
  }

  protected readonly runner = new FormRunner();
  protected readonly actionError = signal<string | null>(null);
  protected readonly adding = signal(false);
  protected readonly removing = signal<Member | null>(null);
  protected readonly revoking = signal<Invitation | null>(null);
  protected readonly revokeMessage = computed(() => `The invitation for ${this.revoking()?.email ?? ''} will stop working.`);
  protected readonly notice = signal<string | null>(null);
  protected readonly removeMessage = computed(() => `${this.removing()?.fullName ?? ''} will lose access to this company.`);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    role: ['driver' as MemberRole, Validators.required],
  });

  protected when(instant: string): string {
    return formatDateTime(instant, this.ctx.zone());
  }

  protected openAdd(): void {
    this.notice.set(null);
    this.form.reset();
    this.runner.reset();
    this.adding.set(true);
  }

  protected add(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { email } = this.form.getRawValue();
    this.runner.run(this.api.invite(this.ctx.id(), this.form.getRawValue()), () => {
      this.adding.set(false);
      // The same message whether or not the email has an account: the API doesn't tell, on purpose
      this.notice.set(`Invitation sent to ${email}. They'll see it after logging in with that email.`);
      this.invitations.reload();
    }, this.form);
  }

  // Inviting the same email again renews the pending invitation: a new 7 days
  protected resend(invitation: Invitation): void {
    this.actionError.set(null);
    this.api.invite(this.ctx.id(), { email: invitation.email, role: invitation.role }).subscribe({
      next: () => {
        this.notice.set(`Invitation for ${invitation.email} renewed for another 7 days.`);
        this.invitations.reload();
      },
      error: (error: unknown) => this.actionError.set(errorMessage(error)),
    });
  }

  protected revoke(): void {
    const invitation = this.revoking();
    if (!invitation) return;
    this.runner.reset();
    this.runner.run(this.api.revokeInvitation(this.ctx.id(), invitation.invitationId), () => {
      this.revoking.set(null);
      this.invitations.reload();
    });
  }

  protected setRole(member: Member, role: MemberRole): void { this.patch(member, { role }); }
  protected toggleActive(member: Member): void { this.patch(member, { active: !member.active }); }

  private patch(member: Member, body: { role?: MemberRole; active?: boolean }): void {
    this.actionError.set(null);
    this.api.updateMember(this.ctx.id(), member.userId, body).subscribe({
      next: () => this.members.reload(),
      error: (error: unknown) => {
        this.actionError.set(errorMessage(error));
        // Puts the role dropdown back to what the server still has
        this.members.reload();
      },
    });
  }

  protected remove(): void {
    const member = this.removing();
    if (!member) return;
    this.runner.reset();
    this.runner.run(this.api.removeMember(this.ctx.id(), member.userId), () => {
      this.removing.set(null);
      this.members.reload();
    });
  }
}
