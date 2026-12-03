import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { ToastProvider } from './context/ToastContext';
import { Layout } from './components/Layout';
import { Spinner } from './components/ui';
import type { Role } from './types/api';

import { DiscoveryPage } from './pages/DiscoveryPage';
import { AuthPage } from './pages/AuthPage';
import { ProfilePage } from './pages/ProfilePage';
import { PassengerDashboardPage } from './pages/PassengerDashboardPage';
import { VehiclesPage } from './pages/VehiclesPage';
import { RoutesPage } from './pages/RoutesPage';
import { TripsPage } from './pages/TripsPage';
import { FuelPage } from './pages/FuelPage';
import { NotificationsPage } from './pages/NotificationsPage';
import { AdminSchoolsPage } from './pages/AdminSchoolsPage';

function ProtectedRoute({
  children,
  roles,
}: {
  children: React.ReactNode;
  roles?: Role[];
}) {
  const { isAuthenticated, loading, hasRole } = useAuth();
  if (loading) return <Spinner label="Checking session..." />;
  if (!isAuthenticated) return <Navigate to="/auth" replace />;
  if (roles && !hasRole(...roles)) return <Navigate to="/discover" replace />;
  return <>{children}</>;
}

export function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <ToastProvider>
          <Routes>
            <Route element={<Layout />}>
              <Route path="/" element={<Navigate to="/discover" replace />} />
              <Route path="/discover" element={<DiscoveryPage />} />
              <Route path="/auth" element={<AuthPage />} />

              <Route
                path="/profile"
                element={
                  <ProtectedRoute>
                    <ProfilePage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/passenger"
                element={
                  <ProtectedRoute roles={['PASSENGER']}>
                    <PassengerDashboardPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/vehicles"
                element={
                  <ProtectedRoute roles={['VAN_OWNER', 'DRIVER', 'ADMIN']}>
                    <VehiclesPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/routes"
                element={
                  <ProtectedRoute roles={['VAN_OWNER', 'DRIVER', 'ADMIN']}>
                    <RoutesPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/trips"
                element={
                  <ProtectedRoute roles={['VAN_OWNER', 'DRIVER', 'ADMIN']}>
                    <TripsPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/fuel"
                element={
                  <ProtectedRoute roles={['VAN_OWNER', 'DRIVER', 'ADMIN']}>
                    <FuelPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/notifications"
                element={
                  <ProtectedRoute roles={['VAN_OWNER', 'DRIVER', 'ADMIN']}>
                    <NotificationsPage />
                  </ProtectedRoute>
                }
              />

              <Route
                path="/admin/schools"
                element={
                  <ProtectedRoute roles={['ADMIN']}>
                    <AdminSchoolsPage />
                  </ProtectedRoute>
                }
              />

              <Route path="*" element={<Navigate to="/discover" replace />} />
            </Route>
          </Routes>
        </ToastProvider>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
