import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Search,
  MapPin,
  Clock,
  Bus,
  Phone,
  Users,
  ShieldCheck,
  ChevronRight,
  X,
} from 'lucide-react';
import { schoolsApi, vehiclesApi } from '../api/endpoints';
import type {
  PagedVehicleDiscoveryResponse,
  SchoolResponse,
  VehiclePublicResponse,
} from '../types/api';
import {
  Badge,
  Card,
  EmptyState,
  ErrorBanner,
  Spinner,
  formatError,
  formatTime,
  inputClass,
  primaryBtnClass,
  secondaryBtnClass,
} from '../components/ui';
import { useAuth } from '../context/AuthContext';

export function DiscoveryPage() {
  const { isAuthenticated } = useAuth();
  const [searchTerm, setSearchTerm] = useState('');
  const [schools, setSchools] = useState<SchoolResponse[]>([]);
  const [loadingSchools, setLoadingSchools] = useState(true);
  const [schoolError, setSchoolError] = useState<string | null>(null);

  const [selectedSchool, setSelectedSchool] = useState<SchoolResponse | null>(null);
  const [vehiclePage, setVehiclePage] = useState<PagedVehicleDiscoveryResponse | null>(null);
  const [loadingVehicles, setLoadingVehicles] = useState(false);
  const [vehicleError, setVehicleError] = useState<string | null>(null);
  const [pageIdx, setPageIdx] = useState(0);

  const [inspectedVehicle, setInspectedVehicle] = useState<VehiclePublicResponse | null>(null);

  const fetchSchools = async (q?: string) => {
    setLoadingSchools(true);
    setSchoolError(null);
    try {
      const list = await schoolsApi.search(q);
      setSchools(list);
      if (list.length > 0 && !selectedSchool) {
        setSelectedSchool(list[0]);
      }
    } catch (err) {
      setSchoolError(formatError(err));
    } finally {
      setLoadingSchools(false);
    }
  };

  useEffect(() => {
    fetchSchools();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    if (!selectedSchool) {
      setVehiclePage(null);
      return;
    }
    let cancelled = false;
    setLoadingVehicles(true);
    setVehicleError(null);
    vehiclesApi
      .discoverBySchool(selectedSchool.schoolId, pageIdx, 12)
      .then((res) => {
        if (!cancelled) setVehiclePage(res);
      })
      .catch((err) => {
        if (!cancelled) setVehicleError(formatError(err));
      })
      .finally(() => {
        if (!cancelled) setLoadingVehicles(false);
      });
    return () => {
      cancelled = true;
    };
  }, [selectedSchool, pageIdx]);

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    fetchSchools(searchTerm);
  };

  const openVehicleDetail = async (v: VehiclePublicResponse) => {
    setInspectedVehicle(v);
    try {
      const fresh = await vehiclesApi.getPublicById(v.vehicleId);
      setInspectedVehicle(fresh);
    } catch {
      // Keep card snapshot
    }
  };

  return (
    <div className="space-y-8">
      {/* Hero Banner */}
      <div className="relative overflow-hidden rounded-3xl bg-slate-900 px-6 py-8 sm:px-10 sm:py-10 text-white shadow-sm">
        <div className="absolute -right-16 -top-16 w-72 h-72 rounded-full bg-amber-500/15 blur-3xl pointer-events-none" />
        <div className="relative max-w-2xl space-y-4">
          <div className="inline-flex items-center gap-2 rounded-full bg-amber-500/15 border border-amber-400/30 px-3 py-1 text-xs font-semibold text-amber-300">
            <ShieldCheck className="w-3.5 h-3.5" />
            Privacy-Safe Public Discovery
          </div>
          <h1 className="text-3xl sm:text-4xl font-extrabold tracking-tight leading-tight">
            Find trusted school vans serving your school
          </h1>
          <p className="text-slate-300 text-sm sm:text-base leading-relaxed">
            Browse verified vehicles, check real-time seat availability, and contact van owners directly.
            Exact passenger lists and pickup coordinates stay private.
          </p>

          <form onSubmit={handleSearchSubmit} className="flex flex-col sm:flex-row gap-2.5 pt-2">
            <div className="relative flex-1">
              <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
              <input
                type="text"
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                placeholder="Search schools by name or address..."
                className="w-full rounded-xl bg-white/10 border border-slate-700 pl-10 pr-4 py-2.5 text-sm text-white placeholder:text-slate-400 focus:border-amber-400 focus:outline-none focus:ring-2 focus:ring-amber-400/20"
              />
            </div>
            <button type="submit" className={primaryBtnClass}>
              Search Schools
            </button>
            {!isAuthenticated && (
              <Link
                to="/auth"
                className="inline-flex items-center justify-center rounded-xl border border-slate-700 bg-slate-800 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-700 transition"
              >
                Sign In
              </Link>
            )}
          </form>
        </div>
      </div>

      {schoolError && <ErrorBanner message={schoolError} onRetry={() => fetchSchools(searchTerm)} />}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* School List */}
        <div className="lg:col-span-4 space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-bold uppercase tracking-wider text-slate-500">
              Schools ({schools.length})
            </h2>
            {searchTerm && (
              <button
                type="button"
                onClick={() => {
                  setSearchTerm('');
                  fetchSchools('');
                }}
                className="text-xs font-medium text-amber-600 hover:text-amber-700"
              >
                Clear
              </button>
            )}
          </div>

          {loadingSchools ? (
            <Spinner label="Loading schools..." />
          ) : schools.length === 0 ? (
            <EmptyState
              icon={<MapPin className="w-5 h-5" />}
              title="No schools found"
              description="Try another search term, or sign in as an Admin to add schools."
            />
          ) : (
            <div className="space-y-2 max-h-[600px] overflow-y-auto pr-1">
              {schools.map((school) => {
                const active = selectedSchool?.schoolId === school.schoolId;
                return (
                  <button
                    key={school.schoolId}
                    type="button"
                    onClick={() => {
                      setSelectedSchool(school);
                      setPageIdx(0);
                    }}
                    className={`w-full text-left rounded-2xl border p-4 transition cursor-pointer ${
                      active
                        ? 'border-amber-400 bg-amber-50/70 shadow-xs'
                        : 'border-slate-200 bg-white hover:border-slate-300'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div className="font-semibold text-slate-900 text-sm">{school.name}</div>
                      <ChevronRight
                        className={`w-4 h-4 shrink-0 mt-0.5 ${
                          active ? 'text-amber-600' : 'text-slate-300'
                        }`}
                      />
                    </div>
                    <div className="flex items-start gap-1.5 text-xs text-slate-500 mt-1">
                      <MapPin className="w-3.5 h-3.5 shrink-0 mt-0.5 text-slate-400" />
                      <span>{school.address}</span>
                    </div>
                    {(school.defaultStartTime || school.defaultEndTime) && (
                      <div className="flex items-center gap-1.5 text-xs text-slate-500 mt-2">
                        <Clock className="w-3.5 h-3.5 text-slate-400" />
                        <span>
                          {formatTime(school.defaultStartTime)} – {formatTime(school.defaultEndTime)}
                        </span>
                      </div>
                    )}
                  </button>
                );
              })}
            </div>
          )}
        </div>

        {/* Vehicles for Selected School */}
        <div className="lg:col-span-8 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h2 className="text-lg font-bold text-slate-900">
                {selectedSchool ? `Vehicles serving ${selectedSchool.name}` : 'Select a school'}
              </h2>
              {vehiclePage && (
                <p className="text-xs text-slate-500 mt-0.5">
                  Showing {vehiclePage.content.length} of {vehiclePage.totalElements} vehicles
                </p>
              )}
            </div>
          </div>

          {vehicleError && <ErrorBanner message={vehicleError} />}

          {!selectedSchool ? (
            <EmptyState
              icon={<Bus className="w-5 h-5" />}
              title="Pick a school to browse vans"
              description="Choose a school from the list to view available transport vehicles and seat capacity."
            />
          ) : loadingVehicles ? (
            <Spinner label="Finding vehicles..." />
          ) : !vehiclePage || vehiclePage.content.length === 0 ? (
            <EmptyState
              icon={<Bus className="w-5 h-5" />}
              title="No vehicles listed for this school yet"
              description="Van owners can register and assign their vehicles to this school from the Fleet workspace."
            />
          ) : (
            <>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                {vehiclePage.content.map((v) => (
                  <Card key={v.vehicleId} className="p-5 flex flex-col justify-between hover:border-amber-300 transition">
                    <div>
                      <div className="flex items-start justify-between gap-2">
                        <div>
                          <div className="text-xs font-semibold uppercase tracking-wider text-amber-600">
                            {v.vehicleType}
                          </div>
                          <h3 className="text-lg font-bold text-slate-900 mt-0.5">
                            {v.registrationNumber}
                          </h3>
                          <p className="text-xs text-slate-500">
                            {[v.make, v.model, v.year].filter(Boolean).join(' ') || 'School Transport Vehicle'}
                          </p>
                        </div>
                        <Badge tone={v.availableSeats > 0 ? 'emerald' : 'rose'}>
                          {v.availableSeats > 0 ? `${v.availableSeats} seats left` : 'Full'}
                        </Badge>
                      </div>

                      <div className="grid grid-cols-2 gap-2 mt-4 rounded-xl bg-slate-50 p-3 text-xs">
                        <div>
                          <div className="text-slate-400">Capacity</div>
                          <div className="font-semibold text-slate-800 flex items-center gap-1 mt-0.5">
                            <Users className="w-3.5 h-3.5 text-slate-400" />
                            {v.activePassengers} / {v.capacity}
                          </div>
                        </div>
                        <div>
                          <div className="text-slate-400">Owner</div>
                          <div className="font-semibold text-slate-800 truncate mt-0.5">
                            {v.ownerName}
                          </div>
                        </div>
                      </div>
                    </div>

                    <div className="flex items-center justify-between gap-2 mt-4 pt-3 border-t border-slate-100">
                      <a
                        href={`tel:${v.contactPhone}`}
                        className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-700 hover:text-amber-600"
                      >
                        <Phone className="w-3.5 h-3.5" />
                        {v.contactPhone}
                      </a>
                      <button
                        type="button"
                        onClick={() => openVehicleDetail(v)}
                        className="text-xs font-semibold text-amber-600 hover:text-amber-700 cursor-pointer"
                      >
                        View details →
                      </button>
                    </div>
                  </Card>
                ))}
              </div>

              {vehiclePage.totalPages > 1 && (
                <div className="flex items-center justify-between pt-2">
                  <button
                    type="button"
                    disabled={pageIdx === 0}
                    onClick={() => setPageIdx((p) => Math.max(0, p - 1))}
                    className={secondaryBtnClass}
                  >
                    Previous
                  </button>
                  <span className="text-xs text-slate-500">
                    Page {vehiclePage.page + 1} of {vehiclePage.totalPages}
                  </span>
                  <button
                    type="button"
                    disabled={pageIdx + 1 >= vehiclePage.totalPages}
                    onClick={() => setPageIdx((p) => p + 1)}
                    className={secondaryBtnClass}
                  >
                    Next
                  </button>
                </div>
              )}
            </>
          )}
        </div>
      </div>

      {/* Vehicle Public Detail Modal */}
      {inspectedVehicle && (
        <div
          className="fixed inset-0 z-50 bg-slate-950/50 backdrop-blur-xs flex items-center justify-center p-4"
          onClick={() => setInspectedVehicle(null)}
        >
          <Card
            className="w-full max-w-lg p-6 space-y-4 shadow-xl"
          >
            <div className="flex items-start justify-between" onClick={(e) => e.stopPropagation()}>
              <div>
                <Badge tone="amber">{inspectedVehicle.vehicleType}</Badge>
                <h3 className="text-xl font-bold text-slate-900 mt-1.5">
                  {inspectedVehicle.registrationNumber}
                </h3>
                <p className="text-sm text-slate-500">
                  {[inspectedVehicle.make, inspectedVehicle.model, inspectedVehicle.year]
                    .filter(Boolean)
                    .join(' ')}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setInspectedVehicle(null)}
                className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 hover:text-slate-700"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div
              className="grid grid-cols-3 gap-3 text-center"
              onClick={(e) => e.stopPropagation()}
            >
              <div className="rounded-xl bg-slate-50 p-3">
                <div className="text-xs text-slate-500">Capacity</div>
                <div className="text-lg font-bold text-slate-900">{inspectedVehicle.capacity}</div>
              </div>
              <div className="rounded-xl bg-slate-50 p-3">
                <div className="text-xs text-slate-500">Assigned</div>
                <div className="text-lg font-bold text-slate-900">
                  {inspectedVehicle.activePassengers}
                </div>
              </div>
              <div className="rounded-xl bg-emerald-50 p-3">
                <div className="text-xs text-emerald-700">Available</div>
                <div className="text-lg font-bold text-emerald-700">
                  {inspectedVehicle.availableSeats}
                </div>
              </div>
            </div>

            <div className="space-y-2 text-sm" onClick={(e) => e.stopPropagation()}>
              <div className="flex justify-between py-1.5 border-b border-slate-100">
                <span className="text-slate-500">Owner</span>
                <span className="font-semibold text-slate-900">{inspectedVehicle.ownerName}</span>
              </div>
              <div className="flex justify-between py-1.5 border-b border-slate-100">
                <span className="text-slate-500">Contact Phone</span>
                <span className="font-semibold text-slate-900">{inspectedVehicle.contactPhone}</span>
              </div>
              <div className="flex justify-between py-1.5 border-b border-slate-100">
                <span className="text-slate-500">Status</span>
                <Badge tone={inspectedVehicle.status === 'ACTIVE' ? 'emerald' : 'slate'}>
                  {inspectedVehicle.status}
                </Badge>
              </div>
            </div>

            {inspectedVehicle.schoolsServed.length > 0 && (
              <div onClick={(e) => e.stopPropagation()}>
                <div className="text-xs font-semibold uppercase tracking-wider text-slate-500 mb-2">
                  Schools Served
                </div>
                <div className="flex flex-wrap gap-1.5">
                  {inspectedVehicle.schoolsServed.map((s) => (
                    <Badge key={s.schoolId} tone="indigo">
                      {s.name}
                    </Badge>
                  ))}
                </div>
              </div>
            )}
          </Card>
        </div>
      )}
    </div>
  );
}
