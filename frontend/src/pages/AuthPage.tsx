import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Bus, Check } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import type { Role } from '../types/api';
import {
  Card,
  ErrorBanner,
  formatError,
  inputClass,
  labelClass,
  primaryBtnClass,
} from '../components/ui';

const ROLE_OPTIONS: { value: Role; label: string; desc: string }[] = [
  { value: 'PASSENGER', label: 'Passenger / Parent', desc: 'Manage pickup info & daily travel' },
  { value: 'VAN_OWNER', label: 'Van Owner', desc: 'Manage vehicles, routes, passengers & fuel' },
  { value: 'DRIVER', label: 'Driver', desc: 'Run daily trips & view notifications' },
  { value: 'ADMIN', label: 'Admin', desc: 'Manage schools & system directory' },
];

export function AuthPage() {
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const { login, register } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [phoneNumber, setPhoneNumber] = useState('');
  const [roles, setRoles] = useState<Role[]>(['PASSENGER']);

  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const toggleRole = (role: Role) => {
    setRoles((prev) =>
      prev.includes(role)
        ? prev.length > 1
          ? prev.filter((r) => r !== role)
          : prev
        : [...prev, role]
    );
  };

  const redirectForRoles = (userRoles: Role[]) => {
    if (userRoles.includes('VAN_OWNER') || userRoles.includes('DRIVER')) {
      navigate('/vehicles');
    } else if (userRoles.includes('PASSENGER')) {
      navigate('/passenger');
    } else if (userRoles.includes('ADMIN')) {
      navigate('/admin/schools');
    } else {
      navigate('/discover');
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      if (mode === 'login') {
        const user = await login({ email, password });
        notify(`Welcome back, ${user.firstName}!`, 'success');
        redirectForRoles(user.roles);
      } else {
        const user = await register({
          firstName,
          lastName,
          email,
          phoneNumber,
          password,
          roles,
        });
        notify(`Account created for ${user.firstName}!`, 'success');
        redirectForRoles(user.roles);
      }
    } catch (err) {
      setError(formatError(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="max-w-lg mx-auto py-6">
      <div className="text-center mb-6">
        <div className="w-12 h-12 rounded-2xl bg-amber-500 text-slate-950 flex items-center justify-center mx-auto shadow-sm mb-3">
          <Bus className="w-6 h-6" />
        </div>
        <h1 className="text-2xl font-extrabold text-slate-900">
          {mode === 'login' ? 'Sign in to SchoolRun' : 'Create your SchoolRun account'}
        </h1>
        <p className="text-sm text-slate-500 mt-1">
          {mode === 'login'
            ? 'Access your daily travel schedule, fleet, or trip runner.'
            : 'Choose one or more roles to get started.'}
        </p>
      </div>

      <Card className="p-6 sm:p-8">
        <div className="grid grid-cols-2 rounded-xl bg-slate-100 p-1 mb-6">
          <button
            type="button"
            onClick={() => {
              setMode('login');
              setError(null);
            }}
            className={`rounded-lg py-2 text-sm font-semibold transition cursor-pointer ${
              mode === 'login'
                ? 'bg-white text-slate-900 shadow-xs'
                : 'text-slate-500 hover:text-slate-700'
            }`}
          >
            Sign In
          </button>
          <button
            type="button"
            onClick={() => {
              setMode('register');
              setError(null);
            }}
            className={`rounded-lg py-2 text-sm font-semibold transition cursor-pointer ${
              mode === 'register'
                ? 'bg-white text-slate-900 shadow-xs'
                : 'text-slate-500 hover:text-slate-700'
            }`}
          >
            Register
          </button>
        </div>

        {error && (
          <div className="mb-4">
            <ErrorBanner message={error} />
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          {mode === 'register' && (
            <>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className={labelClass}>First Name</label>
                  <input
                    required
                    value={firstName}
                    onChange={(e) => setFirstName(e.target.value)}
                    placeholder="Nimal"
                    className={inputClass}
                  />
                </div>
                <div>
                  <label className={labelClass}>Last Name</label>
                  <input
                    required
                    value={lastName}
                    onChange={(e) => setLastName(e.target.value)}
                    placeholder="Perera"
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
                  placeholder="+94 77 123 4567"
                  className={inputClass}
                />
              </div>
            </>
          )}

          <div>
            <label className={labelClass}>Email Address</label>
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
              className={inputClass}
            />
          </div>

          <div>
            <label className={labelClass}>Password</label>
            <input
              type="password"
              required
              minLength={mode === 'register' ? 8 : 1}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder={mode === 'register' ? 'At least 8 characters' : '••••••••'}
              className={inputClass}
            />
          </div>

          {mode === 'register' && (
            <div>
              <label className={labelClass}>Account Roles</label>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                {ROLE_OPTIONS.map((opt) => {
                  const selected = roles.includes(opt.value);
                  return (
                    <button
                      key={opt.value}
                      type="button"
                      onClick={() => toggleRole(opt.value)}
                      className={`text-left rounded-xl border p-3 transition cursor-pointer ${
                        selected
                          ? 'border-amber-500 bg-amber-50/70'
                          : 'border-slate-200 hover:border-slate-300'
                      }`}
                    >
                      <div className="flex items-center justify-between">
                        <span className="text-sm font-semibold text-slate-900">{opt.label}</span>
                        <span
                          className={`w-4 h-4 rounded-md flex items-center justify-center ${
                            selected ? 'bg-amber-500 text-slate-950' : 'border border-slate-300'
                          }`}
                        >
                          {selected && <Check className="w-3 h-3" />}
                        </span>
                      </div>
                      <p className="text-xs text-slate-500 mt-1">{opt.desc}</p>
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          <button type="submit" disabled={submitting} className={`${primaryBtnClass} w-full mt-2`}>
            {submitting
              ? mode === 'login'
                ? 'Signing in...'
                : 'Creating account...'
              : mode === 'login'
              ? 'Sign In'
              : 'Create Account'}
          </button>
        </form>
      </Card>
    </div>
  );
}
