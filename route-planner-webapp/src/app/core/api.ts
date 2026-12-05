import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { EMPTY, Observable, expand, map, reduce } from 'rxjs';
import {
  Address, AddressSuggestion, Company, DemoPlace, DemoSolveRequest, DemoSolveResponse, Customer, CustomerRequest, Depot, Item, ItemRequest, LoginResponse,
  FeedbackRequest, Invitation, Me, InvitationPreview, Member, MemberRole, NewAddress, Order, OrderRequest, OrderStatus, PageResponse, Plan, PlanRequest, PlanRoute, PlanStatus, PlanSummary,
  RegisterRequest, Shift, ShiftRequest, Tracking, Vehicle, VehiclePosition, VehicleRequest, VehicleType,
} from './models';
import { environment } from '../../environments/environment';

// '' in dev (same host, through the proxy); the deployed API's address in a production build
const API = `${environment.apiUrl}/api/v1`;
export const MAX_PAGE_SIZE = 200;

type Query = Record<string, string | number | boolean | null | undefined>;

// Drops unset filters so the URL only carries what the user actually chose
function params(query: Query): HttpParams {
  let result = new HttpParams();
  for (const [key, value] of Object.entries(query)) {
    if (value !== null && value !== undefined && value !== '') {
      result = result.set(key, String(value));
    }
  }
  return result;
}

