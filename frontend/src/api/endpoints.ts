import { apiRequest } from './client';
import type {
  AssignPassengerRequest,
  AssignSchoolRequest,
  AuthResponse,
  CompleteTripRequest,
  ConfirmTripRequest,
  CreateFuelRecordRequest,
  CreateRouteRequest,
  CreateSchoolRequest,
  CreateVehicleRequest,
  DailyTravelStatusResponse,
  DriverNotificationResponse,
  FuelRecordResponse,
  FuelSummaryResponse,
  LoginRequest,
  PagedVehicleDiscoveryResponse,
  PassengerProfileResponse,
  RefreshTokenRequest,
  RegisterRequest,
  RouteEstimateRequest,
  RouteEstimateResponse,
  RoutePlanResponse,
  RouteResponse,
  SchoolResponse,
  TripPassengerResponse,
  TripResponse,
  TripStopResponse,
  TripType,
  UpdateDailyTravelStatusRequest,
  UpdateFuelRecordRequest,
  UpdateRouteRequest,
  UpdateSchoolRequest,
  UpdateStartLocationRequest,
  UpdateTripPassengerStatusRequest,
  UpdateTripStopStatusRequest,
  UpdateUserProfileRequest,
  UpdateVehicleRequest,
  UpsertPassengerProfileRequest,
  UserProfileResponse,
  VehicleDailyTravelStatusResponse,
  VehiclePassengerResponse,
  VehiclePublicResponse,
  VehicleResponse,
  VehicleSchoolResponse,
} from '../types/api';

// --- Auth & User ---
export const authApi = {
  register: (data: RegisterRequest) =>
    apiRequest<AuthResponse>('/api/v1/auth/register', {
      method: 'POST',
      body: data,
      skipAuth: true,
    }),

  login: (data: LoginRequest) =>
    apiRequest<AuthResponse>('/api/v1/auth/login', {
      method: 'POST',
      body: data,
      skipAuth: true,
    }),

  refresh: (data: RefreshTokenRequest) =>
    apiRequest<AuthResponse>('/api/v1/auth/refresh', {
      method: 'POST',
      body: data,
      skipAuth: true,
    }),

  logout: (refreshToken?: string | null) =>
    apiRequest<void>('/api/v1/auth/logout', {
      method: 'POST',
      body: refreshToken ? { refreshToken } : undefined,
    }),

  getMe: () => apiRequest<UserProfileResponse>('/api/v1/users/me'),

  updateMe: (data: UpdateUserProfileRequest) =>
    apiRequest<UserProfileResponse>('/api/v1/users/me', {
      method: 'PATCH',
      body: data,
    }),
};

// --- Schools ---
export const schoolsApi = {
  search: (search?: string) => {
    const qs = search?.trim() ? `?search=${encodeURIComponent(search.trim())}` : '';
    return apiRequest<SchoolResponse[]>(`/api/v1/schools${qs}`, { skipAuth: true });
  },

  getById: (schoolId: number) =>
    apiRequest<SchoolResponse>(`/api/v1/schools/${schoolId}`, { skipAuth: true }),

  create: (data: CreateSchoolRequest) =>
    apiRequest<SchoolResponse>('/api/v1/schools', {
      method: 'POST',
      body: data,
    }),

  update: (schoolId: number, data: UpdateSchoolRequest) =>
    apiRequest<SchoolResponse>(`/api/v1/schools/${schoolId}`, {
      method: 'PATCH',
      body: data,
    }),
};

