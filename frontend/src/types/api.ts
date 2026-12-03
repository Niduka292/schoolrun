// Exact mirrors of backend Spring Boot enums and DTOs

export type Role = 'PASSENGER' | 'VAN_OWNER' | 'DRIVER' | 'ADMIN';
export type AccountStatus = 'ACTIVE' | 'INACTIVE' | 'SUSPENDED';
export type AssignmentStatus = 'ACTIVE' | 'INACTIVE';
export type FuelType = 'PETROL' | 'DIESEL' | 'ELECTRIC' | 'HYBRID';
export type VehicleStatus = 'ACTIVE' | 'INACTIVE' | 'MAINTENANCE';
export type TripType = 'MORNING' | 'AFTERNOON';
export type TripStatus = 'CONFIRMED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';
export type StopType =
  | 'START'
  | 'PASSENGER_PICKUP'
  | 'PASSENGER_DROPOFF'
  | 'SCHOOL_PICKUP'
  | 'SCHOOL_DROPOFF'
  | 'END';
export type StopStatus = 'PENDING' | 'ARRIVED' | 'COMPLETED' | 'SKIPPED';
export type PassengerTripStatus =
  | 'EXPECTED'
  | 'PICKED_UP'
  | 'DROPPED_OFF'
  | 'NO_SHOW'
  | 'CANCELLED';

export interface ApiErrorResponse {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors?: Record<string, string> | null;
}