// One method per controller endpoint, the same role a Feign client would play in Spring.
// These return cold Observables: nothing is sent until something subscribes.
@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);

  // auth
  login(body: { email: string; password: string }) { return this.http.post<LoginResponse>(`${API}/auth/login`, body); }
  register(body: RegisterRequest) { return this.http.post<{ id: number }>(`${API}/auth/register`, body); }
  refresh(refreshToken: string) { return this.http.post<LoginResponse>(`${API}/auth/refresh`, { refreshToken }); }
  logout(refreshToken: string) { return this.http.post<void>(`${API}/auth/logout`, { refreshToken }); }
  me() { return this.http.get<Me>(`${API}/auth/me`); }

  // companies
  companies() { return this.http.get<Company[]>(`${API}/companies`); }
  company(id: number) { return this.http.get<Company>(`${API}/companies/${id}`); }
  createCompany(body: { name: string; timezone: string }) { return this.http.post<Company>(`${API}/companies`, body); }
  updateCompany(id: number, body: { name?: string; timezone?: string }) { return this.http.patch<Company>(`${API}/companies/${id}`, body); }

  // members
  members(companyId: number, role?: MemberRole) {
    return this.http.get<Member[]>(`${API}/companies/${companyId}/members`, { params: params({ role }) });
  }
  updateMember(companyId: number, userId: number, body: { role?: MemberRole; active?: boolean }) { return this.http.patch<Member>(`${API}/companies/${companyId}/members/${userId}`, body); }
  removeMember(companyId: number, userId: number) { return this.http.delete<void>(`${API}/companies/${companyId}/members/${userId}`); }

  // invitations: people join by accepting, never added directly
  invite(companyId: number, body: { email: string; role: MemberRole }) { return this.http.post<Invitation>(`${API}/companies/${companyId}/invitations`, body); }
  invitations(companyId: number) { return this.http.get<Invitation[]>(`${API}/companies/${companyId}/invitations`); }
  revokeInvitation(companyId: number, invitationId: number) { return this.http.delete<void>(`${API}/companies/${companyId}/invitations/${invitationId}`); }
  // The email link's token goes in the body, not the URL, so it stays out of server logs
  previewInvitation(token: string) { return this.http.post<InvitationPreview>(`${API}/invitations/preview`, { token }); }
  acceptInvitation(token: string) { return this.http.post<InvitationPreview>(`${API}/invitations/accept`, { token }); }
  declineInvitation(token: string) { return this.http.post<void>(`${API}/invitations/decline`, { token }); }

  // addresses
  suggestAddresses(rawAddress: string) { return this.http.get<AddressSuggestion[]>(`${API}/addresses/suggestion`, { params: params({ rawAddress }) }); }
  addresses(companyId: number, query: { search?: string; page?: number; size?: number } = {}) {
    return this.http.get<PageResponse<Address>>(`${API}/companies/${companyId}/addresses`, { params: params(query) });
  }
  createAddress(companyId: number, body: NewAddress) { return this.http.post<Address>(`${API}/companies/${companyId}/address`, body); }
  movePin(addressId: number, body: { latitude: number; longitude: number }) { return this.http.patch<Address>(`${API}/addresses/${addressId}`, body); }

  // depots
  depots(companyId: number, query: { page?: number; size?: number } = {}) {
    return this.http.get<PageResponse<Depot>>(`${API}/companies/${companyId}/depots`, { params: params(query) });
  }
  createDepot(companyId: number, body: { name: string; address: NewAddress }) { return this.http.post<Depot>(`${API}/companies/${companyId}/depots`, body); }

  // vehicles
  vehicles(companyId: number, query: { active?: boolean | null; type?: VehicleType | null; page?: number; size?: number } = {}) {
    return this.http.get<PageResponse<Vehicle>>(`${API}/companies/${companyId}/vehicles`, { params: params(query) });
  }
  createVehicle(companyId: number, body: VehicleRequest) { return this.http.post<Vehicle>(`${API}/companies/${companyId}/vehicles`, body); }
  updateVehicle(id: number, body: Partial<VehicleRequest> & { active?: boolean }) { return this.http.patch<Vehicle>(`${API}/vehicles/${id}`, body); }
  deactivateVehicle(id: number) { return this.http.delete<void>(`${API}/vehicles/${id}`); }
  vehiclePosition(vehicleId: number) { return this.http.get<VehiclePosition>(`${API}/vehicles/${vehicleId}/position`); }

  // shifts
  shifts(companyId: number, query: { date: string; driverUserId?: number | null; page?: number; size?: number }) {
    return this.http.get<PageResponse<Shift>>(`${API}/companies/${companyId}/shifts`, { params: params(query) });
  }
  createShift(companyId: number, body: ShiftRequest) { return this.http.post<Shift>(`${API}/companies/${companyId}/shifts`, body); }
  updateShift(id: number, body: Partial<ShiftRequest>) { return this.http.patch<Shift>(`${API}/shifts/${id}`, body); }
  deleteShift(id: number) { return this.http.delete<void>(`${API}/shifts/${id}`); }

  // customers
  customers(companyId: number, query: { search?: string; phone?: string; page?: number; size?: number } = {}) {
    return this.http.get<PageResponse<Customer>>(`${API}/companies/${companyId}/customers`, { params: params(query) });
  }
  createCustomer(companyId: number, body: CustomerRequest) { return this.http.post<Customer>(`${API}/companies/${companyId}/customers`, body); }
  updateCustomer(id: number, body: CustomerRequest) { return this.http.patch<Customer>(`${API}/customers/${id}`, body); }

  // items
  items(companyId: number, query: { page?: number; size?: number } = {}) {
    return this.http.get<PageResponse<Item>>(`${API}/companies/${companyId}/items`, { params: params(query) });
  }
  createItem(companyId: number, body: ItemRequest) { return this.http.post<Item>(`${API}/companies/${companyId}/items`, body); }
  updateItem(id: number, body: ItemRequest) { return this.http.patch<Item>(`${API}/items/${id}`, body); }

  // Public: the landing page's feedback form, no login needed
  sendFeedback(body: FeedbackRequest) { return this.http.post<void>(`${API}/feedback`, body); }
  // Public: the try-it planner on /demo. Rate-limited per IP; nothing is saved
  demoSolve(body: DemoSolveRequest) { return this.http.post<DemoSolveResponse>(`${API}/demo/solve`, body); }
  demoPlaces(query: string) { return this.http.get<DemoPlace[]>(`${API}/demo/places`, { params: { query } }); }

  // orders
  orders(companyId: number, query: { date?: string | null; status?: OrderStatus | null; customerId?: number | null; page?: number; size?: number } = {}) {
    return this.http.get<PageResponse<Order>>(`${API}/companies/${companyId}/orders`, { params: params(query) });
  }
  createOrder(companyId: number, body: OrderRequest) { return this.http.post<Order>(`${API}/companies/${companyId}/orders`, body); }
  updateOrder(id: number, body: OrderRequest) { return this.http.patch<Order>(`${API}/orders/${id}`, body); }
  cancelOrder(id: number) { return this.http.post<Order>(`${API}/orders/${id}/cancel`, {}); }

  // planning: blocks until the solver stops (5 s without improvement, 30 s at most)
  solvePlan(companyId: number, body: PlanRequest) { return this.http.post<Plan>(`${API}/companies/${companyId}/plans`, body); }
  // Owner/dispatcher. Every plan the company made, newest first; with a date, only that day's
  // date: one day; from / to: a range of days, both inclusive
  plans(companyId: number, query: { date?: string | null; from?: string | null; to?: string | null; status?: PlanStatus | null; page?: number; size?: number } = {}) {
    return this.http.get<PageResponse<PlanSummary>>(`${API}/companies/${companyId}/plans`, { params: params(query) });
  }
  // One saved plan with its routes; unassignedOrderIds is always empty (only the solve response knows it)
  plan(planId: number) { return this.http.get<Plan>(`${API}/plans/${planId}`); }
  // Owner only. Every route needs a driver, and the plan's orders become 'planned'
  publishPlan(planId: number, body: { notifyDrivers: boolean }) { return this.http.post<Plan>(`${API}/plans/${planId}/publish`, body); }
  // Owner only, draft or failed plans only (409 otherwise). Its routes and stops go with it, which frees
  // its shifts to be deleted
  deletePlan(planId: number) { return this.http.delete<void>(`${API}/plans/${planId}`); }
  // Owner only. Closes a turned-down route and puts its orders back to pending; returns the updated plan
  releaseRoute(planId: number, routeId: number) { return this.http.post<Plan>(`${API}/plans/${planId}/routes/${routeId}/release`, {}); }
  // Owner/dispatcher. Last known position of each van on a route in progress; vans that haven't sent one are left out
  planPositions(planId: number) { return this.http.get<VehiclePosition[]>(`${API}/plans/${planId}/positions`); }

  // drivers: the logged-in user's routes from published plans, across all their companies, earliest first
  myRoutes() { return this.http.get<PlanRoute[]>(`${API}/drivers/me/routes`); }
  acceptMyRoute(routeId: number) { return this.http.post<PlanRoute>(`${API}/drivers/me/routes/${routeId}/accept`, null); }
  rejectMyRoute(routeId: number, reason: string | null) { return this.http.post<PlanRoute>(`${API}/drivers/me/routes/${routeId}/reject`, { reason }); }
  startMyRoute(routeId: number) { return this.http.post<PlanRoute>(`${API}/drivers/me/routes/${routeId}/start`, null); }
  finishMyRoute(routeId: number) { return this.http.post<PlanRoute>(`${API}/drivers/me/routes/${routeId}/finish`, null); }
  // One stop's answer while the route is in progress; each returns the whole route
  arriveMyStop(routeId: number, stopId: number) { return this.http.post<PlanRoute>(`${API}/drivers/me/routes/${routeId}/stops/${stopId}/arrive`, null); }
  deliverMyStop(routeId: number, stopId: number) { return this.http.post<PlanRoute>(`${API}/drivers/me/routes/${routeId}/stops/${stopId}/deliver`, null); }
  failMyStop(routeId: number, stopId: number, reason: string) { return this.http.post<PlanRoute>(`${API}/drivers/me/routes/${routeId}/stops/${stopId}/fail`, { reason }); }
  // recordedAt: when the phone took the fix (ISO instant). The API keeps only positions newer than the stored one,
  // so a late request can't move the van backwards
  postDriverPosition(routeId: number, position: { latitude: number; longitude: number; speedKmh: number | null; recordedAt: string }) {
    return this.http.post<void>(`${API}/drivers/me/routes/${routeId}/position`, position);
  }

  // Share link: no login, the token in the path is the permission
  sharedRoute(token: string) { return this.http.get<PlanRoute>(`${API}/shared/routes/${encodeURIComponent(token)}`); }
  acceptSharedRoute(token: string) { return this.http.post<PlanRoute>(`${API}/shared/routes/${encodeURIComponent(token)}/accept`, null); }
  rejectSharedRoute(token: string, reason: string | null) { return this.http.post<PlanRoute>(`${API}/shared/routes/${encodeURIComponent(token)}/reject`, { reason }); }
  startSharedRoute(token: string) { return this.http.post<PlanRoute>(`${API}/shared/routes/${encodeURIComponent(token)}/start`, null); }
  finishSharedRoute(token: string) { return this.http.post<PlanRoute>(`${API}/shared/routes/${encodeURIComponent(token)}/finish`, null); }
  arriveSharedStop(token: string, stopId: number) { return this.http.post<PlanRoute>(`${API}/shared/routes/${encodeURIComponent(token)}/stops/${stopId}/arrive`, null); }
  deliverSharedStop(token: string, stopId: number) { return this.http.post<PlanRoute>(`${API}/shared/routes/${encodeURIComponent(token)}/stops/${stopId}/deliver`, null); }
  failSharedStop(token: string, stopId: number, reason: string) { return this.http.post<PlanRoute>(`${API}/shared/routes/${encodeURIComponent(token)}/stops/${stopId}/fail`, { reason }); }

  // Customer's tracking link: no login either, the token is the permission
  trackOrder(token: string) { return this.http.get<Tracking>(`${API}/track/${encodeURIComponent(token)}`); }
}

// Follows totalPages for lists a dropdown or the planner needs in full (the API caps a page at 200)
export function fetchAll<T>(fetchPage: (page: number) => Observable<PageResponse<T>>): Observable<T[]> {
  return fetchPage(0).pipe(
    expand((res) => (res.page + 1 < res.totalPages ? fetchPage(res.page + 1) : EMPTY)),
    map((res) => res.content),
    reduce((all, content) => all.concat(content), [] as T[]),
  );
}
