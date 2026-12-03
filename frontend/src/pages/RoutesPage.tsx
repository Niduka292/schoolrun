import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Map as MapIcon,
  Plus,
  ArrowUp,
  ArrowDown,
  Trash2,
  Calculator,
  CheckCircle2,
  AlertTriangle,
  Route as RouteIcon,
  Home,
  LocateFixed,
} from 'lucide-react';
import { routesApi, tripsApi, vehiclesApi } from '../api/endpoints';
import type {
  RouteEstimateResponse,
  RoutePlanResponse,
  RouteResponse,
  RouteStopResponse,
  StopType,
  TripType,
  VehiclePassengerResponse,
  VehicleResponse,
  VehicleSchoolResponse,
} from '../types/api';
import {
  Badge,
  Card,
  EmptyState,
  ErrorBanner,
  PageHeader,
  Spinner,
  dangerBtnClass,
  formatError,
  inputClass,
  labelClass,
  primaryBtnClass,
  secondaryBtnClass,
  todayIso,
} from '../components/ui';
import { useToast } from '../context/ToastContext';
import { RoutePreviewMap } from '../components/RoutePreviewMap';

const STOP_TYPES: StopType[] = [
  'START',
  'PASSENGER_PICKUP',
  'PASSENGER_DROPOFF',
  'SCHOOL_PICKUP',
  'SCHOOL_DROPOFF',
  'END',
];

interface DraftStop {
  key: string;
  stopType: StopType;
  passengerId: number | null;
  schoolId: number | null;
  label: string;
  latitude: number | null;
  longitude: number | null;
}

