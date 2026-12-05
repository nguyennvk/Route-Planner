import { Routes } from '@angular/router';
import { requireLogin, requireLogout } from './core/auth.guard';

// loadComponent splits each page into its own file that downloads on first visit,
// so someone reading the landing page never pays for the map or the planner.
export const routes: Routes = [
  { path: '', pathMatch: 'full', title: 'Route Scheduler: delivery routes from your orders and shifts', loadComponent: () => import('./features/landing/landing').then((m) => m.Landing) },
  { path: 'login', title: 'Log in · Route Scheduler', canActivate: [requireLogout], loadComponent: () => import('./features/auth/login').then((m) => m.Login) },
  { path: 'register', title: 'Create account · Route Scheduler', canActivate: [requireLogout], loadComponent: () => import('./features/auth/register').then((m) => m.Register) },
  // The driver's share link: deliberately no guard, the token in the URL is the permission
  { path: 'route/:token', title: 'Your route · Route Scheduler', loadComponent: () => import('./features/shared-route/shared-route').then((m) => m.SharedRoute) },
  // The invitation email's link: no guard, so it can say who invited you before you log in or sign up
  { path: 'invite/:token', title: 'Invitation · Route Scheduler', loadComponent: () => import('./features/invite/invite').then((m) => m.Invite) },
  // The customer's tracking link: no guard either, same reason
  { path: 'demo', title: 'Try the route planner · Route Scheduler', loadComponent: () => import('./features/demo/demo-planner').then((m) => m.DemoPlanner) },
  { path: 'terms', title: 'Terms of Service · Route Scheduler', data: { doc: 'terms' }, loadComponent: () => import('./features/legal/legal-page').then((m) => m.LegalPage) },
  { path: 'privacy', title: 'Privacy Policy · Route Scheduler', data: { doc: 'privacy' }, loadComponent: () => import('./features/legal/legal-page').then((m) => m.LegalPage) },
  { path: 'track/:token', title: 'Track your delivery · Route Scheduler', loadComponent: () => import('./features/track-order/track-order').then((m) => m.TrackOrder) },
  { path: 'app', pathMatch: 'full', title: 'Companies · Route Scheduler', canActivate: [requireLogin], loadComponent: () => import('./features/companies/company-list').then((m) => m.CompanyList) },
  {
    path: 'app/:companyId',
    canActivate: [requireLogin],
    loadComponent: () => import('./features/shell/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      { path: 'dashboard', title: 'Dashboard · Route Scheduler', loadComponent: () => import('./features/dashboard/dashboard').then((m) => m.Dashboard) },
      { path: 'my-routes', title: 'My routes · Route Scheduler', loadComponent: () => import('./features/my-routes/my-routes').then((m) => m.MyRoutes) },
      { path: 'plan', title: 'Plan routes · Route Scheduler', loadComponent: () => import('./features/planning/planning').then((m) => m.Planning) },
      { path: 'plans', title: 'Plan history · Route Scheduler', loadComponent: () => import('./features/plans/plan-history').then((m) => m.PlanHistory) },
      { path: 'orders', title: 'Orders · Route Scheduler', loadComponent: () => import('./features/orders/orders').then((m) => m.Orders) },
      { path: 'shifts', title: 'Shifts · Route Scheduler', loadComponent: () => import('./features/shifts/shifts').then((m) => m.Shifts) },
      { path: 'fleet', title: 'Fleet · Route Scheduler', loadComponent: () => import('./features/fleet/fleet').then((m) => m.Fleet) },
      { path: 'customers', title: 'Customers · Route Scheduler', loadComponent: () => import('./features/customers/customers').then((m) => m.Customers) },
      { path: 'items', title: 'Items · Route Scheduler', loadComponent: () => import('./features/items/items').then((m) => m.Items) },
      { path: 'addresses', title: 'Addresses · Route Scheduler', loadComponent: () => import('./features/addresses/addresses').then((m) => m.Addresses) },
      { path: 'team', title: 'Team · Route Scheduler', loadComponent: () => import('./features/team/team').then((m) => m.Team) },
      { path: 'settings', title: 'Company settings · Route Scheduler', loadComponent: () => import('./features/companies/company-settings').then((m) => m.CompanySettings) },
    ],
  },
  { path: '**', redirectTo: '' },
];
