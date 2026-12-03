import React, { useCallback, useEffect, useState } from 'react';
import {
  Plus,
  Truck,
  Users,
  Building2,
  CalendarCheck,
  Trash2,
  Edit3,
  X,
  Sun,
  Sunset,
  Home,
  LocateFixed,
  Save,
} from 'lucide-react';
import { schoolsApi, vehiclesApi } from '../api/endpoints';
import type {
  FuelType,
  SchoolResponse,
  VehicleDailyTravelStatusResponse,
  VehiclePassengerResponse,
  VehicleResponse,
  VehicleSchoolResponse,
  VehicleStatus,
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

const FUEL_TYPES: FuelType[] = ['DIESEL', 'PETROL', 'HYBRID', 'ELECTRIC'];
const VEHICLE_STATUSES: VehicleStatus[] = ['ACTIVE', 'INACTIVE', 'MAINTENANCE'];

export function VehiclesPage() {
  const { notify } = useToast();
  const [vehicles, setVehicles] = useState<VehicleResponse[]>([]);
  const [allSchools, setAllSchools] = useState<SchoolResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [activeTab, setActiveTab] = useState<'passengers' | 'schools' | 'attendance'>('passengers');

  // Detail sub-resources
  const [vehicleSchools, setVehicleSchools] = useState<VehicleSchoolResponse[]>([]);
  const [passengers, setPassengers] = useState<VehiclePassengerResponse[]>([]);
  const [attendance, setAttendance] = useState<VehicleDailyTravelStatusResponse[]>([]);
  const [attendanceDate, setAttendanceDate] = useState(todayIso());
  const [loadingDetail, setLoadingDetail] = useState(false);

  // Forms
  const [assignSchoolId, setAssignSchoolId] = useState('');
  const [assignStudentCode, setAssignStudentCode] = useState('');

  // Create / Edit Vehicle Modal
  const [modalOpen, setModalOpen] = useState(false);
  const [editingVehicle, setEditingVehicle] = useState<VehicleResponse | null>(null);
  const [regNumber, setRegNumber] = useState('');
  const [vehicleType, setVehicleType] = useState('Van');
  const [make, setMake] = useState('');
  const [model, setModel] = useState('');
  const [year, setYear] = useState('');
  const [capacity, setCapacity] = useState('14');
  const [fuelType, setFuelType] = useState<FuelType>('DIESEL');
  const [tankCapacity, setTankCapacity] = useState('');
  const [baselineEff, setBaselineEff] = useState('');
  const [status, setStatus] = useState<VehicleStatus>('ACTIVE');
  const [savingVehicle, setSavingVehicle] = useState(false);

  // Journey Starting Point (Home / Depot) inline editor
  const [editingStart, setEditingStart] = useState(false);
  const [startAddress, setStartAddress] = useState('');
  const [startLat, setStartLat] = useState('');
  const [startLng, setStartLng] = useState('');
  const [savingStart, setSavingStart] = useState(false);
  const [locatingStart, setLocatingStart] = useState(false);

  const selectedVehicle = vehicles.find((v) => v.vehicleId === selectedId) || null;

  useEffect(() => {
    if (selectedVehicle) {
      setStartAddress(selectedVehicle.startAddress || '');
      setStartLat(selectedVehicle.startLatitude != null ? String(selectedVehicle.startLatitude) : '');
      setStartLng(selectedVehicle.startLongitude != null ? String(selectedVehicle.startLongitude) : '');
      setEditingStart(false);
    }
  }, [selectedVehicle?.vehicleId, selectedVehicle?.startAddress, selectedVehicle?.startLatitude, selectedVehicle?.startLongitude]);

  const handleUseCurrentGpsForStart = () => {
    if (!navigator.geolocation) {
      notify('Geolocation is not supported by your browser.', 'error');
      return;
    }
    setLocatingStart(true);
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setStartLat(pos.coords.latitude.toFixed(6));
        setStartLng(pos.coords.longitude.toFixed(6));
        setLocatingStart(false);
        notify('Current GPS coordinates captured.', 'success');
      },
      () => {
        setLocatingStart(false);
        notify('Could not read GPS location. Enter address or coordinates manually.', 'error');
      }
    );
  };

  const handleSaveStartLocation = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedVehicle) return;
    setSavingStart(true);
    try {
      await vehiclesApi.updateStartLocation(selectedVehicle.vehicleId, {
        startAddress: startAddress.trim() || null,
        startLatitude: startLat.trim() ? Number(startLat) : null,
        startLongitude: startLng.trim() ? Number(startLng) : null,
      });
      notify('Vehicle journey starting point saved!', 'success');
      setEditingStart(false);
      await loadVehicles();
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setSavingStart(false);
    }
  };

  const loadVehicles = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [vList, sList] = await Promise.all([
        vehiclesApi.listManaged(),
        schoolsApi.search(),
      ]);
      setVehicles(vList);
      setAllSchools(sList);
      if (vList.length > 0 && !vList.some((v) => v.vehicleId === selectedId)) {
        setSelectedId(vList[0].vehicleId);
      }
    } catch (err) {
      setError(formatError(err));
    } finally {
      setLoading(false);
    }
  }, [selectedId]);

  useEffect(() => {
    loadVehicles();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const loadVehicleDetail = useCallback(async (vid: number, date: string) => {
    setLoadingDetail(true);
    try {
      const [vs, vp, att] = await Promise.all([
        vehiclesApi.getSchools(vid),
        vehiclesApi.getPassengers(vid),
        vehiclesApi.getTravelStatus(vid, date),
      ]);
      setVehicleSchools(vs);
      setPassengers(vp);
      setAttendance(att);
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setLoadingDetail(false);
    }
  }, [notify]);

  useEffect(() => {
    if (selectedId != null) {
      loadVehicleDetail(selectedId, attendanceDate);
    }
  }, [selectedId, attendanceDate, loadVehicleDetail]);

  const openCreateModal = () => {
    setEditingVehicle(null);
    setRegNumber('');
    setVehicleType('Van');
    setMake('');
    setModel('');
    setYear('');
    setCapacity('14');
    setFuelType('DIESEL');
    setTankCapacity('');
    setBaselineEff('');
    setStatus('ACTIVE');
    setModalOpen(true);
  };

  const openEditModal = (v: VehicleResponse) => {
    setEditingVehicle(v);
    setRegNumber(v.registrationNumber);
    setVehicleType(v.vehicleType);
    setMake(v.make || '');
    setModel(v.model || '');
    setYear(v.year ? String(v.year) : '');
    setCapacity(String(v.capacity));
    setFuelType(v.fuelType);
    setTankCapacity(v.tankCapacity ? String(v.tankCapacity) : '');
    setBaselineEff(v.baselineFuelEfficiency ? String(v.baselineFuelEfficiency) : '');
    setStatus(v.status);
    setModalOpen(true);
  };

  const handleSaveVehicle = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingVehicle(true);
    try {
      if (editingVehicle) {
        await vehiclesApi.update(editingVehicle.vehicleId, {
          vehicleType,
          make: make || undefined,
          model: model || undefined,
          year: year ? Number(year) : null,
          capacity: Number(capacity),
          fuelType,
          tankCapacity: tankCapacity ? Number(tankCapacity) : null,
          baselineFuelEfficiency: baselineEff ? Number(baselineEff) : null,
          status,
        });
        notify('Vehicle updated.', 'success');
      } else {
        const created = await vehiclesApi.create({
          registrationNumber: regNumber,
          vehicleType,
          make: make || undefined,
          model: model || undefined,
          year: year ? Number(year) : null,
          capacity: Number(capacity),
          fuelType,
          tankCapacity: tankCapacity ? Number(tankCapacity) : null,
          baselineFuelEfficiency: baselineEff ? Number(baselineEff) : null,
        });
        setSelectedId(created.vehicleId);
        notify(`Vehicle ${created.registrationNumber} registered!`, 'success');
      }
      setModalOpen(false);
      await loadVehicles();
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setSavingVehicle(false);
    }
  };

  const handleAddSchool = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedId || !assignSchoolId) return;
    try {
      await vehiclesApi.addSchool(selectedId, { schoolId: Number(assignSchoolId) });
      setAssignSchoolId('');
      notify('School linked to vehicle.', 'success');
      await Promise.all([loadVehicles(), loadVehicleDetail(selectedId, attendanceDate)]);
    } catch (err) {
      notify(formatError(err), 'error');
    }
  };

  const handleRemoveSchool = async (schoolId: number) => {
    if (!selectedId) return;
    try {
      await vehiclesApi.removeSchool(selectedId, schoolId);
      notify('School removed from vehicle.', 'info');
      await Promise.all([loadVehicles(), loadVehicleDetail(selectedId, attendanceDate)]);
    } catch (err) {
      notify(formatError(err), 'error');
    }
  };

  const handleAssignPassenger = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedId || !assignStudentCode.trim()) return;
    try {
      const assigned = await vehiclesApi.assignPassenger(selectedId, {
        studentCode: assignStudentCode.trim().toUpperCase(),
        joinedDate: todayIso(),
      });
      setAssignStudentCode('');
      notify(`${assigned.passengerName} (${assigned.studentCode}) assigned to vehicle.`, 'success');
      await Promise.all([loadVehicles(), loadVehicleDetail(selectedId, attendanceDate)]);
    } catch (err) {
      notify(formatError(err), 'error');
    }
  };

  const handleRemovePassenger = async (passengerId: number) => {
    if (!selectedId) return;
    try {
      await vehiclesApi.removePassenger(selectedId, passengerId);
      notify('Passenger removed from vehicle.', 'info');
      await Promise.all([loadVehicles(), loadVehicleDetail(selectedId, attendanceDate)]);
    } catch (err) {
      notify(formatError(err), 'error');
    }
  };

  if (loading) return <Spinner label="Loading fleet..." />;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Fleet & Vehicles"
        subtitle="Manage your school vans, assigned schools, passenger rosters, and daily attendance."
        actions={
          <button type="button" onClick={openCreateModal} className={primaryBtnClass}>
            <Plus className="w-4 h-4" />
            Register Vehicle
          </button>
        }
      />

      {error && <ErrorBanner message={error} onRetry={loadVehicles} />}

      {vehicles.length === 0 ? (
        <EmptyState
          icon={<Truck className="w-6 h-6" />}
          title="No vehicles registered yet"
          description="Register your first school van to link schools, assign passengers, plan routes, and track fuel."
          action={
            <button type="button" onClick={openCreateModal} className={primaryBtnClass}>
              <Plus className="w-4 h-4" />
              Register First Vehicle
            </button>
          }
        />
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
          {/* Vehicle Selector Column */}
          <div className="lg:col-span-4 space-y-2.5">
            {vehicles.map((v) => {
              const active = v.vehicleId === selectedId;
              return (
                <button
                  key={v.vehicleId}
                  type="button"
                  onClick={() => setSelectedId(v.vehicleId)}
                  className={`w-full text-left rounded-2xl border p-4 transition cursor-pointer ${
                    active
                      ? 'border-amber-400 bg-amber-50/70 shadow-xs'
                      : 'border-slate-200 bg-white hover:border-slate-300'
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <div className="font-bold text-slate-900">{v.registrationNumber}</div>
                      <div className="text-xs text-slate-500 mt-0.5">
                        {v.vehicleType} · {[v.make, v.model].filter(Boolean).join(' ') || v.fuelType}
                      </div>
                    </div>
                    <Badge
                      tone={
                        v.status === 'ACTIVE'
                          ? 'emerald'
                          : v.status === 'MAINTENANCE'
                          ? 'amber'
                          : 'slate'
                      }
                    >
                      {v.status}
                    </Badge>
                  </div>
                  <div className="flex items-center justify-between text-xs text-slate-600 mt-3 pt-2.5 border-t border-slate-100">
                    <span>
                      Seats: <strong>{v.activePassengers}/{v.capacity}</strong>
                    </span>
                    <span>{v.schoolsServed.length} school(s)</span>
                  </div>
                </button>
              );
            })}
          </div>

          {/* Selected Vehicle Detail */}
          {selectedVehicle && (
            <div className="lg:col-span-8 space-y-5">
              <Card className="p-6">
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                  <div>
                    <div className="flex items-center gap-2">
                      <h2 className="text-xl font-bold text-slate-900">
                        {selectedVehicle.registrationNumber}
                      </h2>
                      <Badge tone="amber">{selectedVehicle.fuelType}</Badge>
                    </div>
                    <p className="text-sm text-slate-500 mt-0.5">
                      {[selectedVehicle.vehicleType, selectedVehicle.make, selectedVehicle.model, selectedVehicle.year]
                        .filter(Boolean)
                        .join(' · ')}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => openEditModal(selectedVehicle)}
                    className={secondaryBtnClass}
                  >
                    <Edit3 className="w-4 h-4" />
                    Edit Vehicle
                  </button>
                </div>

                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 mt-5">
                  <div className="rounded-xl bg-slate-50 p-3">
                    <div className="text-xs text-slate-500">Capacity</div>
                    <div className="text-lg font-bold text-slate-900">{selectedVehicle.capacity}</div>
                  </div>
                  <div className="rounded-xl bg-slate-50 p-3">
                    <div className="text-xs text-slate-500">Available Seats</div>
                    <div className="text-lg font-bold text-emerald-700">
                      {selectedVehicle.availableSeats}
                    </div>
                  </div>
                  <div className="rounded-xl bg-slate-50 p-3">
                    <div className="text-xs text-slate-500">Tank Capacity</div>
                    <div className="text-lg font-bold text-slate-900">
                      {selectedVehicle.tankCapacity ? `${selectedVehicle.tankCapacity} L` : '—'}
                    </div>
                  </div>
                  <div className="rounded-xl bg-slate-50 p-3">
                    <div className="text-xs text-slate-500">Baseline Eff.</div>
                    <div className="text-lg font-bold text-slate-900">
                      {selectedVehicle.baselineFuelEfficiency
                        ? `${selectedVehicle.baselineFuelEfficiency} km/L`
                        : '—'}
                    </div>
                  </div>
                </div>

                {/* Persistent Journey Starting Point (Home / Depot) */}
                <div className="mt-5 rounded-2xl border border-amber-200/80 bg-amber-50/50 p-4 space-y-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <div className="w-8 h-8 rounded-xl bg-amber-500 text-slate-950 flex items-center justify-center shrink-0">
                        <Home className="w-4 h-4" />
                      </div>
                      <div>
                        <div className="text-xs font-bold uppercase tracking-wider text-amber-900">
                          Journey Starting Point (Home / Depot)
                        </div>
                        <div className="text-xs text-slate-600 mt-0.5">
                          {selectedVehicle.startAddress ||
                          (selectedVehicle.startLatitude != null && selectedVehicle.startLongitude != null) ? (
                            <>
                              {selectedVehicle.startAddress && (
                                <span className="font-semibold text-slate-900 mr-1.5">
                                  {selectedVehicle.startAddress}
                                </span>
                              )}
                              {selectedVehicle.startLatitude != null &&
                                selectedVehicle.startLongitude != null && (
                                  <span className="font-mono text-[11px] text-slate-500">
                                    ({selectedVehicle.startLatitude}, {selectedVehicle.startLongitude})
                                  </span>
                                )}
                            </>
                          ) : (
                            'Not set yet — set this to auto-include Home as Stop #1 in every route plan'
                          )}
                        </div>
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() => setEditingStart((v) => !v)}
                      className="text-xs font-semibold text-amber-700 hover:text-amber-900 cursor-pointer"
                    >
                      {editingStart
                        ? 'Cancel'
                        : selectedVehicle.startAddress || selectedVehicle.startLatitude != null
                        ? 'Update Starting Point'
                        : '+ Add Starting Point'}
                    </button>
                  </div>

                  {editingStart && (
                    <form onSubmit={handleSaveStartLocation} className="space-y-3 pt-2 border-t border-amber-200/70">
                      <div>
                        <label className={labelClass}>Starting Address / Landmark</label>
                        <input
                          value={startAddress}
                          onChange={(e) => setStartAddress(e.target.value)}
                          placeholder="e.g. 42 Ambillawatta Rd, Boralesgamuwa"
                          className={inputClass}
                        />
                      </div>
                      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                        <div>
                          <label className={labelClass}>Start Latitude (optional)</label>
                          <input
                            type="number"
                            step="any"
                            value={startLat}
                            onChange={(e) => setStartLat(e.target.value)}
                            placeholder="6.839735"
                            className={inputClass}
                          />
                        </div>
                        <div>
                          <label className={labelClass}>Start Longitude (optional)</label>
                          <input
                            type="number"
                            step="any"
                            value={startLng}
                            onChange={(e) => setStartLng(e.target.value)}
                            placeholder="79.912138"
                            className={inputClass}
                          />
                        </div>
                      </div>
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <button
                          type="button"
                          onClick={handleUseCurrentGpsForStart}
                          disabled={locatingStart}
                          className={secondaryBtnClass}
                        >
                          <LocateFixed className="w-4 h-4" />
                          {locatingStart ? 'Locating...' : 'Use Current GPS'}
                        </button>
                        <button type="submit" disabled={savingStart} className={primaryBtnClass}>
                          <Save className="w-4 h-4" />
                          {savingStart ? 'Saving...' : 'Save Starting Point'}
                        </button>
                      </div>
                    </form>
                  )}
                </div>
              </Card>

              {/* Sub-tabs */}
              <div className="flex gap-2 border-b border-slate-200 pb-2 overflow-x-auto">
                {[
                  { id: 'passengers', label: `Passengers (${passengers.length})`, icon: <Users className="w-4 h-4" /> },
                  { id: 'schools', label: `Schools (${vehicleSchools.length})`, icon: <Building2 className="w-4 h-4" /> },
                  { id: 'attendance', label: 'Daily Attendance', icon: <CalendarCheck className="w-4 h-4" /> },
                ].map((t) => (
                  <button
                    key={t.id}
                    type="button"
                    onClick={() => setActiveTab(t.id as typeof activeTab)}
                    className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold transition cursor-pointer shrink-0 ${
                      activeTab === t.id
                        ? 'bg-slate-900 text-white'
                        : 'text-slate-600 hover:bg-slate-100'
                    }`}
                  >
                    {t.icon}
                    {t.label}
                  </button>
                ))}
              </div>

              {loadingDetail ? (
                <Spinner label="Loading vehicle details..." />
              ) : activeTab === 'passengers' ? (
                <Card className="p-5 space-y-4">
                  <form onSubmit={handleAssignPassenger} className="flex flex-col sm:flex-row gap-2.5">
                    <input
                      type="text"
                      required
                      value={assignStudentCode}
                      onChange={(e) => setAssignStudentCode(e.target.value.toUpperCase())}
                      placeholder="Enter Student Code (e.g. SR-482917)"
                      className={`${inputClass} font-mono uppercase`}
                    />
                    <button type="submit" className={`${primaryBtnClass} shrink-0`}>
                      <Plus className="w-4 h-4" />
                      Assign Student
                    </button>
                  </form>

                  {passengers.length === 0 ? (
                    <p className="text-sm text-slate-500 py-6 text-center">
                      No students assigned to this vehicle yet. Ask the student/parent for their Student Code (e.g. SR-482917).
                    </p>
                  ) : (
                    <div className="divide-y divide-slate-100">
                      {passengers.map((p) => (
                        <div
                          key={p.vehiclePassengerId}
                          className="py-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
                        >
                          <div>
                            <div className="flex items-center gap-2 flex-wrap">
                              <span className="font-semibold text-slate-900 text-sm">
                                {p.passengerName}
                              </span>
                              <Badge tone="amber" className="font-mono">
                                {p.studentCode}
                              </Badge>
                            </div>
                            <div className="text-xs text-slate-500 mt-0.5">
                              {p.schoolName} · Grade {p.grade} · {p.pickupAddress}
                            </div>
                            <div className="text-xs text-slate-400 mt-0.5">
                              Phone: {p.contactPhone} · Joined {p.joinedDate}
                            </div>
                          </div>
                          <div className="flex items-center gap-2">
                            <Badge tone={p.status === 'ACTIVE' ? 'emerald' : 'slate'}>
                              {p.status}
                            </Badge>
                            {p.status === 'ACTIVE' && (
                              <button
                                type="button"
                                onClick={() => handleRemovePassenger(p.passengerId)}
                                className={dangerBtnClass}
                                title="Remove passenger"
                              >
                                <Trash2 className="w-3.5 h-3.5" />
                              </button>
                            )}
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </Card>
              ) : activeTab === 'schools' ? (
                <Card className="p-5 space-y-4">
                  <form onSubmit={handleAddSchool} className="flex flex-col sm:flex-row gap-2.5">
                    <select
                      required
                      value={assignSchoolId}
                      onChange={(e) => setAssignSchoolId(e.target.value)}
                      className={inputClass}
                    >
                      <option value="">Select school to add...</option>
                      {allSchools.map((s) => (
                        <option key={s.schoolId} value={s.schoolId}>
                          {s.name} — {s.address}
                        </option>
                      ))}
                    </select>
                    <button type="submit" className={`${primaryBtnClass} shrink-0`}>
                      <Plus className="w-4 h-4" />
                      Add School
                    </button>
                  </form>

                  {vehicleSchools.length === 0 ? (
                    <p className="text-sm text-slate-500 py-6 text-center">
                      No schools linked yet. Link schools so parents can discover this vehicle.
                    </p>
                  ) : (
                    <div className="divide-y divide-slate-100">
                      {vehicleSchools.map((vs) => (
                        <div
                          key={vs.vehicleSchoolId}
                          className="py-3 flex items-center justify-between gap-3"
                        >
                          <div>
                            <div className="font-semibold text-sm text-slate-900">
                              {vs.schoolName}
                            </div>
                            <div className="text-xs text-slate-500">{vs.schoolAddress}</div>
                          </div>
                          <button
                            type="button"
                            onClick={() => handleRemoveSchool(vs.schoolId)}
                            className={dangerBtnClass}
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                            Remove
                          </button>
                        </div>
                      ))}
                    </div>
                  )}
                </Card>
              ) : (
                <Card className="p-5 space-y-4">
                  <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                    <div>
                      <h3 className="font-bold text-sm text-slate-900">Daily Travel Manifest</h3>
                      <p className="text-xs text-slate-500">
                        Who is riding morning and afternoon on the selected date
                      </p>
                    </div>
                    <input
                      type="date"
                      value={attendanceDate}
                      onChange={(e) => setAttendanceDate(e.target.value)}
                      className={`${inputClass} sm:w-48`}
                    />
                  </div>

                  {attendance.length === 0 ? (
                    <p className="text-sm text-slate-500 py-6 text-center">
                      No active passengers on this vehicle for {attendanceDate}.
                    </p>
                  ) : (
                    <div className="divide-y divide-slate-100">
                      {attendance.map((a) => (
                        <div
                          key={a.passengerId}
                          className="py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-2"
                        >
                          <div>
                            <div className="font-semibold text-sm text-slate-900">
                              {a.passengerName}{' '}
                              <span className="text-xs font-normal text-slate-400">
                                · {a.schoolName} ({a.grade})
                              </span>
                            </div>
                            <div className="text-xs text-slate-500">{a.pickupAddress}</div>
                          </div>
                          <div className="flex items-center gap-2">
                            <Badge tone={a.morningTravel ? 'emerald' : 'slate'}>
                              <Sun className="w-3 h-3" />
                              AM: {a.morningTravel ? 'Riding' : 'Off'}
                            </Badge>
                            <Badge tone={a.afternoonTravel ? 'indigo' : 'slate'}>
                              <Sunset className="w-3 h-3" />
                              PM: {a.afternoonTravel ? 'Riding' : 'Off'}
                            </Badge>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </Card>
              )}
            </div>
          )}
        </div>
      )}

      {/* Create/Edit Vehicle Modal */}
      {modalOpen && (
        <div
          className="fixed inset-0 z-50 bg-slate-950/50 backdrop-blur-xs flex items-center justify-center p-4"
          onClick={() => setModalOpen(false)}
        >
          <Card className="w-full max-w-lg p-6 max-h-[90vh] overflow-y-auto shadow-xl">
            <div
              className="flex items-center justify-between mb-5"
              onClick={(e) => e.stopPropagation()}
            >
              <h3 className="text-lg font-bold text-slate-900">
                {editingVehicle ? `Edit ${editingVehicle.registrationNumber}` : 'Register New Vehicle'}
              </h3>
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <form
              onSubmit={handleSaveVehicle}
              onClick={(e) => e.stopPropagation()}
              className="space-y-4"
            >
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className={labelClass}>Registration Number</label>
                  <input
                    required
                    disabled={!!editingVehicle}
                    value={regNumber}
                    onChange={(e) => setRegNumber(e.target.value)}
                    placeholder="WP-CAB-1234"
                    className={`${inputClass} disabled:bg-slate-100`}
                  />
                </div>
                <div>
                  <label className={labelClass}>Vehicle Type</label>
                  <input
                    required
                    value={vehicleType}
                    onChange={(e) => setVehicleType(e.target.value)}
                    placeholder="Van / Mini Bus"
                    className={inputClass}
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                <div>
                  <label className={labelClass}>Make</label>
                  <input
                    value={make}
                    onChange={(e) => setMake(e.target.value)}
                    placeholder="Toyota"
                    className={inputClass}
                  />
                </div>
                <div>
                  <label className={labelClass}>Model</label>
                  <input
                    value={model}
                    onChange={(e) => setModel(e.target.value)}
                    placeholder="KDH"
                    className={inputClass}
                  />
                </div>
                <div>
                  <label className={labelClass}>Year</label>
                  <input
                    type="number"
                    value={year}
                    onChange={(e) => setYear(e.target.value)}
                    placeholder="2019"
                    className={inputClass}
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className={labelClass}>Seat Capacity</label>
                  <input
                    type="number"
                    required
                    min={1}
                    value={capacity}
                    onChange={(e) => setCapacity(e.target.value)}
                    className={inputClass}
                  />
                </div>
                <div>
                  <label className={labelClass}>Fuel Type</label>
                  <select
                    value={fuelType}
                    onChange={(e) => setFuelType(e.target.value as FuelType)}
                    className={inputClass}
                  >
                    {FUEL_TYPES.map((f) => (
                      <option key={f} value={f}>
                        {f}
                      </option>
                    ))}
                  </select>
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className={labelClass}>Tank Capacity (L)</label>
                  <input
                    type="number"
                    step="0.1"
                    min="0.1"
                    value={tankCapacity}
                    onChange={(e) => setTankCapacity(e.target.value)}
                    placeholder="65"
                    className={inputClass}
                  />
                </div>
                <div>
                  <label className={labelClass}>Baseline Efficiency (km/L)</label>
                  <input
                    type="number"
                    step="0.1"
                    min="0.1"
                    value={baselineEff}
                    onChange={(e) => setBaselineEff(e.target.value)}
                    placeholder="11.5"
                    className={inputClass}
                  />
                </div>
              </div>

              {editingVehicle && (
                <div>
                  <label className={labelClass}>Status</label>
                  <select
                    value={status}
                    onChange={(e) => setStatus(e.target.value as VehicleStatus)}
                    className={inputClass}
                  >
                    {VEHICLE_STATUSES.map((st) => (
                      <option key={st} value={st}>
                        {st}
                      </option>
                    ))}
                  </select>
                </div>
              )}

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  className={secondaryBtnClass}
                >
                  Cancel
                </button>
                <button type="submit" disabled={savingVehicle} className={primaryBtnClass}>
                  {savingVehicle ? 'Saving...' : editingVehicle ? 'Update Vehicle' : 'Register Vehicle'}
                </button>
              </div>
            </form>
          </Card>
        </div>
      )}
    </div>
  );
}