export function RoutesPage() {
  const { notify } = useToast();
  const navigate = useNavigate();

  const [vehicles, setVehicles] = useState<VehicleResponse[]>([]);
  const [selectedVehicleId, setSelectedVehicleId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [tab, setTab] = useState<'planner' | 'templates'>('planner');

  // Vehicle context data
  const [routes, setRoutes] = useState<RouteResponse[]>([]);
  const [passengers, setPassengers] = useState<VehiclePassengerResponse[]>([]);
  const [schools, setSchools] = useState<VehicleSchoolResponse[]>([]);

  // Planner state
  const [planDate, setPlanDate] = useState(todayIso());
  const [planTripType, setPlanTripType] = useState<TripType>('MORNING');
  const [plannedStartTime, setPlannedStartTime] = useState('06:30');
  const [routePlan, setRoutePlan] = useState<RoutePlanResponse | null>(null);
  const [planStops, setPlanStops] = useState<DraftStop[]>([]);
  const [estimate, setEstimate] = useState<RouteEstimateResponse | null>(null);
  const [loadingPlan, setLoadingPlan] = useState(false);
  const [estimating, setEstimating] = useState(false);
  const [confirming, setConfirming] = useState(false);

  // Create template state
  const [newRouteName, setNewRouteName] = useState('');
  const [newRouteType, setNewRouteType] = useState<TripType>('MORNING');
  const [templateStops, setTemplateStops] = useState<DraftStop[]>([]);
  const [savingTemplate, setSavingTemplate] = useState(false);

  // Home / Start & End coordinates state (shared between Planner and Templates)
  const [homeLat, setHomeLat] = useState('');
  const [homeLng, setHomeLng] = useState('');
  const [locating, setLocating] = useState(false);

  const handleUseCurrentLocation = () => {
    if (!navigator.geolocation) {
      notify('Geolocation is not supported by your browser.', 'error');
      return;
    }
    setLocating(true);
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setHomeLat(pos.coords.latitude.toFixed(6));
        setHomeLng(pos.coords.longitude.toFixed(6));
        setLocating(false);
        notify('Current GPS coordinates filled in.', 'success');
      },
      () => {
        setLocating(false);
        notify('Could not read location. You can enter coordinates manually.', 'error');
      }
    );
  };

  const addJourneyBoundaryStop = (
    target: 'planner' | 'template',
    stopType: 'START' | 'END'
  ) => {
    const lat = homeLat.trim() ? Number(homeLat) : null;
    const lng = homeLng.trim() ? Number(homeLng) : null;
    const label =
      stopType === 'START'
        ? lat != null && lng != null
          ? `Journey Start (Home · ${lat.toFixed(4)}, ${lng.toFixed(4)})`
          : 'Journey Start (Home)'
        : lat != null && lng != null
        ? `Journey End (Home · ${lat.toFixed(4)}, ${lng.toFixed(4)})`
        : 'Journey End (Home)';

    const newStop: DraftStop = {
      key: `${Date.now()}-${stopType}-${Math.random()}`,
      stopType,
      passengerId: null,
      schoolId: null,
      label,
      latitude: lat,
      longitude: lng,
    };

    const updater = (prev: DraftStop[]) => {
      const filtered = prev.filter((s) => s.stopType !== stopType);
      return stopType === 'START' ? [newStop, ...filtered] : [...filtered, newStop];
    };

    if (target === 'planner') {
      setPlanStops((prev) => {
        const next = updater(prev);
        runEstimateForStops(next, planDate, plannedStartTime, true);
        return next;
      });
    } else {
      setTemplateStops(updater);
    }
    notify(
      stopType === 'START'
        ? 'Journey Start (Home) set as stop #1.'
        : 'Journey End (Home) added as final stop.',
      'success'
    );
  };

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

  const loadVehicleContext = useCallback(async (vid: number) => {
    try {
      const [rList, pList, sList] = await Promise.all([
        routesApi.listByVehicle(vid),
        vehiclesApi.getPassengers(vid),
        vehiclesApi.getSchools(vid),
      ]);
      setRoutes(rList);
      setPassengers(pList.filter((p) => p.status === 'ACTIVE'));
      setSchools(sList);
    } catch (err) {
      notify(formatError(err), 'error');
    }
  }, [notify]);

  useEffect(() => {
    if (selectedVehicleId != null) {
      loadVehicleContext(selectedVehicleId);
      const veh = vehicles.find((v) => v.vehicleId === selectedVehicleId);
      if (veh) {
        setHomeLat(veh.startLatitude != null ? String(veh.startLatitude) : '');
        setHomeLng(veh.startLongitude != null ? String(veh.startLongitude) : '');
      }
    }
  }, [selectedVehicleId, vehicles, loadVehicleContext]);

  const toDraftStops = (stops: RouteStopResponse[]): DraftStop[] =>
    stops.map((s, idx) => ({
      key: `${idx}-${s.stopType}-${s.passengerId || s.schoolId || 'pt'}`,
      stopType: s.stopType,
      passengerId: s.passengerId,
      schoolId: s.schoolId,
      label:
        s.stopType === 'START'
          ? 'Journey Start (Home)'
          : s.stopType === 'END'
          ? 'Journey End (Home)'
          : s.label || s.passengerName || s.schoolName || s.stopType,
      latitude: s.latitude,
      longitude: s.longitude,
    }));

  const runEstimateForStops = useCallback(
    async (stopsToEstimate: DraftStop[], dateVal: string, startTimeVal: string, silent = false) => {
      if (stopsToEstimate.length === 0) {
        setEstimate(null);
        return;
      }
      setEstimating(true);
      try {
        const res = await routesApi.estimate({
          tripDate: dateVal,
          plannedStartTime: startTimeVal ? `${startTimeVal}:00` : null,
          stops: stopsToEstimate.map((s, idx) => ({
            sequenceNumber: idx + 1,
            stopType: s.stopType,
            passengerId: s.passengerId,
            schoolId: s.schoolId,
            label: s.label,
            latitude: s.latitude,
            longitude: s.longitude,
          })),
        });
        setEstimate(res);
        if (!silent) {
          notify('Shortest road route preview updated.', 'info');
        }
      } catch (err) {
        if (!silent) {
          notify(formatError(err), 'error');
        }
      } finally {
        setEstimating(false);
      }
    },
    [notify]
  );

  const handleBuildPlan = async () => {
    if (!selectedVehicleId) return;
    setLoadingPlan(true);
    setEstimate(null);
    try {
      const plan = await routesApi.getPlan(selectedVehicleId, planDate, planTripType);
      setRoutePlan(plan);
      const drafts = toDraftStops(plan.proposedStops);
      setPlanStops(drafts);
      if (drafts.length > 0) {
        runEstimateForStops(drafts, planDate, plannedStartTime, true);
      }
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setLoadingPlan(false);
    }
  };

  useEffect(() => {
    if (selectedVehicleId != null && tab === 'planner') {
      handleBuildPlan();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedVehicleId, planDate, planTripType]);

  const moveStop = (
    list: DraftStop[],
    setList: React.Dispatch<React.SetStateAction<DraftStop[]>>,
    index: number,
    dir: -1 | 1
  ) => {
    const target = index + dir;
    if (target < 0 || target >= list.length) return;
    const copy = [...list];
    const [item] = copy.splice(index, 1);
    copy.splice(target, 0, item);
    setList(copy);
  };

  const handleEstimate = async () => {
    await runEstimateForStops(planStops, planDate, plannedStartTime, false);
  };

  const handleConfirmTrip = async () => {
    if (!selectedVehicleId || planStops.length === 0) return;
    setConfirming(true);
    try {
      const trip = await tripsApi.confirm(selectedVehicleId, {
        tripDate: planDate,
        tripType: planTripType,
        plannedStartTime: plannedStartTime ? `${plannedStartTime}:00` : null,
        stops: planStops.map((s, idx) => ({
          sequenceNumber: idx + 1,
          stopType: s.stopType,
          passengerId: s.passengerId,
          schoolId: s.schoolId,
          latitude: s.latitude,
          longitude: s.longitude,
        })),
      });
      notify(`Trip #${trip.tripId} confirmed!`, 'success');
      navigate('/trips');
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setConfirming(false);
    }
  };

  const addTemplateStop = (stopType: StopType, passengerId?: number, schoolId?: number) => {
    let label: string = stopType;
    let latitude: number | null = null;
    let longitude: number | null = null;
    if (passengerId) {
      const p = passengers.find((x) => x.passengerId === passengerId);
      if (p) {
        label = `${p.passengerName} (${p.pickupAddress})`;
        latitude = p.pickupLatitude;
        longitude = p.pickupLongitude;
      }
    } else if (schoolId) {
      const s = schools.find((x) => x.schoolId === schoolId);
      if (s) label = s.schoolName;
    }
    setTemplateStops((prev) => [
      ...prev,
      {
        key: `${Date.now()}-${Math.random()}`,
        stopType,
        passengerId: passengerId ?? null,
        schoolId: schoolId ?? null,
        label,
        latitude,
        longitude,
      },
    ]);
  };

  const handleCreateTemplate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedVehicleId || templateStops.length === 0) return;
    setSavingTemplate(true);
    try {
      await routesApi.create(selectedVehicleId, {
        routeName: newRouteName,
        tripType: newRouteType,
        stops: templateStops.map((s, idx) => ({
          sequenceNumber: idx + 1,
          stopType: s.stopType,
          passengerId: s.passengerId,
          schoolId: s.schoolId,
          latitude: s.latitude,
          longitude: s.longitude,
        })),
      });
      setNewRouteName('');
      setTemplateStops([]);
      notify('Route template saved.', 'success');
      await loadVehicleContext(selectedVehicleId);
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setSavingTemplate(false);
    }
  };

  const handleDeactivateRoute = async (routeId: number) => {
    if (!selectedVehicleId) return;
    try {
      await routesApi.deactivate(selectedVehicleId, routeId);
      notify('Route deactivated.', 'info');
      await loadVehicleContext(selectedVehicleId);
    } catch (err) {
      notify(formatError(err), 'error');
    }
  };

  if (loading) return <Spinner label="Loading route planner..." />;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Routes & Daily Planner"
        subtitle="Build daily pickup plans from passenger attendance, estimate ETAs, and confirm trips."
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

      {vehicles.length === 0 ? (
        <EmptyState
          icon={<MapIcon className="w-6 h-6" />}
          title="No vehicles available"
          description="Register a vehicle in the Fleet workspace before planning routes."
        />
      ) : (
        <>
          <div className="flex gap-2 border-b border-slate-200 pb-2">
            <button
              type="button"
              onClick={() => setTab('planner')}
              className={`rounded-xl px-4 py-2 text-sm font-semibold transition cursor-pointer ${
                tab === 'planner' ? 'bg-slate-900 text-white' : 'text-slate-600 hover:bg-slate-100'
              }`}
            >
              Daily Route Planner
            </button>
            <button
              type="button"
              onClick={() => setTab('templates')}
              className={`rounded-xl px-4 py-2 text-sm font-semibold transition cursor-pointer ${
                tab === 'templates' ? 'bg-slate-900 text-white' : 'text-slate-600 hover:bg-slate-100'
              }`}
            >
              Saved Templates ({routes.length})
            </button>
          </div>

          {tab === 'planner' ? (
            <div className="space-y-5">
              <Card className="p-5">
                <div className="grid grid-cols-1 sm:grid-cols-4 gap-4 items-end">
                  <div>
                    <label className={labelClass}>Trip Date</label>
                    <input
                      type="date"
                      value={planDate}
                      onChange={(e) => setPlanDate(e.target.value)}
                      className={inputClass}
                    />
                  </div>
                  <div>
                    <label className={labelClass}>Trip Type</label>
                    <select
                      value={planTripType}
                      onChange={(e) => setPlanTripType(e.target.value as TripType)}
                      className={inputClass}
                    >
                      <option value="MORNING">MORNING</option>
                      <option value="AFTERNOON">AFTERNOON</option>
                    </select>
                  </div>
                  <div>
                    <label className={labelClass}>Planned Start Time</label>
                    <input
                      type="time"
                      value={plannedStartTime}
                      onChange={(e) => setPlannedStartTime(e.target.value)}
                      className={inputClass}
                    />
                  </div>
                  <button
                    type="button"
                    onClick={handleBuildPlan}
                    disabled={loadingPlan}
                    className={secondaryBtnClass}
                  >
                    {loadingPlan ? 'Refreshing...' : 'Refresh Plan'}
                  </button>
                </div>
              </Card>

              {loadingPlan ? (
                <Spinner label="Building daily route plan..." />
              ) : routePlan ? (
                <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
                  <div className="lg:col-span-8 space-y-4">
                    {/* Interactive Road Route Preview Map */}
                    <Card className="p-4 space-y-3">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div>
                          <h3 className="font-bold text-slate-900 text-sm flex items-center gap-2">
                            <MapIcon className="w-4 h-4 text-amber-500" />
                            Shortest Road Route Preview
                          </h3>
                          <p className="text-xs text-slate-500">
                            Review the calculated road path and numbered stops before confirming this trip
                          </p>
                        </div>
                        <div className="flex items-center gap-2 text-[11px] font-medium text-slate-600 flex-wrap">
                          <span className="inline-flex items-center gap-1">
                            <span className="w-2.5 h-2.5 rounded-full bg-amber-500" /> Home
                          </span>
                          <span className="inline-flex items-center gap-1">
                            <span className="w-2.5 h-2.5 rounded-full bg-emerald-500" /> Student
                          </span>
                          <span className="inline-flex items-center gap-1">
                            <span className="w-2.5 h-2.5 rounded-full bg-indigo-600" /> School
                          </span>
                          <span className="inline-flex items-center gap-1">
                            <span className="w-3.5 h-1 rounded-full bg-blue-600" /> Shortest Road
                          </span>
                        </div>
                      </div>

                      <RoutePreviewMap
                        legs={
                          estimate?.legs ??
                          planStops.map((s, idx) => ({
                            sequenceNumber: idx + 1,
                            stopType: s.stopType,
                            passengerId: s.passengerId,
                            schoolId: s.schoolId,
                            label: s.label,
                            latitude: s.latitude,
                            longitude: s.longitude,
                            distanceFromPreviousKm: null,
                            durationFromPreviousMinutes: null,
                            estimatedArrivalTime: null,
                          }))
                        }
                        routeGeometry={estimate?.routeGeometry}
                        height="360px"
                      />
                    </Card>

                    {(estimate ? estimate.warnings : routePlan.warnings).length > 0 && (
                      <div className="rounded-xl border border-amber-200 bg-amber-50 p-4 space-y-1">
                        {(estimate ? estimate.warnings : routePlan.warnings).map((w, i) => (
                          <div key={i} className="flex items-start gap-2 text-xs text-amber-900">
                            <AlertTriangle className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
                            <span>{w}</span>
                          </div>
                        ))}
                      </div>
                    )}

                    <Card className="p-5 space-y-4">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div>
                          <h3 className="font-bold text-slate-900">
                            Proposed Stops ({planStops.length})
                          </h3>
                          <p className="text-xs text-slate-500">
                            {routePlan.eligiblePassengerCount} eligible passenger(s) ·{' '}
                            {routePlan.defaultRouteName
                              ? `Based on "${routePlan.defaultRouteName}"`
                              : 'Auto-generated from active passengers'}
                          </p>
                        </div>
                        {routePlan.confirmedTripExists && (
                          <Badge tone="emerald">
                            Trip #{routePlan.existingTripId} already confirmed
                          </Badge>
                        )}
                      </div>

                      {/* Add Home / Start & End point bar */}
                      <div className="rounded-xl border border-amber-200/80 bg-amber-50/50 p-3.5 space-y-2.5">
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <div className="flex items-center gap-1.5 text-xs font-semibold text-amber-900">
                            <Home className="w-3.5 h-3.5 text-amber-600" />
                            Journey Start / End (Driver Home or Depot)
                          </div>
                          <button
                            type="button"
                            onClick={handleUseCurrentLocation}
                            disabled={locating}
                            className="inline-flex items-center gap-1 text-xs font-semibold text-amber-700 hover:text-amber-900 cursor-pointer"
                          >
                            <LocateFixed className="w-3.5 h-3.5" />
                            {locating ? 'Locating...' : 'Use Current GPS'}
                          </button>
                        </div>
                        <div className="grid grid-cols-1 sm:grid-cols-12 gap-2 items-center">
                          <input
                            type="number"
                            step="any"
                            value={homeLat}
                            onChange={(e) => setHomeLat(e.target.value)}
                            placeholder="Home Latitude (e.g. 6.9125)"
                            className={`${inputClass} sm:col-span-4 py-2 text-xs`}
                          />
                          <input
                            type="number"
                            step="any"
                            value={homeLng}
                            onChange={(e) => setHomeLng(e.target.value)}
                            placeholder="Home Longitude (e.g. 79.8562)"
                            className={`${inputClass} sm:col-span-4 py-2 text-xs`}
                          />
                          <div className="sm:col-span-4 flex gap-1.5">
                            <button
                              type="button"
                              onClick={() => addJourneyBoundaryStop('planner', 'START')}
                              className="flex-1 rounded-xl bg-amber-500 px-2.5 py-2 text-xs font-semibold text-slate-950 hover:bg-amber-400 transition cursor-pointer"
                            >
                              + Start (Home)
                            </button>
                            <button
                              type="button"
                              onClick={() => addJourneyBoundaryStop('planner', 'END')}
                              className="flex-1 rounded-xl border border-slate-300 bg-white px-2.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition cursor-pointer"
                            >
                              + End
                            </button>
                          </div>
                        </div>
                      </div>

                      {planStops.length === 0 ? (
                        <p className="text-sm text-slate-500 py-8 text-center">
                          No stops generated for this date/shift. Ensure passengers are assigned and marked as travelling.
                        </p>
                      ) : (
                        <div className="space-y-2">
                          {planStops.map((stop, idx) => {
                            const leg = estimate?.legs[idx];
                            return (
                              <div
                                key={stop.key}
                                className="flex items-center justify-between gap-3 rounded-xl border border-slate-200 bg-slate-50/70 px-4 py-3"
                              >
                                <div className="flex items-center gap-3 min-w-0">
                                  <span className="w-7 h-7 rounded-full bg-slate-900 text-white text-xs font-bold flex items-center justify-center shrink-0">
                                    {idx + 1}
                                  </span>
                                  <div className="min-w-0">
                                    <div className="font-semibold text-sm text-slate-900 truncate">
                                      {stop.label}
                                    </div>
                                    <div className="flex items-center gap-2 text-xs text-slate-500 flex-wrap mt-0.5">
                                      <Badge tone="sky">{stop.stopType.replace('_', ' ')}</Badge>
                                      {leg && leg.distanceFromPreviousKm != null && (
                                        <span>
                                          +{leg.distanceFromPreviousKm} km · {leg.durationFromPreviousMinutes} min
                                        </span>
                                      )}
                                      {leg && leg.estimatedArrivalTime && (
                                        <span className="font-semibold text-slate-700">
                                          ETA {leg.estimatedArrivalTime.slice(11, 16)}
                                        </span>
                                      )}
                                    </div>
                                  </div>
                                </div>

                                <div className="flex items-center gap-1 shrink-0">
                                  <button
                                    type="button"
                                    onClick={() => moveStop(planStops, setPlanStops, idx, -1)}
                                    disabled={idx === 0}
                                    className="p-1.5 rounded-lg hover:bg-slate-200 disabled:opacity-30 cursor-pointer"
                                    title="Move up"
                                  >
                                    <ArrowUp className="w-4 h-4" />
                                  </button>
                                  <button
                                    type="button"
                                    onClick={() => moveStop(planStops, setPlanStops, idx, 1)}
                                    disabled={idx === planStops.length - 1}
                                    className="p-1.5 rounded-lg hover:bg-slate-200 disabled:opacity-30 cursor-pointer"
                                    title="Move down"
                                  >
                                    <ArrowDown className="w-4 h-4" />
                                  </button>
                                  <button
                                    type="button"
                                    onClick={() =>
                                      setPlanStops((prev) => prev.filter((_, i) => i !== idx))
                                    }
                                    className="p-1.5 rounded-lg text-rose-600 hover:bg-rose-50 cursor-pointer"
                                    title="Remove stop"
                                  >
                                    <Trash2 className="w-4 h-4" />
                                  </button>
                                </div>
                              </div>
                            );
                          })}
                        </div>
                      )}
                    </Card>
                  </div>

                  {/* Action & Estimate Sidebar */}
                  <div className="lg:col-span-4 space-y-4">
                    <Card className="p-5 space-y-4">
                      <h3 className="font-bold text-slate-900">Trip Summary & Actions</h3>
                      <div className="grid grid-cols-2 gap-3">
                        <div className="rounded-xl bg-slate-50 p-3">
                          <div className="text-xs text-slate-500">Est. Distance</div>
                          <div className="text-lg font-bold text-slate-900">
                            {estimate?.totalDistanceKm ?? routePlan.estimatedDistanceKm ?? '—'} km
                          </div>
                        </div>
                        <div className="rounded-xl bg-slate-50 p-3">
                          <div className="text-xs text-slate-500">Est. Duration</div>
                          <div className="text-lg font-bold text-slate-900">
                            {estimate?.totalDurationMinutes ?? routePlan.estimatedDurationMinutes ?? '—'} min
                          </div>
                        </div>
                      </div>

                      {estimate?.disclaimer && (
                        <p className="text-[11px] text-slate-500 leading-relaxed">
                          {estimate.disclaimer}
                        </p>
                      )}

                      <div className="space-y-2.5 pt-1">
                        <button
                          type="button"
                          onClick={handleEstimate}
                          disabled={estimating || planStops.length === 0}
                          className={`${secondaryBtnClass} w-full`}
                        >
                          <Calculator className="w-4 h-4" />
                          {estimating ? 'Calculating...' : 'Recalculate ETA & Distance'}
                        </button>
                        <button
                          type="button"
                          onClick={handleConfirmTrip}
                          disabled={confirming || planStops.length === 0 || routePlan.confirmedTripExists}
                          className={`${primaryBtnClass} w-full`}
                        >
                          <CheckCircle2 className="w-4 h-4" />
                          {confirming
                            ? 'Confirming...'
                            : routePlan.confirmedTripExists
                            ? 'Trip Already Confirmed'
                            : 'Confirm Trip'}
                        </button>
                      </div>
                    </Card>
                  </div>
                </div>
              ) : null}
            </div>
          ) : (
            <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
              {/* Saved Routes List */}
              <div className="lg:col-span-6 space-y-3">
                <h3 className="text-sm font-bold uppercase tracking-wider text-slate-500">
                  Existing Templates
                </h3>
                {routes.length === 0 ? (
                  <EmptyState
                    icon={<RouteIcon className="w-5 h-5" />}
                    title="No route templates yet"
                    description="Create a default morning or afternoon route template to speed up daily planning."
                  />
                ) : (
                  routes.map((r) => (
                    <Card key={r.routeId} className="p-5 space-y-3">
                      <div className="flex items-start justify-between gap-2">
                        <div>
                          <div className="flex items-center gap-2">
                            <h4 className="font-bold text-slate-900">{r.routeName}</h4>
                            <Badge tone={r.tripType === 'MORNING' ? 'emerald' : 'indigo'}>
                              {r.tripType}
                            </Badge>
                          </div>
                          <p className="text-xs text-slate-500 mt-0.5">
                            {r.stops.length} stops
                            {r.estimatedDistance != null ? ` · ${r.estimatedDistance} km` : ''}
                            {r.estimatedDurationMinutes != null
                              ? ` · ${r.estimatedDurationMinutes} min`
                              : ''}
                          </p>
                        </div>
                        <button
                          type="button"
                          onClick={() => handleDeactivateRoute(r.routeId)}
                          className={dangerBtnClass}
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>

                      <ol className="space-y-1 text-xs text-slate-600 pl-1">
                        {r.stops.map((s) => (
                          <li key={s.routeStopId ?? s.sequenceNumber} className="flex items-center gap-2">
                            <span className="font-mono text-slate-400">{s.sequenceNumber}.</span>
                            <span className="font-medium text-slate-800">{s.label}</span>
                            <span className="text-[11px] text-slate-400">({s.stopType})</span>
                          </li>
                        ))}
                      </ol>
                    </Card>
                  ))
                )}
              </div>

              {/* Create New Route Template */}
              <div className="lg:col-span-6">
                <Card className="p-6 space-y-4">
                  <h3 className="font-bold text-slate-900">Create Route Template</h3>
                  <form onSubmit={handleCreateTemplate} className="space-y-4">
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      <div>
                        <label className={labelClass}>Route Name</label>
                        <input
                          required
                          value={newRouteName}
                          onChange={(e) => setNewRouteName(e.target.value)}
                          placeholder="Colombo 07 Morning Loop"
                          className={inputClass}
                        />
                      </div>
                      <div>
                        <label className={labelClass}>Trip Type</label>
                        <select
                          value={newRouteType}
                          onChange={(e) => setNewRouteType(e.target.value as TripType)}
                          className={inputClass}
                        >
                          <option value="MORNING">MORNING</option>
                          <option value="AFTERNOON">AFTERNOON</option>
                        </select>
                      </div>
                    </div>

                    <div className="space-y-3 rounded-xl bg-slate-50 p-3.5">
                      <div className="space-y-2 pb-2.5 border-b border-slate-200">
                        <div className="flex items-center justify-between">
                          <span className="flex items-center gap-1.5 text-xs font-semibold text-slate-700">
                            <Home className="w-3.5 h-3.5 text-amber-600" />
                            Journey Start / End (Home)
                          </span>
                          <button
                            type="button"
                            onClick={handleUseCurrentLocation}
                            disabled={locating}
                            className="inline-flex items-center gap-1 text-xs font-semibold text-amber-600 hover:text-amber-700 cursor-pointer"
                          >
                            <LocateFixed className="w-3.5 h-3.5" />
                            {locating ? 'Locating...' : 'Use GPS'}
                          </button>
                        </div>
                        <div className="grid grid-cols-2 gap-2">
                          <input
                            type="number"
                            step="any"
                            value={homeLat}
                            onChange={(e) => setHomeLat(e.target.value)}
                            placeholder="Latitude (e.g. 6.9125)"
                            className={`${inputClass} py-1.5 text-xs`}
                          />
                          <input
                            type="number"
                            step="any"
                            value={homeLng}
                            onChange={(e) => setHomeLng(e.target.value)}
                            placeholder="Longitude (e.g. 79.8562)"
                            className={`${inputClass} py-1.5 text-xs`}
                          />
                        </div>
                        <div className="flex gap-2">
                          <button
                            type="button"
                            onClick={() => addJourneyBoundaryStop('template', 'START')}
                            className="flex-1 rounded-lg bg-amber-500 px-2.5 py-1.5 text-xs font-semibold text-slate-950 hover:bg-amber-400 cursor-pointer"
                          >
                            + Set Start (Home)
                          </button>
                          <button
                            type="button"
                            onClick={() => addJourneyBoundaryStop('template', 'END')}
                            className="flex-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100 cursor-pointer"
                          >
                            + Set End (Home)
                          </button>
                        </div>
                      </div>

                      <div className="text-xs font-semibold text-slate-600">Quick-Add Passengers & Schools</div>
                      <div className="flex flex-wrap gap-1.5">
                        {passengers.map((p) => (
                          <button
                            key={p.passengerId}
                            type="button"
                            onClick={() =>
                              addTemplateStop(
                                newRouteType === 'MORNING'
                                  ? 'PASSENGER_PICKUP'
                                  : 'PASSENGER_DROPOFF',
                                p.passengerId
                              )
                            }
                            className="rounded-lg border border-slate-200 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:border-amber-400 cursor-pointer"
                          >
                            + {p.passengerName}
                          </button>
                        ))}
                        {schools.map((s) => (
                          <button
                            key={s.schoolId}
                            type="button"
                            onClick={() =>
                              addTemplateStop(
                                newRouteType === 'MORNING' ? 'SCHOOL_DROPOFF' : 'SCHOOL_PICKUP',
                                undefined,
                                s.schoolId
                              )
                            }
                            className="rounded-lg border border-indigo-200 bg-indigo-50 px-2.5 py-1 text-xs font-medium text-indigo-700 hover:border-indigo-400 cursor-pointer"
                          >
                            + School: {s.schoolName}
                          </button>
                        ))}
                      </div>
                      {passengers.length === 0 && schools.length === 0 && (
                        <p className="text-xs text-slate-400">
                          Assign passengers and schools to this vehicle first.
                        </p>
                      )}
                    </div>

                    {templateStops.length > 0 && (
                      <div className="space-y-1.5">
                        {templateStops.map((s, idx) => (
                          <div
                            key={s.key}
                            className="flex items-center justify-between gap-2 rounded-xl border border-slate-200 px-3 py-2 text-xs"
                          >
                            <div className="flex items-center gap-2 min-w-0">
                              <span className="font-bold text-slate-500">{idx + 1}.</span>
                              <span className="truncate font-medium text-slate-800">{s.label}</span>
                              <select
                                value={s.stopType}
                                onChange={(e) =>
                                  setTemplateStops((prev) =>
                                    prev.map((x, i) =>
                                      i === idx ? { ...x, stopType: e.target.value as StopType } : x
                                    )
                                  )
                                }
                                className="rounded-md border border-slate-200 px-1.5 py-0.5 text-[11px]"
                              >
                                {STOP_TYPES.map((st) => (
                                  <option key={st} value={st}>
                                    {st}
                                  </option>
                                ))}
                              </select>
                            </div>
                            <div className="flex items-center gap-1">
                              <button
                                type="button"
                                onClick={() => moveStop(templateStops, setTemplateStops, idx, -1)}
                                className="p-1 hover:bg-slate-100 rounded"
                              >
                                <ArrowUp className="w-3.5 h-3.5" />
                              </button>
                              <button
                                type="button"
                                onClick={() => moveStop(templateStops, setTemplateStops, idx, 1)}
                                className="p-1 hover:bg-slate-100 rounded"
                              >
                                <ArrowDown className="w-3.5 h-3.5" />
                              </button>
                              <button
                                type="button"
                                onClick={() =>
                                  setTemplateStops((prev) => prev.filter((_, i) => i !== idx))
                                }
                                className="p-1 text-rose-600 hover:bg-rose-50 rounded"
                              >
                                <Trash2 className="w-3.5 h-3.5" />
                              </button>
                            </div>
                          </div>
                        ))}
                      </div>
                    )}

                    <button
                      type="submit"
                      disabled={savingTemplate || templateStops.length === 0}
                      className={`${primaryBtnClass} w-full`}
                    >
                      <Plus className="w-4 h-4" />
                      {savingTemplate ? 'Saving...' : 'Save Route Template'}
                    </button>
                  </form>
                </Card>
              </div>
            </div>
          )}
        </>
      )}
    </div>
  );
}
