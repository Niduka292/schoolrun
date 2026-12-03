import React, { useCallback, useEffect, useState } from 'react';
import { Bell, CheckCircle2, RefreshCw } from 'lucide-react';
import { notificationsApi } from '../api/endpoints';
import type { DriverNotificationResponse } from '../types/api';
import {
  Badge,
  Card,
  EmptyState,
  ErrorBanner,
  PageHeader,
  Spinner,
  formatDateTime,
  formatError,
  secondaryBtnClass,
} from '../components/ui';
import { useToast } from '../context/ToastContext';

export function NotificationsPage() {
  const { notify } = useToast();
  const [items, setItems] = useState<DriverNotificationResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setItems(await notificationsApi.list());
    } catch (err) {
      setError(formatError(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const handleReview = async (id: string) => {
    try {
      const updated = await notificationsApi.markReviewed(id);
      setItems((prev) => prev.map((n) => (n.notificationId === id ? updated : n)));
      notify('Notification marked as reviewed.', 'success');
    } catch (err) {
      notify(formatError(err), 'error');
    }
  };

  if (loading) return <Spinner label="Loading notifications..." />;

  return (
    <div className="space-y-6 max-w-3xl">
      <PageHeader
        title="Driver Notifications"
        subtitle="Alerts when passengers change their daily travel status after a trip has already been confirmed."
        actions={
          <button type="button" onClick={load} className={secondaryBtnClass}>
            <RefreshCw className="w-4 h-4" />
            Refresh
          </button>
        }
      />

      {error && <ErrorBanner message={error} onRetry={load} />}

      {items.length === 0 ? (
        <EmptyState
          icon={<Bell className="w-6 h-6" />}
          title="All caught up"
          description="No late-change notifications have been triggered for your trips."
        />
      ) : (
        <div className="space-y-3">
          {items.map((n) => (
            <Card
              key={n.notificationId}
              className={`p-5 transition ${
                n.reviewed ? 'opacity-70 bg-slate-50' : 'border-amber-300 bg-amber-50/40'
              }`}
            >
              <div className="flex flex-col sm:flex-row sm:items-start justify-between gap-3">
                <div className="space-y-1.5">
                  <div className="flex items-center gap-2 flex-wrap">
                    <Badge tone={n.tripType === 'MORNING' ? 'emerald' : 'indigo'}>
                      {n.tripType}
                    </Badge>
                    <Badge tone="slate">{n.travelDate}</Badge>
                    <Badge tone={n.reviewed ? 'slate' : 'amber'}>
                      {n.reviewed ? 'Reviewed' : 'Action Needed'}
                    </Badge>
                  </div>
                  <p className="text-sm font-medium text-slate-900">{n.message}</p>
                  <div className="text-xs text-slate-500">
                    Trip #{n.tripId} · Vehicle #{n.vehicleId} · Passenger #{n.passengerId} ·{' '}
                    {formatDateTime(n.createdAt)}
                  </div>
                </div>

                {!n.reviewed && (
                  <button
                    type="button"
                    onClick={() => handleReview(n.notificationId)}
                    className={`${secondaryBtnClass} shrink-0`}
                  >
                    <CheckCircle2 className="w-4 h-4 text-emerald-600" />
                    Mark Reviewed
                  </button>
                )}
              </div>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
}
