import React, { useCallback, useEffect, useState } from 'react';
import {
  Bus,
  Calendar,
  MapPin,
  Save,
  Sun,
  Sunset,
  AlertTriangle,
  CheckCircle2,
  Copy,
  Check,
} from 'lucide-react';
import { passengersApi, schoolsApi } from '../api/endpoints';
import { ApiError } from '../api/client';
import type {
  DailyTravelStatusResponse,
  PassengerProfileResponse,
  SchoolResponse,
} from '../types/api';
import {
  Badge,
  Card,
  ErrorBanner,
  PageHeader,
  Spinner,
  formatDateTime,
  formatError,
  inputClass,
  labelClass,
  primaryBtnClass,
  todayIso,
} from '../components/ui';
import { useToast } from '../context/ToastContext';

export function PassengerDashboardPage() {
  const { notify } = useToast();
  const [schools, setSchools] = useState<SchoolResponse[]>([]);
  const [profile, setProfile] = useState<PassengerProfileResponse | null>(null);
  const [profileMissing, setProfileMissing] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Profile form state
  const [studentName, setStudentName] = useState('');
  const [schoolId, setSchoolId] = useState<string>('');
  const [grade, setGrade] = useState('');
  const [pickupAddress, setPickupAddress] = useState('');
  const [pickupLatitude, setPickupLatitude] = useState('');
  const [pickupLongitude, setPickupLongitude] = useState('');
  const [defaultMorning, setDefaultMorning] = useState(true);
  const [defaultAfternoon, setDefaultAfternoon] = useState(true);
  const [savingProfile, setSavingProfile] = useState(false);

  // Daily travel status state
  const [selectedDate, setSelectedDate] = useState(todayIso());
  const [travelStatus, setTravelStatus] = useState<DailyTravelStatusResponse | null>(null);
  const [loadingStatus, setLoadingStatus] = useState(false);
  const [savingStatus, setSavingStatus] = useState(false);
  const [copiedCode, setCopiedCode] = useState(false);

  const handleCopyCode = async (code: string) => {
    try {
      await navigator.clipboard.writeText(code);
      setCopiedCode(true);
      notify(`Copied Student Code ${code}`, 'success');
      setTimeout(() => setCopiedCode(false), 2000);
    } catch {
      notify(`Your Student Code is ${code}`, 'info');
    }
  };

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [schoolList, prof] = await Promise.all([
        schoolsApi.search(),
        passengersApi.getMyProfile().catch((err) => {
          if (err instanceof ApiError && err.status === 404) {
            return null;
          }
          throw err;
        }),
      ]);
      setSchools(schoolList);
      if (prof) {
        setProfile(prof);
        setProfileMissing(false);
        setStudentName(prof.studentName || '');
        setSchoolId(String(prof.schoolId));
        setGrade(prof.grade);
        setPickupAddress(prof.pickupAddress);
        setPickupLatitude(prof.pickupLatitude != null ? String(prof.pickupLatitude) : '');
        setPickupLongitude(prof.pickupLongitude != null ? String(prof.pickupLongitude) : '');
        setDefaultMorning(prof.defaultMorningTravel);
        setDefaultAfternoon(prof.defaultAfternoonTravel);
      } else {
        setProfile(null);
        setProfileMissing(true);
        if (schoolList.length > 0) setSchoolId(String(schoolList[0].schoolId));
      }
    } catch (err) {
      setError(formatError(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const loadTravelStatus = useCallback(async (date: string) => {
    if (!profile) return;
    setLoadingStatus(true);
    try {
      const status = await passengersApi.getMyTravelStatus(date);
      setTravelStatus(status);
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setLoadingStatus(false);
    }
  }, [profile, notify]);

  useEffect(() => {
    if (profile) {
      loadTravelStatus(selectedDate);
    }
  }, [profile, selectedDate, loadTravelStatus]);

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!schoolId) return;
    setSavingProfile(true);
    setError(null);
    try {
      const saved = await passengersApi.upsertMyProfile({
        studentName: studentName.trim(),
        schoolId: Number(schoolId),
        grade,
        pickupAddress,
        pickupLatitude: pickupLatitude ? Number(pickupLatitude) : null,
        pickupLongitude: pickupLongitude ? Number(pickupLongitude) : null,
        defaultMorningTravel: defaultMorning,
        defaultAfternoonTravel: defaultAfternoon,
      });
      setProfile(saved);
      setProfileMissing(false);
      notify('Passenger profile saved!', 'success');
    } catch (err) {
      setError(formatError(err));
    } finally {
      setSavingProfile(false);
    }
  };

  const handleToggleTravel = async (morning: boolean, afternoon: boolean) => {
    setSavingStatus(true);
    try {
      const updated = await passengersApi.upsertMyTravelStatus(selectedDate, {
        morningTravel: morning,
        afternoonTravel: afternoon,
      });
      setTravelStatus(updated);
      notify(
        updated.lateChangeNotificationSent
          ? 'Travel status updated. Your driver was notified of this late change.'
          : 'Daily travel status updated.',
        'success'
      );
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setSavingStatus(false);
    }
  };

  if (loading) return <Spinner label="Loading passenger workspace..." />;

  return (
    <div className="space-y-6">
      <PageHeader
        title="My Travel & Passenger Profile"
        subtitle="Set your pickup details and let your driver know when you are travelling each day."
      />

      {error && <ErrorBanner message={error} onRetry={loadData} />}

      {/* Assigned Vehicle & Student Code Banner */}
      {profile && (
        <Card className="p-5 bg-slate-900 text-white border-slate-800">
          <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
            <div className="flex items-center gap-3.5">
              <div className="w-11 h-11 rounded-2xl bg-amber-500 text-slate-950 flex items-center justify-center shrink-0">
                <Bus className="w-5 h-5" />
              </div>
              <div>
                <div className="text-xs text-slate-400 uppercase tracking-wider font-semibold">
                  Assigned Vehicle
                </div>
                <div className="text-lg font-bold mt-0.5">
                  {profile.assignedVehicleRegistration
                    ? `${profile.assignedVehicleRegistration} (Vehicle #${profile.assignedVehicleId})`
                    : 'Not assigned to a vehicle yet'}
                </div>
                <div className="text-xs text-slate-300 mt-0.5">
                  {profile.studentName ? `${profile.studentName} · ` : ''}
                  {profile.schoolName} · Grade {profile.grade}
                </div>
              </div>
            </div>

            <div className="flex flex-col sm:flex-row sm:items-center gap-3 rounded-2xl bg-slate-800/80 border border-slate-700 px-4 py-3">
              <div>
                <div className="text-[11px] uppercase tracking-wider font-semibold text-slate-400">
                  Your Unique Student Code
                </div>
                <div className="text-xl font-extrabold font-mono tracking-wider text-amber-400">
                  {profile.studentCode}
                </div>
                <div className="text-[11px] text-slate-400">
                  {profile.assignedVehicleId
                    ? 'Active van assignment'
                    : 'Share this code with your van owner or driver'}
                </div>
              </div>
              <button
                type="button"
                onClick={() => handleCopyCode(profile.studentCode)}
                className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-amber-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-amber-400 transition cursor-pointer shrink-0"
              >
                {copiedCode ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
                {copiedCode ? 'Copied' : 'Copy Code'}
              </button>
            </div>
          </div>
        </Card>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Daily Travel Status */}
        <div className="lg:col-span-5 space-y-4">
          <Card className="p-6 space-y-5">
            <div className="flex items-center justify-between gap-2">
              <div>
                <h2 className="text-base font-bold text-slate-900">Daily Travel Status</h2>
                <p className="text-xs text-slate-500">Toggle morning & afternoon rides</p>
              </div>
              <Calendar className="w-5 h-5 text-amber-500" />
            </div>

            {profileMissing ? (
              <div className="rounded-xl bg-amber-50 border border-amber-200 p-4 text-xs text-amber-900">
                Complete and save your passenger profile first to manage daily travel status.
              </div>
            ) : (
              <>
                <div>
                  <label className={labelClass}>Travel Date</label>
                  <input
                    type="date"
                    value={selectedDate}
                    onChange={(e) => setSelectedDate(e.target.value)}
                    className={inputClass}
                  />
                </div>

                {loadingStatus ? (
                  <Spinner label="Checking status..." />
                ) : travelStatus ? (
                  <div className="space-y-3">
                    <button
                      type="button"
                      disabled={savingStatus}
                      onClick={() =>
                        handleToggleTravel(!travelStatus.morningTravel, travelStatus.afternoonTravel)
                      }
                      className={`w-full flex items-center justify-between rounded-2xl border p-4 transition cursor-pointer ${
                        travelStatus.morningTravel
                          ? 'border-emerald-300 bg-emerald-50/70'
                          : 'border-slate-200 bg-slate-50'
                      }`}
                    >
                      <div className="flex items-center gap-3 text-left">
                        <div
                          className={`w-10 h-10 rounded-xl flex items-center justify-center ${
                            travelStatus.morningTravel
                              ? 'bg-emerald-500 text-white'
                              : 'bg-slate-200 text-slate-500'
                          }`}
                        >
                          <Sun className="w-5 h-5" />
                        </div>
                        <div>
                          <div className="font-semibold text-sm text-slate-900">Morning Pickup</div>
                          <div className="text-xs text-slate-500">
                            {travelStatus.morningTravel ? 'Travelling to school' : 'Not travelling'}
                          </div>
                        </div>
                      </div>
                      <Badge tone={travelStatus.morningTravel ? 'emerald' : 'slate'}>
                        {travelStatus.morningTravel ? 'YES' : 'NO'}
                      </Badge>
                    </button>

                    <button
                      type="button"
                      disabled={savingStatus}
                      onClick={() =>
                        handleToggleTravel(travelStatus.morningTravel, !travelStatus.afternoonTravel)
                      }
                      className={`w-full flex items-center justify-between rounded-2xl border p-4 transition cursor-pointer ${
                        travelStatus.afternoonTravel
                          ? 'border-indigo-300 bg-indigo-50/70'
                          : 'border-slate-200 bg-slate-50'
                      }`}
                    >
                      <div className="flex items-center gap-3 text-left">
                        <div
                          className={`w-10 h-10 rounded-xl flex items-center justify-center ${
                            travelStatus.afternoonTravel
                              ? 'bg-indigo-500 text-white'
                              : 'bg-slate-200 text-slate-500'
                          }`}
                        >
                          <Sunset className="w-5 h-5" />
                        </div>
                        <div>
                          <div className="font-semibold text-sm text-slate-900">Afternoon Drop-off</div>
                          <div className="text-xs text-slate-500">
                            {travelStatus.afternoonTravel ? 'Travelling home' : 'Not travelling'}
                          </div>
                        </div>
                      </div>
                      <Badge tone={travelStatus.afternoonTravel ? 'indigo' : 'slate'}>
                        {travelStatus.afternoonTravel ? 'YES' : 'NO'}
                      </Badge>
                    </button>

                    <div className="flex items-center justify-between text-xs text-slate-500 pt-1">
                      <span>
                        {travelStatus.isDefault
                          ? 'Using your default schedule'
                          : `Updated ${formatDateTime(travelStatus.updatedAt)}`}
                      </span>
                      {travelStatus.lateChangeNotificationSent && (
                        <span className="inline-flex items-center gap-1 text-amber-700 font-medium">
                          <AlertTriangle className="w-3.5 h-3.5" />
                          Driver notified
                        </span>
                      )}
                    </div>
                  </div>
                ) : null}
              </>
            )}
          </Card>
        </div>

        {/* Passenger Profile Form */}
        <div className="lg:col-span-7">
          <Card className="p-6">
            <div className="flex items-center justify-between mb-5">
              <div>
                <h2 className="text-base font-bold text-slate-900">Passenger Profile</h2>
                <p className="text-xs text-slate-500">
                  School, pickup location, and default weekly travel preferences
                </p>
              </div>
              <MapPin className="w-5 h-5 text-amber-500" />
            </div>

            <form onSubmit={handleSaveProfile} className="space-y-4">
              <div>
                <label className={labelClass}>Student Full Name</label>
                <input
                  required
                  value={studentName}
                  onChange={(e) => setStudentName(e.target.value)}
                  placeholder="e.g. Sithum Perera (shown to van owner & driver)"
                  className={inputClass}
                />
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className={labelClass}>School</label>
                  <select
                    required
                    value={schoolId}
                    onChange={(e) => setSchoolId(e.target.value)}
                    className={inputClass}
                  >
                    <option value="">Select a school...</option>
                    {schools.map((s) => (
                      <option key={s.schoolId} value={s.schoolId}>
                        {s.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className={labelClass}>Grade / Class</label>
                  <input
                    required
                    value={grade}
                    onChange={(e) => setGrade(e.target.value)}
                    placeholder="Grade 6B"
                    className={inputClass}
                  />
                </div>
              </div>

              <div>
                <label className={labelClass}>Pickup Address</label>
                <input
                  required
                  value={pickupAddress}
                  onChange={(e) => setPickupAddress(e.target.value)}
                  placeholder="42 Flower Road, Colombo 07"
                  className={inputClass}
                />
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className={labelClass}>Pickup Latitude (optional)</label>
                  <input
                    type="number"
                    step="any"
                    value={pickupLatitude}
                    onChange={(e) => setPickupLatitude(e.target.value)}
                    placeholder="6.9125"
                    className={inputClass}
                  />
                </div>
                <div>
                  <label className={labelClass}>Pickup Longitude (optional)</label>
                  <input
                    type="number"
                    step="any"
                    value={pickupLongitude}
                    onChange={(e) => setPickupLongitude(e.target.value)}
                    placeholder="79.8562"
                    className={inputClass}
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-1">
                <label className="flex items-center gap-2.5 rounded-xl border border-slate-200 p-3 cursor-pointer hover:bg-slate-50">
                  <input
                    type="checkbox"
                    checked={defaultMorning}
                    onChange={(e) => setDefaultMorning(e.target.checked)}
                    className="w-4 h-4 accent-amber-500"
                  />
                  <span className="text-sm font-medium text-slate-700">Default Morning Travel</span>
                </label>
                <label className="flex items-center gap-2.5 rounded-xl border border-slate-200 p-3 cursor-pointer hover:bg-slate-50">
                  <input
                    type="checkbox"
                    checked={defaultAfternoon}
                    onChange={(e) => setDefaultAfternoon(e.target.checked)}
                    className="w-4 h-4 accent-amber-500"
                  />
                  <span className="text-sm font-medium text-slate-700">Default Afternoon Travel</span>
                </label>
              </div>

              <div className="pt-2 flex items-center gap-3">
                <button type="submit" disabled={savingProfile} className={primaryBtnClass}>
                  <Save className="w-4 h-4" />
                  {savingProfile ? 'Saving...' : 'Save Passenger Profile'}
                </button>
                {profile && (
                  <span className="inline-flex items-center gap-1 text-xs text-emerald-700">
                    <CheckCircle2 className="w-3.5 h-3.5" />
                    Profile active
                  </span>
                )}
              </div>
            </form>
          </Card>
        </div>
      </div>
    </div>
  );
}
