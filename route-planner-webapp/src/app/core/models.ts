// TypeScript mirrors of the API's DTO records (feature/**/dto/*.java).
// Instant and LocalDateTime both arrive as ISO strings.

export interface ProblemDetail {
  title?: string;
  status?: number;
  detail?: string;
  errors?: { field: string; message: string }[];
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface LoginResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
}

// The API really does spell this one "fullname"; every response says "fullName"
export interface RegisterRequest {
  email: string;
  password: string;
  fullname: string;
  phone: string;
  acceptTerms: boolean;   // the sign-up checkbox; the API refuses false
}

export interface Me {
  id: number;
  email: string;
  fullName: string;
  phone: string;
  createdAt: string;
}

export interface Company {
  id: number;
  name: string;
  timezone: string;
  createdAt: string;
}

export type MemberRole = 'owner' | 'dispatcher' | 'driver';
export const MEMBER_ROLES: MemberRole[] = ['owner', 'dispatcher', 'driver'];

export interface Member {
  userId: number;
  fullName: string;
  email: string;
  role: MemberRole;
  active: boolean;
  joinedAt: string;
}

export type InvitationStatus = 'pending' | 'accepted' | 'declined' | 'revoked';

// An invitation the owner sent: only what they typed, never whether the email has an account
export interface Invitation {
  invitationId: number;
  email: string;
  role: MemberRole;
  status: InvitationStatus;
  expired: boolean;
  expiresAt: string;
  createdAt: string;
}

// InvitationPreviewResponse.java: what the /invite/:token page shows to whoever holds the email link
export interface InvitationPreview {
  companyId: number;
  companyName: string;
  invitedByName: string;
  email: string;          // where it was sent; suggested at sign-up
  role: MemberRole;
  expiresAt: string;
}

export interface Address {
  id: number;
  rawAddress: string;
  normalizedAddress: string | null;
  latitude: number;
  longitude: number;
  geocodeConfidence: number | null;
  geocodeSource: 'nominatim' | 'geocodio' | 'google' | 'manual_pin';
  createdAt: string;
}

export interface AddressSuggestion {
  formattedAddress: string;
  latitude: number;
  longitude: number;
  precise: boolean;
  token: string | null;
  geocodeSource: string;
}

// Either a signed suggestion or a manual pin, as CreateAddressRequest.java describes
export type NewAddress =
  | { token: string }
  | { rawAddress: string; latitude: number; longitude: number };

export interface Depot {
  id: number;
  name: string;
  address: Address;
}

export type VehicleType = 'motorbike' | 'car' | 'van' | 'truck';
export const VEHICLE_TYPES: VehicleType[] = ['motorbike', 'car', 'van', 'truck'];

export interface Vehicle {
  id: number;
  name: string;
  type: VehicleType;
  capacityKg: number;
  capacityM3: number | null;
  homeDepotId: number;
  active: boolean;
}

export interface VehicleRequest {
  name: string;
  type: VehicleType;
  capacityKg: number;
  homeDepotId: number;
  capacityM3?: number | null;
}

export interface Shift {
  id: number;
  vehicleId: number;
  vehicleName: string;
  driverUserId: number | null;
  driverName: string | null;
  startAt: string;
  endAt: string;
  // On a published route (VehicleShift.publishedRoute): the API refuses to edit, delete or solve with it
  // until that route is released
  published: boolean;
}

export interface ShiftRequest {
  vehicleId: number;
  startAt: string;
  endAt: string;
  driverUserId?: number | null;
}

export interface Customer {
  id: number;
  name: string;
  phone: string | null;
  email: string | null;
  defaultAddress: Address | null;
  createdAt: string;
}

export interface CustomerRequest {
  name?: string;
  phone?: string;
  email?: string;
  defaultAddressId?: number;
}

export interface Item {
  id: number;
  sku: string | null;
  name: string;
  weightKg: number;
  volumeM3: number | null;
}

