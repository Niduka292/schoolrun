import React, { useCallback, useEffect, useState } from 'react';
import { Fuel, Plus, Edit3, Info, X } from 'lucide-react';
import { fuelApi, vehiclesApi } from '../api/endpoints';
import type {
  FuelRecordResponse,
  FuelSummaryResponse,
  VehicleResponse,
} from '../types/api';
import {
  Badge,
  Card,
  EmptyState,
  ErrorBanner,
  PageHeader,
  Spinner,
  formatDateTime,
  formatError,
  inputClass,
  labelClass,
  nowLocalDateTimeInput,
  primaryBtnClass,
  secondaryBtnClass,
} from '../components/ui';
import { useToast } from '../context/ToastContext';

export function FuelPage() {
  const { notify } = useToast();
  const [vehicles, setVehicles] = useState<VehicleResponse[]>([]);
  const [selectedVehicleId, setSelectedVehicleId] = useState<number | null>(null);
  const [summary, setSummary] = useState<FuelSummaryResponse | null>(null);
  const [records, setRecords] = useState<FuelRecordResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadingFuel, setLoadingFuel] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Modal state
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<FuelRecordResponse | null>(null);
  const [recordedAt, setRecordedAt] = useState(nowLocalDateTimeInput());
  const [fuelAddedLitres, setFuelAddedLitres] = useState('');
  const [odometerReading, setOdometerReading] = useState('');
  const [fullTank, setFullTank] = useState(true);
  const [odometerOverride, setOdometerOverride] = useState(false);
  const [saving, setSaving] = useState(false);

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

  const loadFuel = useCallback(async (vid: number) => {
    setLoadingFuel(true);
    try {
      const [sum, rec] = await Promise.all([
        fuelApi.getSummary(vid),
        fuelApi.listRecords(vid),
      ]);
      setSummary(sum);
      setRecords(rec);
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setLoadingFuel(false);
    }
  }, [notify]);

  useEffect(() => {
    if (selectedVehicleId != null) {
      loadFuel(selectedVehicleId);
    }
  }, [selectedVehicleId, loadFuel]);

  const openCreate = () => {
    setEditing(null);
    setRecordedAt(nowLocalDateTimeInput());
    setFuelAddedLitres('');
    setOdometerReading('');
    setFullTank(true);
    setOdometerOverride(false);
    setModalOpen(true);
  };

  const openEdit = (r: FuelRecordResponse) => {
    setEditing(r);
    setRecordedAt(r.recordedAt.slice(0, 16));
    setFuelAddedLitres(String(r.fuelAddedLitres));
    setOdometerReading(String(r.odometerReading));
    setFullTank(r.fullTank);
    setOdometerOverride(false);
    setModalOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedVehicleId) return;
    setSaving(true);
    try {
      const isoDateTime = recordedAt.length === 16 ? `${recordedAt}:00` : recordedAt;
      if (editing) {
        await fuelApi.updateRecord(selectedVehicleId, editing.fuelRecordId, {
          recordedAt: isoDateTime,
          fuelAddedLitres: Number(fuelAddedLitres),
          odometerReading: Number(odometerReading),
          fullTank,
          odometerReplacementOverride: odometerOverride,
        });
        notify('Fuel record updated.', 'success');
      } else {
        await fuelApi.createRecord(selectedVehicleId, {
          recordedAt: isoDateTime,
          fuelAddedLitres: Number(fuelAddedLitres),
          odometerReading: Number(odometerReading),
          fullTank,
          odometerReplacementOverride: odometerOverride,
        });
        notify('Fuel fill-up logged!', 'success');
      }
      setModalOpen(false);
      await loadFuel(selectedVehicleId);
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setSaving(false);
    }
  };

  if (loading) return <Spinner label="Loading fuel analytics..." />;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Fuel & Efficiency"
        subtitle="Log refuels and compare observed full-tank-to-full-tank efficiency against your vehicle baseline."
        actions={
          vehicles.length > 0 && (
            <>
              <select
                value={selectedVehicleId ?? ''}
                onChange={(e) => setSelectedVehicleId(Number(e.target.value))}
                className={`${inputClass} sm:w-52`}
              >
                {vehicles.map((v) => (
                  <option key={v.vehicleId} value={v.vehicleId}>
                    {v.registrationNumber}
                  </option>
                ))}
              </select>
              <button type="button" onClick={openCreate} className={primaryBtnClass}>
                <Plus className="w-4 h-4" />
                Log Fuel Fill-Up
              </button>
            </>
          )
        }
      />

      {error && <ErrorBanner message={error} onRetry={loadVehicles} />}

      {vehicles.length === 0 ? (
        <EmptyState
          icon={<Fuel className="w-6 h-6" />}
          title="No vehicles registered"
          description="Register a vehicle in the Fleet workspace to track fuel consumption."
        />
      ) : loadingFuel ? (
        <Spinner label="Loading fuel summary..." />
      ) : (
        <>
          {summary && (
            <div className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                <Card className="p-5">
                  <div className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                    Calculated Efficiency
                  </div>
                  <div className="text-2xl font-extrabold text-emerald-700 mt-1">
                    {summary.calculatedKmPerLitre != null
                      ? `${summary.calculatedKmPerLitre} km/L`
                      : 'N/A'}
                  </div>
                  <div className="text-xs text-slate-500 mt-1">
                    {summary.fullTankIntervalsUsed} full-tank interval(s)
                  </div>
                </Card>

                <Card className="p-5">
                  <div className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                    Vehicle Baseline
                  </div>
                  <div className="text-2xl font-extrabold text-slate-900 mt-1">
                    {summary.baselineKmPerLitre != null
                      ? `${summary.baselineKmPerLitre} km/L`
                      : 'Not set'}
                  </div>
                  <div className="text-xs text-slate-500 mt-1">Reference specification</div>
                </Card>

                <Card className="p-5">
                  <div className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                    Total Fuel Logged
                  </div>
                  <div className="text-2xl font-extrabold text-slate-900 mt-1">
                    {summary.totalObservedFuelLitres} L
                  </div>
                  <div className="text-xs text-slate-500 mt-1">
                    Across {summary.totalRecords} record(s)
                  </div>
                </Card>

                <Card className="p-5">
                  <div className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                    Observed Distance
                  </div>
                  <div className="text-2xl font-extrabold text-slate-900 mt-1">
                    {summary.totalObservedDistanceKm != null
                      ? `${summary.totalObservedDistanceKm} km`
                      : '—'}
                  </div>
                  <div className="text-xs text-slate-500 mt-1">
                    Latest odo:{' '}
                    {summary.latestOdometerReading != null
                      ? `${summary.latestOdometerReading} km`
                      : '—'}
                  </div>
                </Card>
              </div>

              {(summary.calculationBasis || summary.dataLimitationNote) && (
                <div className="rounded-xl border border-sky-200 bg-sky-50 p-4 flex items-start gap-3 text-xs text-sky-900">
                  <Info className="w-4 h-4 text-sky-600 shrink-0 mt-0.5" />
                  <div className="space-y-1">
                    {summary.calculationBasis && (
                      <div>
                        <strong>Basis:</strong> {summary.calculationBasis}
                      </div>
                    )}
                    {summary.dataLimitationNote && <div>{summary.dataLimitationNote}</div>}
                  </div>
                </div>
              )}
            </div>
          )}

          <Card className="overflow-hidden">
            <div className="px-5 py-4 border-b border-slate-100 flex items-center justify-between">
              <h2 className="font-bold text-slate-900">Fuel Log History</h2>
              <span className="text-xs text-slate-500">{records.length} record(s)</span>
            </div>

            {records.length === 0 ? (
              <div className="p-8 text-center text-sm text-slate-500">
                No fuel records yet. Log at least two full-tank fill-ups to calculate efficiency.
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-50 text-xs uppercase tracking-wider text-slate-500">
                    <tr>
                      <th className="px-5 py-3">Date & Time</th>
                      <th className="px-5 py-3">Fuel Added</th>
                      <th className="px-5 py-3">Odometer</th>
                      <th className="px-5 py-3">Tank</th>
                      <th className="px-5 py-3 text-right">Action</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {records.map((r) => (
                      <tr key={r.fuelRecordId} className="hover:bg-slate-50/70">
                        <td className="px-5 py-3.5 font-medium text-slate-900">
                          {formatDateTime(r.recordedAt)}
                        </td>
                        <td className="px-5 py-3.5">{r.fuelAddedLitres} L</td>
                        <td className="px-5 py-3.5 font-mono text-slate-700">
                          {r.odometerReading} km
                        </td>
                        <td className="px-5 py-3.5">
                          <Badge tone={r.fullTank ? 'emerald' : 'slate'}>
                            {r.fullTank ? 'Full Tank' : 'Partial'}
                          </Badge>
                        </td>
                        <td className="px-5 py-3.5 text-right">
                          <button
                            type="button"
                            onClick={() => openEdit(r)}
                            className="inline-flex items-center gap-1 text-xs font-semibold text-amber-600 hover:text-amber-700 cursor-pointer"
                          >
                            <Edit3 className="w-3.5 h-3.5" />
                            Edit
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        </>
      )}

      {modalOpen && (
        <div
          className="fixed inset-0 z-50 bg-slate-950/50 backdrop-blur-xs flex items-center justify-center p-4"
          onClick={() => setModalOpen(false)}
        >
          <Card className="w-full max-w-md p-6 shadow-xl">
            <div
              className="flex items-center justify-between mb-4"
              onClick={(e) => e.stopPropagation()}
            >
              <h3 className="text-lg font-bold text-slate-900">
                {editing ? 'Edit Fuel Record' : 'Log Fuel Fill-Up'}
              </h3>
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                className="p-1 rounded-lg text-slate-400 hover:bg-slate-100"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <form
              onSubmit={handleSave}
              onClick={(e) => e.stopPropagation()}
              className="space-y-4"
            >
              <div>
                <label className={labelClass}>Recorded At</label>
                <input
                  type="datetime-local"
                  required
                  value={recordedAt}
                  onChange={(e) => setRecordedAt(e.target.value)}
                  className={inputClass}
                />
              </div>

              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className={labelClass}>Fuel Added (Litres)</label>
                  <input
                    type="number"
                    required
                    step="0.01"
                    min="0.1"
                    value={fuelAddedLitres}
                    onChange={(e) => setFuelAddedLitres(e.target.value)}
                    placeholder="42.5"
                    className={inputClass}
                  />
                </div>
                <div>
                  <label className={labelClass}>Odometer (km)</label>
                  <input
                    type="number"
                    required
                    step="0.1"
                    min="0"
                    value={odometerReading}
                    onChange={(e) => setOdometerReading(e.target.value)}
                    placeholder="84520"
                    className={inputClass}
                  />
                </div>
              </div>

              <label className="flex items-center gap-2.5 text-sm text-slate-700 cursor-pointer">
                <input
                  type="checkbox"
                  checked={fullTank}
                  onChange={(e) => setFullTank(e.target.checked)}
                  className="w-4 h-4 accent-amber-500"
                />
                Filled to full tank (used for km/L efficiency calculation)
              </label>

              <label className="flex items-center gap-2.5 text-xs text-slate-500 cursor-pointer">
                <input
                  type="checkbox"
                  checked={odometerOverride}
                  onChange={(e) => setOdometerOverride(e.target.checked)}
                  className="w-4 h-4 accent-amber-500"
                />
                Odometer replacement override (allow lower reading than previous)
              </label>

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  className={secondaryBtnClass}
                >
                  Cancel
                </button>
                <button type="submit" disabled={saving} className={primaryBtnClass}>
                  {saving ? 'Saving...' : editing ? 'Save Changes' : 'Save Record'}
                </button>
              </div>
            </form>
          </Card>
        </div>
      )}
    </div>
  );
}
