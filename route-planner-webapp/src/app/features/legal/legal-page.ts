import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { marked } from 'marked';
import privacy from '../../../legal/privacy-policy.md';
import terms from '../../../legal/terms-of-service.md';
import { Brand } from '../../shared/brand';

// The documents are the markdown files in src/legal: edit those, not this page. The build bundles them as text
// (angular.json "loader"), so they load with this page's chunk without an extra request
const DOCUMENTS = { terms, privacy } as const;
export type LegalDocument = keyof typeof DOCUMENTS;

@Component({
  selector: 'app-legal-page',
  imports: [RouterLink, Brand],
  template: `
    <header class="top">
      <a routerLink="/"><app-brand /></a>
      <nav>
        <a routerLink="/terms" [class.current]="doc() === 'terms'">Terms of Service</a>
        <a routerLink="/privacy" [class.current]="doc() === 'privacy'">Privacy Policy</a>
      </nav>
    </header>
    <!-- Our own markdown, not user input. Angular still sanitizes innerHTML -->
    <article class="prose" [innerHTML]="html()"></article>
  `,
  styles: `
    :host { display: block; min-height: 100vh; background: var(--surface); }
    .top { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px 24px;
           max-width: 780px; margin: 0 auto; padding: 20px 20px 0; }
    .top > a { color: var(--ink); text-decoration: none; }
    nav { display: flex; gap: 18px; font-size: 14px; }
    nav a { color: var(--ink-muted); text-decoration: none; }
    nav a.current { color: var(--ink); font-weight: 600; }
    .prose { max-width: 780px; margin: 0 auto; padding: 8px 20px 64px; line-height: 1.6; color: var(--ink); overflow-wrap: anywhere; }
    .prose ::ng-deep h1 { font-size: 30px; line-height: 1.2; margin: 28px 0 6px; }
    .prose ::ng-deep h2 { font-size: 20px; margin: 36px 0 8px; }
    .prose ::ng-deep h3 { font-size: 16px; margin: 24px 0 6px; }
    .prose ::ng-deep p, .prose ::ng-deep li { font-size: 15px; }
    .prose ::ng-deep ul { padding-left: 22px; }
    .prose ::ng-deep li + li { margin-top: 4px; }
    .prose ::ng-deep hr { border: 0; border-top: 1px solid var(--line); margin: 28px 0; }
    .prose ::ng-deep blockquote { margin: 20px 0; padding: 2px 18px; border-left: 3px solid var(--brand);
                                  background: var(--brand-soft); border-radius: var(--radius-m); }
    .prose ::ng-deep table { display: block; overflow-x: auto; border-collapse: collapse; margin: 12px 0; font-size: 14px; }
    .prose ::ng-deep th, .prose ::ng-deep td { padding: 8px 12px; border: 1px solid var(--line); text-align: left; vertical-align: top; }
    .prose ::ng-deep th { background: var(--surface-sunken); }
  `,
})
export class LegalPage {
  // From the route's data ({ doc: 'terms' }), bound by withComponentInputBinding() like a URL parameter
  readonly doc = input.required<LegalDocument>();
  protected readonly html = computed(() => marked.parse(DOCUMENTS[this.doc()], { async: false }));
}