// --- Auth ---
export interface RegisterRequest {
  firstName: string;
  lastName: string;
  email: string;
  phoneNumber: string;
  password: string;
  roles: Role[];
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RefreshTokenRequest {
  refreshToken: string;
}

export interface UserProfileResponse {
  userId: number;
  firstName: string;
  lastName: string;
  email: string;
  phoneNumber: string;
  accountStatus: AccountStatus;
  roles: Role[];
  createdAt: string;
  updatedAt: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserProfileResponse;
}

export interface UpdateUserProfileRequest {
  firstName?: string;
  lastName?: string;
  phoneNumber?: string;
}

// --- Schools ---
export interface SchoolResponse {
  schoolId: number;
  name: string;
  address: string;
  latitude: number | null;
  longitude: number | null;
  defaultStartTime: string | null;
  defaultEndTime: string | null;
  active: boolean;
}

export interface CreateSchoolRequest {
  name: string;
  address: string;
  latitude?: number | null;
  longitude?: number | null;
  defaultStartTime?: string | null;
  defaultEndTime?: string | null;
}

export interface UpdateSchoolRequest {
  name?: string;
  address?: string;
  latitude?: number | null;
  longitude?: number | null;
  defaultStartTime?: string | null;
  defaultEndTime?: string | null;
  active?: boolean;
}

export interface SchoolSummary {
  schoolId: number;
  name: string;
  address: string;
}

// --- Vehicles ---
export interface VehiclePublicResponse {
  vehicleId: number;
  registrationNumber: string;
  vehicleType: string;
  make: string | null;
  model: string | null;
  year: number | null;
  capacity: number;
  activePassengers: number;
  availableSeats: number;
  status: VehicleStatus;
  ownerName: string;
  contactPhone: string;
  schoolsServed: SchoolSummary[];
}

export interface PagedVehicleDiscoveryResponse {
  content: VehiclePublicResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface VehicleResponse {
  vehicleId: number;
  ownerId: number;
  ownerName: string;
  ownerPhone: string;
  registrationNumber: string;
  vehicleType: string;
  make: string | null;
  model: string | null;
  year: number | null;
  capacity: number;
  activePassengers: number;
  availableSeats: number;
  fuelType: FuelType;
  tankCapacity: number | null;
  baselineFuelEfficiency: number | null;
  status: VehicleStatus;
  startAddress: string | null;
  startLatitude: number | null;
  startLongitude: number | null;
  schoolsServed: SchoolSummary[];
}

export interface CreateVehicleRequest {
  registrationNumber: string;
  vehicleType: string;
  make?: string;
  model?: string;
  year?: number | null;
  capacity: number;
  fuelType: FuelType;
  tankCapacity?: number | null;
  baselineFuelEfficiency?: number | null;
  startAddress?: string | null;
  startLatitude?: number | null;
  startLongitude?: number | null;
}

export interface UpdateVehicleRequest {
  vehicleType?: string;
  make?: string;
  model?: string;
  year?: number | null;
  capacity?: number;
  fuelType?: FuelType;
  tankCapacity?: number | null;
  baselineFuelEfficiency?: number | null;
  status?: VehicleStatus;
  startAddress?: string | null;
  startLatitude?: number | null;
  startLongitude?: number | null;
}

export interface UpdateStartLocationRequest {
  startAddress?: string | null;
  startLatitude?: number | null;
  startLongitude?: number | null;
}

export interface AssignSchoolRequest {
  schoolId: number;
}

export interface VehicleSchoolResponse {
  vehicleSchoolId: number;
  vehicleId: number;
  schoolId: number;
  schoolName: string;
  schoolAddress: string;
  active: boolean;
}

export interface AssignPassengerRequest {
  passengerId?: number;
  studentCode?: string;
  joinedDate?: string;
}

export interface VehiclePassengerResponse {
  vehiclePassengerId: number;
  vehicleId: number;
  passengerId: number;
  studentCode: string;
  passengerName: string;
  contactPhone: string;
  schoolId: number;
  schoolName: string;
  grade: string;
  pickupAddress: string;
  pickupLatitude: number | null;
  pickupLongitude: number | null;
  status: AssignmentStatus;
  joinedDate: string;
  leftDate: string | null;
}

export interface VehicleDailyTravelStatusResponse {
  passengerId: number;
  passengerName: string;
  grade: string;
  schoolId: number;
  schoolName: string;
  pickupAddress: string;
  pickupLatitude: number | null;
  pickupLongitude: number | null;
  travelDate: string;
  morningTravel: boolean;
  afternoonTravel: boolean;
  isDefault: boolean;
}

// --- Passengers ---
export interface PassengerProfileResponse {
  passengerId: number;
  studentCode: string;
  studentName: string | null;
  userId: number;
  firstName: string;
  lastName: string;
  schoolId: number;
  schoolName: string;
  grade: string;
  pickupAddress: string;
  pickupLatitude: number | null;
  pickupLongitude: number | null;
  defaultMorningTravel: boolean;
  defaultAfternoonTravel: boolean;
  assignedVehicleId: number | null;
  assignedVehicleRegistration: string | null;
}

export interface UpsertPassengerProfileRequest {
  studentName?: string;
  schoolId: number;
  grade: string;
  pickupAddress: string;
  pickupLatitude?: number | null;
  pickupLongitude?: number | null;
  defaultMorningTravel?: boolean;
  defaultAfternoonTravel?: boolean;
}

export interface DailyTravelStatusResponse {
  travelStatusId: number | null;
  passengerId: number;
  travelDate: string;
  morningTravel: boolean;
  afternoonTravel: boolean;
  isDefault: boolean;
  updatedAt: string | null;
  lateChangeNotificationSent: boolean;
}

export interface UpdateDailyTravelStatusRequest {
  morningTravel: boolean;
  afternoonTravel: boolean;
}

// --- Routes ---
export interface RouteStopRequest {
  sequenceNumber: number;
  stopType: StopType;
  passengerId?: number | null;
  schoolId?: number | null;
  latitude?: number | null;
  longitude?: number | null;
}

export interface RouteStopResponse {
  routeStopId: number | null;
  sequenceNumber: number;
  stopType: StopType;
  passengerId: number | null;
  passengerName: string | null;
  schoolId: number | null;
  schoolName: string | null;
  label: string;
  latitude: number | null;
  longitude: number | null;
}

export interface CreateRouteRequest {
  routeName: string;
  tripType: TripType;
  stops: RouteStopRequest[];
}

export interface UpdateRouteRequest {
  routeName: string;
  tripType: TripType;
  active?: boolean;
  stops: RouteStopRequest[];
}

export interface RouteResponse {
  routeId: number;
  vehicleId: number;
  routeName: string;
  tripType: TripType;
  estimatedDistance: number | null;
  estimatedDurationMinutes: number | null;
  active: boolean;
  stops: RouteStopResponse[];
}

export interface RoutePlanResponse {
  vehicleId: number;
  tripDate: string;
  tripType: TripType;
  defaultRouteId: number | null;
  defaultRouteName: string | null;
  confirmedTripExists: boolean;
  existingTripId: number | null;
  eligiblePassengerCount: number;
  estimatedDistanceKm: number | null;
  estimatedDurationMinutes: number | null;
  proposedStops: RouteStopResponse[];
  warnings: string[];
}

export interface EstimateStopInput {
  sequenceNumber: number;
  stopType: StopType;
  passengerId?: number | null;
  schoolId?: number | null;
  label?: string;
  latitude?: number | null;
  longitude?: number | null;
}

export interface RouteEstimateRequest {
  plannedStartTime?: string | null;
  tripDate?: string | null;
  stops: EstimateStopInput[];
}

export interface EstimatedStopLeg {
  sequenceNumber: number;
  stopType: StopType;
  passengerId: number | null;
  schoolId: number | null;
  label: string;
  latitude: number | null;
  longitude: number | null;
  distanceFromPreviousKm: number | null;
  durationFromPreviousMinutes: number | null;
  estimatedArrivalTime: string | null;
}

export interface RouteEstimateResponse {
  totalDistanceKm: number | null;
  totalDurationMinutes: number | null;
  disclaimer: string;
  legs: EstimatedStopLeg[];
  warnings: string[];
  routeGeometry?: [number, number][];
}

// --- Trips ---
export interface ConfirmTripStopRequest {
  sequenceNumber: number;
  stopType: StopType;
  passengerId?: number | null;
  schoolId?: number | null;
  latitude?: number | null;
  longitude?: number | null;
}

export interface ConfirmTripRequest {
  tripDate: string;
  tripType: TripType;
  plannedStartTime?: string | null;
  stops: ConfirmTripStopRequest[];
}

export interface CompleteTripRequest {
  actualDistance?: number | null;
  actualFuelConsumption?: number | null;
}

export interface UpdateTripStopStatusRequest {
  status: StopStatus;
}

export interface UpdateTripPassengerStatusRequest {
  travelStatus: PassengerTripStatus;
}

export interface TripStopResponse {
  tripStopId: number;
  sequenceNumber: number;
  stopType: StopType;
  passengerId: number | null;
  passengerName: string | null;
  schoolId: number | null;
  schoolName: string | null;
  latitude: number | null;
  longitude: number | null;
  estimatedArrivalTime: string | null;
  actualArrivalTime: string | null;
  distanceFromPrevious: number | null;
  estimatedDurationFromPreviousMinutes: number | null;
  status: StopStatus;
}

export interface TripPassengerResponse {
  tripPassengerId: number;
  passengerId: number;
  passengerName: string;
  schoolName: string;
  travelStatus: PassengerTripStatus;
  pickupTime: string | null;
  dropoffTime: string | null;
}

export interface TripResponse {
  tripId: number;
  vehicleId: number;
  vehicleRegistration: string;
  driverId: number | null;
  driverName: string | null;
  tripDate: string;
  tripType: TripType;
  status: TripStatus;
  plannedStartTime: string | null;
  actualStartTime: string | null;
  actualEndTime: string | null;
  estimatedDistance: number | null;
  estimatedDurationMinutes: number | null;
  actualDistance: number | null;
  actualDurationMinutes: number | null;
  estimatedFuelConsumption: number | null;
  actualFuelConsumption: number | null;
  confirmedAt: string | null;
  stops: TripStopResponse[];
  passengers: TripPassengerResponse[];
}

// --- Fuel ---
export interface CreateFuelRecordRequest {
  recordedAt: string;
  fuelAddedLitres: number;
  odometerReading: number;
  fullTank: boolean;
  odometerReplacementOverride?: boolean;
}

export interface UpdateFuelRecordRequest {
  recordedAt?: string;
  fuelAddedLitres?: number;
  odometerReading?: number;
  fullTank?: boolean;
  odometerReplacementOverride?: boolean;
}

export interface FuelRecordResponse {
  fuelRecordId: number;
  vehicleId: number;
  recordedAt: string;
  fuelAddedLitres: number;
  odometerReading: number;
  fullTank: boolean;
}

export interface FuelSummaryResponse {
  vehicleId: number;
  vehicleRegistration: string;
  totalRecords: number;
  fullTankIntervalsUsed: number;
  totalObservedFuelLitres: number;
  latestOdometerReading: number | null;
  totalObservedDistanceKm: number | null;
  calculatedKmPerLitre: number | null;
  baselineKmPerLitre: number | null;
  calculationBasis: string;
  dataLimitationNote: string | null;
}

// --- Notifications ---
export interface DriverNotificationResponse {
  notificationId: string;
  driverId: number;
  vehicleId: number;
  tripId: number;
  passengerId: number;
  travelDate: string;
  tripType: TripType;
  message: string;
  reviewed: boolean;
  createdAt: string;
}
