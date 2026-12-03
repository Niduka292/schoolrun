import React, { useCallback, useEffect, useState } from 'react';
import {
  Navigation,
  Play,
  CheckCircle2,
  XCircle,
  MapPin,
  Users,
  X,
} from 'lucide-react';
import { tripsApi, vehiclesApi } from '../api/endpoints';
import type {
  PassengerTripStatus,
  StopStatus,
  TripResponse,
  VehicleResponse,
} from '../types/api';
import {
  Badge,
  Card,
  EmptyState,
  ErrorBanner,
  PageHeader,
  Spinner,
  dangerBtnClass,
  formatDateTime,
  formatError,
  formatTime,
  inputClass,
  labelClass,
  primaryBtnClass,
  secondaryBtnClass,
} from '../components/ui';
import { useToast } from '../context/ToastContext';

const STOP_STATUSES: StopStatus[] = ['PENDING', 'ARRIVED', 'COMPLETED', 'SKIPPED'];
const PAX_STATUSES: PassengerTripStatus[] = [
  'EXPECTED',
  'PICKED_UP',
  'DROPPED_OFF',
  'NO_SHOW',
  'CANCELLED',
];

function tripStatusTone(status: TripResponse['status']) {
  switch (status) {
    case 'CONFIRMED':
      return 'sky' as const;
    case 'IN_PROGRESS':
      return 'amber' as const;
    case 'COMPLETED':
      return 'emerald' as const;
    case 'CANCELLED':
      return 'rose' as const;
  }
}

