import React, { useState } from 'react';
import { Save } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import {
  Badge,
  Card,
  ErrorBanner,
  PageHeader,
  formatDateTime,
  formatError,
  inputClass,
  labelClass,
  primaryBtnClass,
} from '../components/ui';

export function ProfilePage() {
  const { user, updateProfile } = useAuth();
  const { notify } = useToast();

  const [firstName, setFirstName] = useState(user?.firstName || '');
  const [lastName, setLastName] = useState(user?.lastName || '');
  const [phoneNumber, setPhoneNumber] = useState(user?.phoneNumber || '');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!user) return null;

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      await updateProfile({ firstName, lastName, phoneNumber });
      notify('Account details updated.', 'success');
    } catch (err) {
      setError(formatError(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="max-w-2xl space-y-6">
      <PageHeader
        title="Account Settings"
        subtitle="Manage your SchoolRun user profile and view your assigned roles."
      />

      {error && <ErrorBanner message={error} />}

      <Card className="p-6 space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3 pb-4 border-b border-slate-100">
          <div>
            <div className="text-sm font-semibold text-slate-900">{user.email}</div>
            <div className="text-xs text-slate-500">
              User ID #{user.userId} · Joined {formatDateTime(user.createdAt)}
            </div>
          </div>
          <div className="flex items-center gap-1.5 flex-wrap">
            <Badge tone={user.accountStatus === 'ACTIVE' ? 'emerald' : 'rose'}>
              {user.accountStatus}
            </Badge>
            {user.roles.map((r) => (
              <Badge key={r} tone="amber">
                {r}
              </Badge>
            ))}
          </div>
        </div>

        <form onSubmit={handleSave} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className={labelClass}>First Name</label>
              <input
                required
                value={firstName}
                onChange={(e) => setFirstName(e.target.value)}
                className={inputClass}
              />
            </div>
            <div>
              <label className={labelClass}>Last Name</label>
              <input
                required
                value={lastName}
                onChange={(e) => setLastName(e.target.value)}
                className={inputClass}
              />
            </div>
          </div>

          <div>
            <label className={labelClass}>Phone Number</label>
            <input
              required
              value={phoneNumber}
              onChange={(e) => setPhoneNumber(e.target.value)}
              className={inputClass}
            />
          </div>

          <button type="submit" disabled={saving} className={primaryBtnClass}>
            <Save className="w-4 h-4" />
            {saving ? 'Saving...' : 'Save Changes'}
          </button>
        </form>
      </Card>
    </div>
  );
}
