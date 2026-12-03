import React, { useCallback, useEffect, useState } from 'react';
import { Building2, Plus, Edit3, MapPin, Clock, X } from 'lucide-react';
import { schoolsApi } from '../api/endpoints';
import type { SchoolResponse } from '../types/api';
import {
  Badge,
  Card,
  EmptyState,
  ErrorBanner,
  PageHeader,
  Spinner,
  formatError,
  formatTime,
  inputClass,
  labelClass,
  primaryBtnClass,
  secondaryBtnClass,
} from '../components/ui';
import { useToast } from '../context/ToastContext';

export function AdminSchoolsPage() {
  const { notify } = useToast();
  const [schools, setSchools] = useState<SchoolResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<SchoolResponse | null>(null);
  const [name, setName] = useState('');
  const [address, setAddress] = useState('');
  const [latitude, setLatitude] = useState('');
  const [longitude, setLongitude] = useState('');
  const [startTime, setStartTime] = useState('07:30');
  const [endTime, setEndTime] = useState('13:30');
  const [active, setActive] = useState(true);
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setSchools(await schoolsApi.search());
    } catch (err) {
      setError(formatError(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const openCreate = () => {
    setEditing(null);
    setName('');
    setAddress('');
    setLatitude('');
    setLongitude('');
    setStartTime('07:30');
    setEndTime('13:30');
    setActive(true);
    setModalOpen(true);
  };

  const openEdit = (s: SchoolResponse) => {
    setEditing(s);
    setName(s.name);
    setAddress(s.address);
    setLatitude(s.latitude != null ? String(s.latitude) : '');
    setLongitude(s.longitude != null ? String(s.longitude) : '');
    setStartTime(s.defaultStartTime ? s.defaultStartTime.slice(0, 5) : '07:30');
    setEndTime(s.defaultEndTime ? s.defaultEndTime.slice(0, 5) : '13:30');
    setActive(s.active);
    setModalOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      const payload = {
        name,
        address,
        latitude: latitude ? Number(latitude) : null,
        longitude: longitude ? Number(longitude) : null,
        defaultStartTime: startTime ? `${startTime}:00` : null,
        defaultEndTime: endTime ? `${endTime}:00` : null,
      };
      if (editing) {
        await schoolsApi.update(editing.schoolId, { ...payload, active });
        notify('School updated.', 'success');
      } else {
        await schoolsApi.create(payload);
        notify('School added to directory.', 'success');
      }
      setModalOpen(false);
      await load();
    } catch (err) {
      notify(formatError(err), 'error');
    } finally {
      setSaving(false);
    }
  };

  if (loading) return <Spinner label="Loading schools..." />;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Schools Directory (Admin)"
        subtitle="Create and manage schools available for van discovery and route planning."
        actions={
          <button type="button" onClick={openCreate} className={primaryBtnClass}>
            <Plus className="w-4 h-4" />
            Add School
          </button>
        }
      />

      {error && <ErrorBanner message={error} onRetry={load} />}

      {schools.length === 0 ? (
        <EmptyState
          icon={<Building2 className="w-6 h-6" />}
          title="No schools yet"
          description="Add your first school so van owners and parents can link to it."
          action={
            <button type="button" onClick={openCreate} className={primaryBtnClass}>
              <Plus className="w-4 h-4" />
              Add First School
            </button>
          }
        />
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {schools.map((s) => (
            <Card key={s.schoolId} className="p-5 flex flex-col justify-between gap-4">
              <div>
                <div className="flex items-start justify-between gap-2">
                  <h3 className="font-bold text-slate-900">{s.name}</h3>
                  <Badge tone={s.active ? 'emerald' : 'slate'}>
                    {s.active ? 'Active' : 'Inactive'}
                  </Badge>
                </div>
                <div className="flex items-start gap-1.5 text-xs text-slate-500 mt-1.5">
                  <MapPin className="w-3.5 h-3.5 shrink-0 mt-0.5 text-slate-400" />
                  <span>{s.address}</span>
                </div>
                <div className="flex items-center gap-1.5 text-xs text-slate-500 mt-2">
                  <Clock className="w-3.5 h-3.5 text-slate-400" />
                  <span>
                    {formatTime(s.defaultStartTime)} – {formatTime(s.defaultEndTime)}
                  </span>
                </div>
                {s.latitude != null && s.longitude != null && (
                  <div className="text-[11px] text-slate-400 mt-1.5 font-mono">
                    {s.latitude}, {s.longitude}
                  </div>
                )}
              </div>

              <div className="flex items-center justify-between pt-3 border-t border-slate-100">
                <span className="text-xs text-slate-400">ID #{s.schoolId}</span>
                <button
                  type="button"
                  onClick={() => openEdit(s)}
                  className="inline-flex items-center gap-1.5 text-xs font-semibold text-amber-600 hover:text-amber-700 cursor-pointer"
                >
                  <Edit3 className="w-3.5 h-3.5" />
                  Edit
                </button>
              </div>
            </Card>
          ))}
        </div>
      )}

      {modalOpen && (
        <div
          className="fixed inset-0 z-50 bg-slate-950/50 backdrop-blur-xs flex items-center justify-center p-4"
          onClick={() => setModalOpen(false)}
        >
          <Card className="w-full max-w-lg p-6 shadow-xl">
            <div
              className="flex items-center justify-between mb-4"
              onClick={(e) => e.stopPropagation()}
            >
              <h3 className="text-lg font-bold text-slate-900">
                {editing ? 'Edit School' : 'Add School'}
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
              onSubmit={handleSave}
              onClick={(e) => e.stopPropagation()}
              className="space-y-4"
            >
              <div>
                <label className={labelClass}>School Name</label>
                <input
                  required
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="Royal College Colombo"
                  className={inputClass}
                />
              </div>
              <div>
                <label className={labelClass}>Address</label>
                <input
                  required
                  value={address}
                  onChange={(e) => setAddress(e.target.value)}
                  placeholder="Rajakeeya Mawatha, Colombo 07"
                  className={inputClass}
                />
              </div>
              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className={labelClass}>Latitude</label>
                  <input
                    type="number"
                    step="any"
                    value={latitude}
                    onChange={(e) => setLatitude(e.target.value)}
                    placeholder="6.9045"
                    className={inputClass}
                  />
                </div>
                <div>
                  <label className={labelClass}>Longitude</label>
                  <input
                    type="number"
                    step="any"
                    value={longitude}
                    onChange={(e) => setLongitude(e.target.value)}
                    placeholder="79.8612"
                    className={inputClass}
                  />
                </div>
              </div>
              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className={labelClass}>Default Start Time</label>
                  <input
                    type="time"
                    value={startTime}
                    onChange={(e) => setStartTime(e.target.value)}
                    className={inputClass}
                  />
                </div>
                <div>
                  <label className={labelClass}>Default End Time</label>
                  <input
                    type="time"
                    value={endTime}
                    onChange={(e) => setEndTime(e.target.value)}
                    className={inputClass}
                  />
                </div>
              </div>

              {editing && (
                <label className="flex items-center gap-2 text-sm text-slate-700 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={active}
                    onChange={(e) => setActive(e.target.checked)}
                    className="w-4 h-4 accent-amber-500"
                  />
                  Active school
                </label>
              )}

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  className={secondaryBtnClass}
                >
                  Cancel
                </button>
                <button type="submit" disabled={saving} className={primaryBtnClass}>
                  {saving ? 'Saving...' : editing ? 'Save Changes' : 'Create School'}
                </button>
              </div>
            </form>
          </Card>
        </div>
      )}
    </div>
  );
}