// --- Vehicles ---
export const vehiclesApi = {
  discoverBySchool: (schoolId: number, page = 0, size = 20) =>
    apiRequest<PagedVehicleDiscoveryResponse>(
      `/api/v1/vehicles?schoolId=${schoolId}&page=${page}&size=${size}`,
      { skipAuth: true }
    ),

  getPublicById: (vehicleId: number) =>
    apiRequest<VehiclePublicResponse>(`/api/v1/vehicles/${vehicleId}?publicOnly=true`, {
      skipAuth: true,
    }),

  listManaged: () => apiRequest<VehicleResponse[]>('/api/v1/vehicles'),

  getDetail: (vehicleId: number) =>
    apiRequest<VehicleResponse>(`/api/v1/vehicles/${vehicleId}`),

  create: (data: CreateVehicleRequest) =>
    apiRequest<VehicleResponse>('/api/v1/vehicles', {
      method: 'POST',
      body: data,
    }),

  update: (vehicleId: number, data: UpdateVehicleRequest) =>
    apiRequest<VehicleResponse>(`/api/v1/vehicles/${vehicleId}`, {
      method: 'PATCH',
      body: data,
    }),

  updateStartLocation: (vehicleId: number, data: UpdateStartLocationRequest) =>
    apiRequest<VehicleResponse>(`/api/v1/vehicles/${vehicleId}/start-location`, {
      method: 'PATCH',
      body: data,
    }),

  getSchools: (vehicleId: number) =>
    apiRequest<VehicleSchoolResponse[]>(`/api/v1/vehicles/${vehicleId}/schools`),

  addSchool: (vehicleId: number, data: AssignSchoolRequest) =>
    apiRequest<VehicleSchoolResponse>(`/api/v1/vehicles/${vehicleId}/schools`, {
      method: 'POST',
      body: data,
    }),

  removeSchool: (vehicleId: number, schoolId: number) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/schools/${schoolId}`, {
      method: 'DELETE',
    }),

  getPassengers: (vehicleId: number) =>
    apiRequest<VehiclePassengerResponse[]>(`/api/v1/vehicles/${vehicleId}/passengers`),

  assignPassenger: (vehicleId: number, data: AssignPassengerRequest) =>
    apiRequest<VehiclePassengerResponse>(`/api/v1/vehicles/${vehicleId}/passengers`, {
      method: 'POST',
      body: data,
    }),

  removePassenger: (vehicleId: number, passengerId: number) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/passengers/${passengerId}`, {
      method: 'DELETE',
    }),

  getTravelStatus: (vehicleId: number, date: string) =>
    apiRequest<VehicleDailyTravelStatusResponse[]>(
      `/api/v1/vehicles/${vehicleId}/travel-status?date=${encodeURIComponent(date)}`
    ),
};

// --- Passengers ---
export const passengersApi = {
  getMyProfile: () => apiRequest<PassengerProfileResponse>('/api/v1/passengers/me'),

  upsertMyProfile: (data: UpsertPassengerProfileRequest) =>
    apiRequest<PassengerProfileResponse>('/api/v1/passengers/me', {
      method: 'PUT',
      body: data,
    }),

  getMyTravelStatus: (date: string) =>
    apiRequest<DailyTravelStatusResponse>(
      `/api/v1/passengers/me/travel-status?date=${encodeURIComponent(date)}`
    ),

  upsertMyTravelStatus: (date: string, data: UpdateDailyTravelStatusRequest) =>
    apiRequest<DailyTravelStatusResponse>(
      `/api/v1/passengers/me/travel-status/${encodeURIComponent(date)}`,
      {
        method: 'PUT',
        body: data,
      }
    ),
};

// --- Routes ---
export const routesApi = {
  listByVehicle: (vehicleId: number) =>
    apiRequest<RouteResponse[]>(`/api/v1/vehicles/${vehicleId}/routes`),

  getById: (vehicleId: number, routeId: number) =>
    apiRequest<RouteResponse>(`/api/v1/vehicles/${vehicleId}/routes/${routeId}`),

  create: (vehicleId: number, data: CreateRouteRequest) =>
    apiRequest<RouteResponse>(`/api/v1/vehicles/${vehicleId}/routes`, {
      method: 'POST',
      body: data,
    }),

  update: (vehicleId: number, routeId: number, data: UpdateRouteRequest) =>
    apiRequest<RouteResponse>(`/api/v1/vehicles/${vehicleId}/routes/${routeId}`, {
      method: 'PUT',
      body: data,
    }),

  deactivate: (vehicleId: number, routeId: number) =>
    apiRequest<void>(`/api/v1/vehicles/${vehicleId}/routes/${routeId}`, {
      method: 'DELETE',
    }),

  getPlan: (vehicleId: number, date: string, tripType: TripType) =>
    apiRequest<RoutePlanResponse>(
      `/api/v1/vehicles/${vehicleId}/route-plan?date=${encodeURIComponent(date)}&tripType=${tripType}`
    ),

  estimate: (data: RouteEstimateRequest) =>
    apiRequest<RouteEstimateResponse>('/api/v1/routes/estimate', {
      method: 'POST',
      body: data,
    }),
};