export function TripsPage() {
  const { notify } = useToast();
  const [vehicles, setVehicles] = useState<VehicleResponse[]>([]);
  const [selectedVehicleId, setSelectedVehicleId] = useState<number | null>(null);
  const [trips, setTrips] = useState<TripResponse[]>([]);
  const [activeTrip, setActiveTrip] = useState<TripResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadingTrips, setLoadingTrips] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Complete modal state
  const [completeModalOpen, setCompleteModalOpen] = useState(false);
  const [actualDistance, setActualDistance] = useState('');
  const [actualFuel, setActualFuel] = useState('');
  const [actionBusy, setActionBusy] = useState(false);

  const loadVehicles = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const list = await vehiclesApi.listManaged();
      setVehicles(list);
      if (list.length > 0 && !selectedVehicleId) {
        setSelectedVehicleId(list[0].vehicleId);
      }
    } catch (err) {
      setError(formatError(err));
    } finally {
      setLoading(false);
    }
  }, [selectedVehicleId]);

  useEffect(() => {
    loadVehicles();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const loadTrips = useCallback(async (vid: number) => {
    setLoadingTrips(true);
    try {
      const list = await tripsApi.listByVehicle(vid);
      setTrips(list);
      setActiveTrip((prev) => {
        if (prev) {
          const found = list.find((t) => t.tripId === prev.tripId);
          if (found) return found;
        }
        return list[0] ?? null;
      });
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setLoadingTrips(false);
    }
  }, [notify]);

  useEffect(() => {
    if (selectedVehicleId != null) {
      loadTrips(selectedVehicleId);
    }
  }, [selectedVehicleId, loadTrips]);

  const refreshTrip = async (tripId: number) => {
    const fresh = await tripsApi.getById(tripId);
    setActiveTrip(fresh);
    setTrips((prev) => prev.map((t) => (t.tripId === tripId ? fresh : t)));
  };

  const handleStart = async () => {
    if (!activeTrip) return;
    setActionBusy(true);
    try {
      const updated = await tripsApi.start(activeTrip.tripId);
      setActiveTrip(updated);
      setTrips((prev) => prev.map((t) => (t.tripId === updated.tripId ? updated : t)));
      notify('Trip started!', 'success');
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setActionBusy(false);
    }
  };

  const handleComplete = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeTrip) return;
    setActionBusy(true);
    try {
      const updated = await tripsApi.complete(activeTrip.tripId, {
        actualDistance: actualDistance ? Number(actualDistance) : null,
        actualFuelConsumption: actualFuel ? Number(actualFuel) : null,
      });
      setActiveTrip(updated);
      setTrips((prev) => prev.map((t) => (t.tripId === updated.tripId ? updated : t)));
      setCompleteModalOpen(false);
      setActualDistance('');
      setActualFuel('');
      notify('Trip completed!', 'success');
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setActionBusy(false);
    }
  };

  const handleCancel = async () => {
    if (!activeTrip) return;
    setActionBusy(true);
    try {
      const updated = await tripsApi.cancel(activeTrip.tripId);
      setActiveTrip(updated);
      setTrips((prev) => prev.map((t) => (t.tripId === updated.tripId ? updated : t)));
      notify('Trip cancelled.', 'info');
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setActionBusy(false);
    }
  };

  const handleStopStatus = async (tripStopId: number, status: StopStatus) => {
    if (!activeTrip) return;
    try {
      await tripsApi.updateStopStatus(activeTrip.tripId, tripStopId, { status });
      await refreshTrip(activeTrip.tripId);
      notify(`Stop marked ${status}.`, 'success');
    } catch (err) {
      notify(formatError(err), 'error');
    }
  };

  const handlePassengerStatus = async (passengerId: number, travelStatus: PassengerTripStatus) => {
    if (!activeTrip) return;
    try {
      await tripsApi.updatePassengerStatus(activeTrip.tripId, passengerId, { travelStatus });
      await refreshTrip(activeTrip.tripId);
      notify(`Passenger marked ${travelStatus.replace('_', ' ')}.`, 'success');
    } catch (err) {
      notify(formatError(err), 'error');
    }
  };

  if (loading) return <Spinner label="Loading trips..." />;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Live Trips & Runner"
        subtitle="Start confirmed trips, check off stops in order, and record passenger pickups and drop-offs."
        actions={
          vehicles.length > 0 && (
            <select
              value={selectedVehicleId ?? ''}
              onChange={(e) => setSelectedVehicleId(Number(e.target.value))}
              className={`${inputClass} sm:w-56`}
            >
              {vehicles.map((v) => (
                <option key={v.vehicleId} value={v.vehicleId}>
                  {v.registrationNumber} ({v.vehicleType})
                </option>
              ))}
            </select>
          )
        }
      />

      {error && <ErrorBanner message={error} onRetry={loadVehicles} />}

      {loadingTrips ? (
        <Spinner label="Loading vehicle trips..." />
      ) : trips.length === 0 ? (
        <EmptyState
          icon={<Navigation className="w-6 h-6" />}
          title="No trips confirmed yet"
          description="Head to Routes & Planner to generate today's route plan and confirm a trip."
        />
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
          {/* Trips List */}
          <div className="lg:col-span-4 space-y-2.5 max-h-[700px] overflow-y-auto pr-1">
            {trips.map((t) => {
              const selected = activeTrip?.tripId === t.tripId;
              return (
                <button
                  key={t.tripId}
                  type="button"
                  onClick={() => setActiveTrip(t)}
                  className={`w-full text-left rounded-2xl border p-4 transition cursor-pointer ${
                    selected
                      ? 'border-amber-400 bg-amber-50/70 shadow-xs'
                      : 'border-slate-200 bg-white hover:border-slate-300'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-bold text-sm text-slate-900">
                      {t.tripDate} · {t.tripType}
                    </span>
                    <Badge tone={tripStatusTone(t.status)}>{t.status.replace('_', ' ')}</Badge>
                  </div>
                  <div className="text-xs text-slate-500 mt-1.5 flex items-center justify-between">
                    <span>Trip #{t.tripId}</span>
                    <span>
                      {t.stops.length} stops · {t.passengers.length} pax
                    </span>
                  </div>
                </button>
              );
            })}
          </div>

          {/* Active Trip Runner */}
          {activeTrip && (
            <div className="lg:col-span-8 space-y-5">
              <Card className="p-6 space-y-4">
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                  <div>
                    <div className="flex items-center gap-2 flex-wrap">
                      <h2 className="text-xl font-bold text-slate-900">
                        Trip #{activeTrip.tripId} — {activeTrip.tripDate}
                      </h2>
                      <Badge tone={activeTrip.tripType === 'MORNING' ? 'emerald' : 'indigo'}>
                        {activeTrip.tripType}
                      </Badge>
                      <Badge tone={tripStatusTone(activeTrip.status)}>
                        {activeTrip.status.replace('_', ' ')}
                      </Badge>
                    </div>
                    <p className="text-xs text-slate-500 mt-1">
                      Vehicle {activeTrip.vehicleRegistration} · Planned start{' '}
                      {formatTime(activeTrip.plannedStartTime)}
                      {activeTrip.actualStartTime
                        ? ` · Started ${formatDateTime(activeTrip.actualStartTime)}`
                        : ''}
                    </p>
                  </div>

                  <div className="flex items-center gap-2 flex-wrap">
                    {activeTrip.status === 'CONFIRMED' && (
                      <>
                        <button
                          type="button"
                          disabled={actionBusy}
                          onClick={handleStart}
                          className={primaryBtnClass}
                        >
                          <Play className="w-4 h-4" />
                          Start Trip
                        </button>
                        <button
                          type="button"
                          disabled={actionBusy}
                          onClick={handleCancel}
                          className={dangerBtnClass}
                        >
                          <XCircle className="w-4 h-4" />
                          Cancel
                        </button>
                      </>
                    )}
                    {activeTrip.status === 'IN_PROGRESS' && (
                      <>
                        <button
                          type="button"
                          disabled={actionBusy}
                          onClick={() => setCompleteModalOpen(true)}
                          className={primaryBtnClass}
                        >
                          <CheckCircle2 className="w-4 h-4" />
                          Complete Trip
                        </button>
                        <button
                          type="button"
                          disabled={actionBusy}
                          onClick={handleCancel}
                          className={dangerBtnClass}
                        >
                          Cancel
                        </button>
                      </>
                    )}
                  </div>
                </div>

                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
                  <div className="rounded-xl bg-slate-50 p-3">
                    <div className="text-slate-500">Est. Distance</div>
                    <div className="text-base font-bold text-slate-900 mt-0.5">
                      {activeTrip.estimatedDistance ?? '—'} km
                    </div>
                  </div>
                  <div className="rounded-xl bg-slate-50 p-3">
                    <div className="text-slate-500">Actual Distance</div>
                    <div className="text-base font-bold text-slate-900 mt-0.5">
                      {activeTrip.actualDistance ?? '—'} km
                    </div>
                  </div>
                  <div className="rounded-xl bg-slate-50 p-3">
                    <div className="text-slate-500">Est. Duration</div>
                    <div className="text-base font-bold text-slate-900 mt-0.5">
                      {activeTrip.estimatedDurationMinutes ?? '—'} min
                    </div>
                  </div>
                  <div className="rounded-xl bg-slate-50 p-3">
                    <div className="text-slate-500">Est. Fuel</div>
                    <div className="text-base font-bold text-slate-900 mt-0.5">
                      {activeTrip.estimatedFuelConsumption ?? '—'} L
                    </div>
                  </div>
                </div>
              </Card>

              {/* Stops Checklist */}
              <Card className="p-5 space-y-3">
                <div className="flex items-center gap-2 font-bold text-slate-900">
                  <MapPin className="w-4 h-4 text-amber-500" />
                  Stops ({activeTrip.stops.length})
                </div>
                <div className="space-y-2">
                  {activeTrip.stops.map((stop) => (
                    <div
                      key={stop.tripStopId}
                      className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 rounded-xl border border-slate-200 bg-slate-50/70 px-4 py-3"
                    >
                      <div className="flex items-center gap-3">
                        <span className="w-7 h-7 rounded-full bg-slate-900 text-white text-xs font-bold flex items-center justify-center shrink-0">
                          {stop.sequenceNumber}
                        </span>
                        <div>
                          <div className="font-semibold text-sm text-slate-900">
                            {stop.passengerName || stop.schoolName || stop.stopType}
                          </div>
                          <div className="text-xs text-slate-500">
                            {stop.stopType.replace('_', ' ')}
                            {stop.estimatedArrivalTime
                              ? ` · ETA ${stop.estimatedArrivalTime.slice(11, 16)}`
                              : ''}
                            {stop.actualArrivalTime
                              ? ` · Arrived ${stop.actualArrivalTime.slice(11, 16)}`
                              : ''}
                          </div>
                        </div>
                      </div>

                      <div className="flex items-center gap-1.5 flex-wrap">
                        {STOP_STATUSES.map((st) => (
                          <button
                            key={st}
                            type="button"
                            disabled={
                              activeTrip.status !== 'IN_PROGRESS' &&
                              activeTrip.status !== 'CONFIRMED'
                            }
                            onClick={() => handleStopStatus(stop.tripStopId, st)}
                            className={`rounded-lg px-2.5 py-1 text-xs font-semibold transition cursor-pointer disabled:opacity-50 ${
                              stop.status === st
                                ? 'bg-slate-900 text-white'
                                : 'bg-white border border-slate-200 text-slate-600 hover:border-amber-400'
                            }`}
                          >
                            {st}
                          </button>
                        ))}
                      </div>
                    </div>
                  ))}
                </div>
              </Card>

              {/* Passenger Boarding Checklist */}
              <Card className="p-5 space-y-3">
                <div className="flex items-center gap-2 font-bold text-slate-900">
                  <Users className="w-4 h-4 text-amber-500" />
                  Passengers ({activeTrip.passengers.length})
                </div>
                {activeTrip.passengers.length === 0 ? (
                  <p className="text-sm text-slate-500">No passengers on this trip.</p>
                ) : (
                  <div className="space-y-2">
                    {activeTrip.passengers.map((p) => (
                      <div
                        key={p.tripPassengerId}
                        className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 rounded-xl border border-slate-200 px-4 py-3"
                      >
                        <div>
                          <div className="font-semibold text-sm text-slate-900">
                            {p.passengerName}
                          </div>
                          <div className="text-xs text-slate-500">
                            {p.schoolName}
                            {p.pickupTime ? ` · Picked up ${p.pickupTime.slice(11, 16)}` : ''}
                            {p.dropoffTime ? ` · Dropped off ${p.dropoffTime.slice(11, 16)}` : ''}
                          </div>
                        </div>

                        <div className="flex items-center gap-1.5 flex-wrap">
                          {PAX_STATUSES.map((st) => (
                            <button
                              key={st}
                              type="button"
                              disabled={
                                activeTrip.status !== 'IN_PROGRESS' &&
                                activeTrip.status !== 'CONFIRMED'
                              }
                              onClick={() => handlePassengerStatus(p.passengerId, st)}
                              className={`rounded-lg px-2 py-1 text-[11px] font-semibold transition cursor-pointer disabled:opacity-50 ${
                                p.travelStatus === st
                                  ? 'bg-emerald-600 text-white'
                                  : 'bg-slate-50 border border-slate-200 text-slate-600 hover:border-emerald-400'
                              }`}
                            >
                              {st.replace('_', ' ')}
                            </button>
                          ))}
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </Card>
            </div>
          )}
        </div>
      )}

      {/* Complete Trip Modal */}
      {completeModalOpen && activeTrip && (
        <div
          className="fixed inset-0 z-50 bg-slate-950/50 backdrop-blur-xs flex items-center justify-center p-4"
          onClick={() => setCompleteModalOpen(false)}
        >
          <Card className="w-full max-w-md p-6 shadow-xl">
            <div
              className="flex items-center justify-between mb-4"
              onClick={(e) => e.stopPropagation()}
            >
              <h3 className="text-lg font-bold text-slate-900">
                Complete Trip #{activeTrip.tripId}
              </h3>
              <button
                type="button"
                onClick={() => setCompleteModalOpen(false)}
                className="p-1 rounded-lg text-slate-400 hover:bg-slate-100"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <form
              onSubmit={handleComplete}
              onClick={(e) => e.stopPropagation()}
              className="space-y-4"
            >
              <div>
                <label className={labelClass}>Actual Distance (km, optional)</label>
                <input
                  type="number"
                  step="0.1"
                  min="0"
                  value={actualDistance}
                  onChange={(e) => setActualDistance(e.target.value)}
                  placeholder={activeTrip.estimatedDistance ? String(activeTrip.estimatedDistance) : '18.5'}
                  className={inputClass}
                />
              </div>
              <div>
                <label className={labelClass}>Actual Fuel Used (L, optional)</label>
                <input
                  type="number"
                  step="0.1"
                  min="0"
                  value={actualFuel}
                  onChange={(e) => setActualFuel(e.target.value)}
                  placeholder="2.4"
                  className={inputClass}
                />
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setCompleteModalOpen(false)}
                  className={secondaryBtnClass}
                >
                  Cancel
                </button>
                <button type="submit" disabled={actionBusy} className={primaryBtnClass}>
                  {actionBusy ? 'Completing...' : 'Mark Completed'}
                </button>
              </div>
            </form>
          </Card>
        </div>
      )}
    </div>
  );
}