export interface ItemRequest {
  name?: string;
  sku?: string;
  weightKg?: number;
  volumeM3?: number;
}

export type OrderStatus = 'pending' | 'planned' | 'out_for_delivery' | 'delivered' | 'failed' | 'cancelled';
export const ORDER_STATUSES: OrderStatus[] = ['pending', 'planned', 'out_for_delivery', 'delivered', 'failed', 'cancelled'];

export interface OrderLine {
  itemId: number;
  name: string;
  quantity: number;
  weightKg: number;
}

export interface Order {
  id: number;
  customer: Customer;
  address: Address;
  items: OrderLine[];
  totalWeightKg: number;
  status: OrderStatus;
  windowStart: string | null;
  windowEnd: string | null;
  windowStrict: boolean;
  serviceMinutes: number;
  notes: string | null;
  createdAt: string;
  trackingToken: string | null;   // the customer's /track/{token} link; set when the order's plan is published
}

export interface OrderRequest {
  customerId?: number;
  items?: { itemId: number; quantity: number }[];
  addressId?: number;
  windowStart?: string;
  windowEnd?: string;
  windowStrict?: boolean;
  serviceMinutes?: number;
  notes?: string;
}

export interface PlanRequest {
  planDate: string;
  orderIds: number[];
  shiftIds: number[];
  planPreferences: Record<number, ShiftPrices>;   // keyed by shift id; every shift being solved needs prices
  planScorePreference?: PlanScorePreference;
}

// PlanPreference.java: one shift's prices, in cents
export interface ShiftPrices {
  fuelCentsPerKm: number;
  wageCentsPerHour: number;
  overtimeCentsPerHour: number;
}

// ScoreProps.java. On SOFT the weight is cents per unit (per order left out, per kg over, per minute late)
export interface RuleWeight {
  type: 'HARD' | 'MEDIUM' | 'SOFT';
  weight: number;
}

// PlanScorePreference.java: null keeps that rule's default
export interface PlanScorePreference {
  capacity: RuleWeight | null;
  missingOrder: RuleWeight | null;
  late: RuleWeight | null;
}

export type PlanStatus = 'draft' | 'solving' | 'published' | 'completed' | 'failed';

// PlanSummaryResponse.java: one line of the plan list. Times on the company's wall clock
export interface PlanSummary {
  planId: number;
  planDate: string;
  status: PlanStatus;
  score: string | null;
  createdByName: string;
  createdAt: string | null;
  solvedAt: string | null;
  publishedAt: string | null;
  routeCount: number;
  stopCount: number;
}

// Times are LocalDateTime on the company's wall clock (ZonedTime.toLocalDateTime in the API), with no offset
export interface PlanStop {
  stopId: number;
  sequence: number;
  orderId: number;
  name: string;               // the order's raw address
  arrivalTime: string | null;
  departureTime: string | null;
  minutesLate: number;
  status: StopStatus;
  failureReason: string | null;   // the driver's reason when status is 'failed'
  latitude: number | null;        // the stop's pin; null when its address isn't geocoded
  longitude: number | null;
}

// The driver's answer for a stop. skipped: its order was cancelled, so nobody went there
export type StopStatus = 'pending' | 'arrived' | 'delivered' | 'failed' | 'skipped';

// RouteResponse.java: what a plan holds per vehicle, and what GET /drivers/me/routes lists for a driver
// The driver's answer to a published route; they can change it until the route starts
export type AssignmentStatus = 'pending' | 'accepted' | 'rejected';