// --- Trips ---
export const tripsApi = {
  listByVehicle: (vehicleId: number) =>
    apiRequest<TripResponse[]>(`/api/v1/vehicles/${vehicleId}/trips`),

  confirm: (vehicleId: number, data: ConfirmTripRequest) =>
    apiRequest<TripResponse>(`/api/v1/vehicles/${vehicleId}/trips`, {
      method: 'POST',
      body: data,
    }),

  getById: (tripId: number) => apiRequest<TripResponse>(`/api/v1/trips/${tripId}`),

  adjust: (tripId: number, data: ConfirmTripRequest) =>
    apiRequest<TripResponse>(`/api/v1/trips/${tripId}`, {
      method: 'PUT',
      body: data,
    }),

  start: (tripId: number) =>
    apiRequest<TripResponse>(`/api/v1/trips/${tripId}/start`, {
      method: 'POST',
    }),

  complete: (tripId: number, data?: CompleteTripRequest) =>
    apiRequest<TripResponse>(`/api/v1/trips/${tripId}/complete`, {
      method: 'POST',
      body: data,
    }),

  cancel: (tripId: number) =>
    apiRequest<TripResponse>(`/api/v1/trips/${tripId}/cancel`, {
      method: 'POST',
    }),

  updateStopStatus: (
    tripId: number,
    tripStopId: number,
    data: UpdateTripStopStatusRequest
  ) =>
    apiRequest<TripStopResponse>(`/api/v1/trips/${tripId}/stops/${tripStopId}`, {
      method: 'PATCH',
      body: data,
    }),

  updatePassengerStatus: (
    tripId: number,
    passengerId: number,
    data: UpdateTripPassengerStatusRequest
  ) =>
    apiRequest<TripPassengerResponse>(
      `/api/v1/trips/${tripId}/passengers/${passengerId}`,
      {
        method: 'PATCH',
        body: data,
      }
    ),
};

// --- Fuel ---
export const fuelApi = {
  listRecords: (vehicleId: number) =>
    apiRequest<FuelRecordResponse[]>(`/api/v1/vehicles/${vehicleId}/fuel-records`),

  createRecord: (vehicleId: number, data: CreateFuelRecordRequest) =>
    apiRequest<FuelRecordResponse>(`/api/v1/vehicles/${vehicleId}/fuel-records`, {
      method: 'POST',
      body: data,
    }),

  updateRecord: (
    vehicleId: number,
    fuelRecordId: number,
    data: UpdateFuelRecordRequest
  ) =>
    apiRequest<FuelRecordResponse>(
      `/api/v1/vehicles/${vehicleId}/fuel-records/${fuelRecordId}`,
      {
        method: 'PATCH',
        body: data,
      }
    ),

  getSummary: (vehicleId: number) =>
    apiRequest<FuelSummaryResponse>(`/api/v1/vehicles/${vehicleId}/fuel-summary`),
};

// --- Notifications ---
export const notificationsApi = {
  list: () => apiRequest<DriverNotificationResponse[]>('/api/v1/notifications'),

  markReviewed: (notificationId: string) =>
    apiRequest<DriverNotificationResponse>(
      `/api/v1/notifications/${encodeURIComponent(notificationId)}/review`,
      { method: 'POST' }
    ),
};
