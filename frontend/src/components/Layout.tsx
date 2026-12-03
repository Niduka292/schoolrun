import React, { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  Bus,
  Compass,
  CalendarCheck,
  Truck,
  Map as MapIcon,
  Navigation,
  Fuel,
  Bell,
  Building2,
  User,
  LogOut,
  Menu,
  X,
  LogIn,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { notificationsApi } from '../api/endpoints';
import { Badge } from './ui';

export function Layout() {
  const { user, isAuthenticated, hasRole, logout } = useAuth();
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);

  const isOps = hasRole('VAN_OWNER', 'DRIVER', 'ADMIN');
  const isPassenger = hasRole('PASSENGER');
  const isAdmin = hasRole('ADMIN');

  useEffect(() => {
    if (!isAuthenticated || !isOps) {
      setUnreadCount(0);
      return;
    }
    let cancelled = false;
    notificationsApi
      .list()
      .then((list) => {
        if (!cancelled) {
          setUnreadCount(list.filter((n) => !n.reviewed).length);
        }
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [isAuthenticated, isOps]);

  const handleLogout = async () => {
    await logout();
    navigate('/discover');
  };

  const navItems: {
    to: string;
    label: string;
    icon: React.ReactNode;
    badge?: number;
    show: boolean;
  }[] = [
    {
      to: '/discover',
      label: 'Discover Vans',
      icon: <Compass className="w-4 h-4" />,
      show: true,
    },
    {
      to: '/passenger',
      label: 'My Travel',
      icon: <CalendarCheck className="w-4 h-4" />,
      show: isPassenger,
    },
    {
      to: '/vehicles',
      label: 'Fleet & Vehicles',
      icon: <Truck className="w-4 h-4" />,
      show: isOps,
    },
    {
      to: '/routes',
      label: 'Routes & Planner',
      icon: <MapIcon className="w-4 h-4" />,
      show: isOps,
    },
    {
      to: '/trips',
      label: 'Live Trips',
      icon: <Navigation className="w-4 h-4" />,
      show: isOps,
    },
    {
      to: '/fuel',
      label: 'Fuel & Efficiency',
      icon: <Fuel className="w-4 h-4" />,
      show: isOps,
    },
    {
      to: '/notifications',
      label: 'Notifications',
      icon: <Bell className="w-4 h-4" />,
      badge: unreadCount > 0 ? unreadCount : undefined,
      show: isOps,
    },
    {
      to: '/admin/schools',
      label: 'Schools Admin',
      icon: <Building2 className="w-4 h-4" />,
      show: isAdmin,
    },
    {
      to: '/profile',
      label: 'Account',
      icon: <User className="w-4 h-4" />,
      show: isAuthenticated,
    },
  ];

  const visibleItems = navItems.filter((item) => item.show);

  return (
    <div className="min-h-screen flex bg-slate-50 text-slate-900">
      {/* Desktop Sidebar */}
      <aside className="hidden lg:flex lg:flex-col lg:w-64 bg-slate-900 text-slate-200 shrink-0 sticky top-0 h-screen">
        <Link to="/discover" className="flex items-center gap-3 px-5 py-5 border-b border-slate-800">
          <div className="w-9 h-9 rounded-xl bg-amber-500 text-slate-950 flex items-center justify-center shadow-sm">
            <Bus className="w-5 h-5" />
          </div>
          <div>
            <div className="text-base font-extrabold tracking-tight text-white leading-none">
              SchoolRun
            </div>
            <div className="text-[11px] text-slate-400 mt-0.5">Transport Operations</div>
          </div>
        </Link>

        <nav className="flex-1 overflow-y-auto px-3 py-4 space-y-1">
          {visibleItems.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              className={({ isActive }) =>
                `flex items-center justify-between gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
                  isActive
                    ? 'bg-amber-500 text-slate-950 shadow-xs'
                    : 'text-slate-300 hover:bg-slate-800 hover:text-white'
                }`
              }
            >
              <span className="flex items-center gap-3">
                {item.icon}
                {item.label}
              </span>
              {item.badge !== undefined && (
                <span className="rounded-full bg-rose-500 px-2 py-0.5 text-[11px] font-bold text-white">
                  {item.badge}
                </span>
              )}
            </NavLink>
          ))}
        </nav>

        <div className="p-4 border-t border-slate-800">
          {isAuthenticated && user ? (
            <div className="space-y-3">
              <div className="flex items-center gap-3">
                <div className="w-9 h-9 rounded-full bg-slate-800 border border-slate-700 flex items-center justify-center text-xs font-bold text-amber-400">
                  {user.firstName[0]}
                  {user.lastName[0]}
                </div>
                <div className="min-w-0 flex-1">
                  <div className="text-sm font-semibold text-white truncate">
                    {user.firstName} {user.lastName}
                  </div>
                  <div className="text-xs text-slate-400 truncate">{user.email}</div>
                </div>
              </div>
              <div className="flex flex-wrap gap-1">
                {user.roles.map((r) => (
                  <span
                    key={r}
                    className="rounded-md bg-slate-800 px-1.5 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-amber-300"
                  >
                    {r.replace('_', ' ')}
                  </span>
                ))}
              </div>
              <button
                type="button"
                onClick={handleLogout}
                className="w-full flex items-center justify-center gap-2 rounded-xl border border-slate-700 bg-slate-800/70 px-3 py-2 text-xs font-semibold text-slate-200 hover:bg-slate-800 hover:text-white transition cursor-pointer"
              >
                <LogOut className="w-3.5 h-3.5" />
                Sign out
              </button>
            </div>
          ) : (
            <Link
              to="/auth"
              className="w-full flex items-center justify-center gap-2 rounded-xl bg-amber-500 px-3.5 py-2.5 text-sm font-semibold text-slate-950 hover:bg-amber-400 transition"
            >
              <LogIn className="w-4 h-4" />
              Sign In / Register
            </Link>
          )}
        </div>
      </aside>

      {/* Main Content */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Mobile Header */}
        <header className="lg:hidden sticky top-0 z-30 flex items-center justify-between bg-slate-900 text-white px-4 py-3 shadow-sm">
          <Link to="/discover" className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-lg bg-amber-500 text-slate-950 flex items-center justify-center">
              <Bus className="w-4 h-4" />
            </div>
            <span className="font-extrabold tracking-tight">SchoolRun</span>
          </Link>
          <div className="flex items-center gap-2">
            {isAuthenticated && user && (
              <Badge tone="amber" className="hidden sm:inline-flex">
                {user.firstName}
              </Badge>
            )}
            <button
              type="button"
              onClick={() => setMobileOpen((o) => !o)}
              className="p-2 rounded-lg text-slate-200 hover:bg-slate-800"
              aria-label="Toggle Menu"
            >
              {mobileOpen ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
            </button>
          </div>
        </header>

        {/* Mobile Nav Drawer */}
        {mobileOpen && (
          <div className="lg:hidden fixed inset-0 z-40 bg-slate-950/60" onClick={() => setMobileOpen(false)}>
            <div
              className="w-72 max-w-[85vw] bg-slate-900 text-slate-200 h-full p-4 flex flex-col"
              onClick={(e) => e.stopPropagation()}
            >
              <div className="flex items-center justify-between pb-4 border-b border-slate-800">
                <span className="font-bold text-white">Navigation</span>
                <button
                  type="button"
                  onClick={() => setMobileOpen(false)}
                  className="p-1 text-slate-400 hover:text-white"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
              <nav className="flex-1 py-4 space-y-1 overflow-y-auto">
                {visibleItems.map((item) => (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    onClick={() => setMobileOpen(false)}
                    className={({ isActive }) =>
                      `flex items-center justify-between gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium ${
                        isActive
                          ? 'bg-amber-500 text-slate-950'
                          : 'text-slate-300 hover:bg-slate-800'
                      }`
                    }
                  >
                    <span className="flex items-center gap-3">
                      {item.icon}
                      {item.label}
                    </span>
                    {item.badge !== undefined && (
                      <span className="rounded-full bg-rose-500 px-2 py-0.5 text-[11px] font-bold text-white">
                        {item.badge}
                      </span>
                    )}
                  </NavLink>
                ))}
              </nav>
              <div className="pt-3 border-t border-slate-800">
                {isAuthenticated ? (
                  <button
                    type="button"
                    onClick={() => {
                      setMobileOpen(false);
                      handleLogout();
                    }}
                    className="w-full flex items-center justify-center gap-2 rounded-xl border border-slate-700 px-3 py-2 text-xs font-semibold text-slate-200"
                  >
                    <LogOut className="w-4 h-4" />
                    Sign out
                  </button>
                ) : (
                  <Link
                    to="/auth"
                    onClick={() => setMobileOpen(false)}
                    className="w-full flex items-center justify-center gap-2 rounded-xl bg-amber-500 px-3 py-2.5 text-sm font-semibold text-slate-950"
                  >
                    <LogIn className="w-4 h-4" />
                    Sign In / Register
                  </Link>
                )}
              </div>
            </div>
          </div>
        )}

        <main className="flex-1 p-4 sm:p-6 lg:p-8 max-w-7xl w-full mx-auto">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