export interface PlanRoute {
  routeId: number;
  shiftId: number;
  vehicleId: number;
  stops: PlanStop[];
  // OSRM encoded polyline (precision 5) of the road path, depot to depot; null when OSRM couldn't route it
  geometry: string | null;
  assignmentStatus: AssignmentStatus;
  rejectionReason: string | null;
  answerOpen: boolean;                         // false once the route started or finished; the answer is then final
  startedAt: string | null;                    // company wall clock, like stop times; null until the driver starts
  finishedAt: string | null;
  shareToken: string;                          // opens /route/{token} without logging in
  // When the solver has the van leave the depot and get back, company wall clock. The van may leave after
  // the shift starts, so it doesn't wait outside a window. Missing on plans saved before the API sent it
  plannedStart?: string | null;
  plannedEnd?: string | null;
  // Set once the owner released this turned-down route: it's closed and its orders went back to pending.
  // Missing on plans saved before the API sent it
  releasedAt?: string | null;
}

export interface Plan {
  planId: number;
  name: string;
  status: PlanStatus;
  planDate: string;
  score: string | null;       // null until solved
  routes: PlanRoute[];
  unassignedOrderIds: number[];   // only known right after solving; publishing returns an empty list
}

export interface PositionMessage {
  routeId: number;
  latitude: number;
  longitude: number;
  speedKmh: number | null;
  recordedAt: string;      // company wall clock, like the other LocalDateTime fields
}

export interface VehiclePosition {
  vehicleId: number;
  latitude: number;
  longitude: number;
  routeId: number | null;    // null once the route it was sent for is deleted
  speedKmh: number | null;
  recordedAt: string;

}
// Customer tracking (GET /track/{token}, no login). Spelled like the Java enum TrackingStage
// not_scheduled: its route was turned down and the owner released it; it waits to be planned again
export type TrackingStage = 'scheduled' | 'not_scheduled' | 'on_the_way' | 'next' | 'arrived' | 'delivered' | 'failed';

// TrackingResponse.java. Times are LocalDateTime on the company's wall clock, like the rest of the API
export interface Tracking {
  stage: TrackingStage;
  orderStatus: OrderStatus;
  companyName: string;
  planDate: string;
  address: string;
  latitude: number | null;               // the customer's pin
  longitude: number | null;
  windowStart: string | null;            // the window the customer asked for
  windowEnd: string | null;
  etaStart: string | null;               // null once arrived, delivered or failed
  etaEnd: string | null;
  delayMinutes: number;                  // later than planned; 0 when on time
  stopsBefore: number;
  vehicleLatitude: number | null;        // only when the van is coming to this customer (next, arrived)
  vehicleLongitude: number | null;
  vehicleRecordedAt: string | null;
  geometry: string | null;               // van → customer road path, only when next
  deliveredAt: string | null;
}

// FeedbackRequest.java. priceBand: what they'd pay per month; website is a honeypot the form keeps empty
export type PriceBand = 'nothing' | 'under_10' | 'from_10_to_20' | 'from_20_to_50' | 'from_50_to_100' | 'not_sure';

export interface FeedbackRequest {
  name: string | null;
  email: string | null;
  message: string;
  priceBand: PriceBand;
  priceAmount: number | null;
  website: string;
}

// The public demo planner (POST /demo/solve, GET /demo/places): points on a map in, routes out, nothing saved.
// DemoSolveRequest.java / DemoSolveResponse.java
export interface DemoPoint { latitude: number; longitude: number; }
export interface DemoSolveRequest { depot: DemoPoint; stops: DemoPoint[]; vehicles: number; }
export interface DemoRoute {
  vehicle: number;              // 1, 2, 3
  stops: number[];              // indexes into the request's stops, in driving order
  arrivals: string[];           // "HH:mm", one per stop
  leaves: string;
  returns: string;
  distanceKm: number;
  minutes: number;
  geometry: string | null;      // OSRM polyline; null when OSRM couldn't route it
}
export interface DemoSolveResponse {
  routes: DemoRoute[];          // only the vans the solver used
  unassigned: number[];
  shiftStart: string;
  shiftEnd: string;
  serviceMinutes: number;
}
export interface DemoPlace { label: string; latitude: number; longitude: number; }
