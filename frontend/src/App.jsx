import { useEffect, useMemo, useRef, useState } from 'react';
import { HashRouter, Routes, Route, NavLink, Navigate, useNavigate, useLocation, Link, useSearchParams } from 'react-router-dom';
import { apiGet, apiPost, apiPut, apiPatch, getSession, setSession, clearSession, authHeaders, oauthLogin, checkSessionExpiry, touchSession, uploadCsv } from './api';
import { AtRiskBySeverityChart, RiskEvaluationTrendChart, InterventionEffectivenessChart } from './charts';

function downloadReport(id, format) {
  fetch(`/api/v1/reports/${id}/export?format=${format}`, {
    headers: authHeaders(`/api/v1/reports/${id}/export`),
  })
    .then((r) => r.blob())
    .then((blob) => {
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `compliance-report-${id}.${format === 'pdf' ? 'pdf' : format}`;
      a.click();
      URL.revokeObjectURL(url);
    });
}

function useLoad(fn, deps = []) {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const reload = () => {
    setLoading(true);
    setError('');
    fn().then(setData).catch((e) => setError(e.message)).finally(() => setLoading(false));
  };
  useEffect(reload, deps);
  return { data, error, loading, reload };
}

function fmtActions(actions) {
  if (!actions || typeof actions !== 'object') return '—';
  const ints = actions.recommendedInterventions || [];
  return ints.length ? ints.join(', ') : '—';
}

function valuesForSearch(value) {
  const parts = [];
  const walk = (v) => {
    if (v == null) return;
    if (typeof v === 'object') {
      if (Array.isArray(v)) v.forEach(walk);
      else Object.values(v).forEach(walk);
    } else {
      parts.push(String(v));
    }
  };
  walk(value);
  return parts.join(' ').toLowerCase();
}

function filterBySearch(rows, query) {
  if (!rows?.length) return [];
  const q = query.trim().toLowerCase();
  if (!q) return rows;
  return rows.filter((row) => valuesForSearch(row).includes(q));
}

const TABLE_PAGE_SIZE = 100;

function useTableView(rows, pageSize = TABLE_PAGE_SIZE) {
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(1);
  const filtered = useMemo(() => filterBySearch(rows, query), [rows, query]);
  const total = rows?.length ?? 0;
  const count = filtered.length;
  const totalPages = Math.max(1, Math.ceil(count / pageSize));

  useEffect(() => {
    setPage(1);
  }, [query, total]);

  useEffect(() => {
    if (page > totalPages) setPage(totalPages);
  }, [page, totalPages]);

  const paged = useMemo(() => {
    const start = (page - 1) * pageSize;
    return filtered.slice(start, start + pageSize);
  }, [filtered, page, pageSize]);

  const rangeStart = count === 0 ? 0 : (page - 1) * pageSize + 1;
  const rangeEnd = Math.min(page * pageSize, count);

  return {
    query,
    setQuery,
    filtered,
    paged,
    total,
    count,
    page,
    setPage,
    totalPages,
    pageSize,
    rangeStart,
    rangeEnd,
  };
}

function employeeSearchText(employee) {
  return [employee.fullName, employee.employeeNumber, employee.department, employee.roleId]
    .filter(Boolean)
    .join(' ')
    .toLowerCase();
}

function rankEmployeeSearch(employee, query) {
  const q = query.trim().toLowerCase();
  if (!q) return 0;
  const name = (employee.fullName || '').toLowerCase();
  const num = (employee.employeeNumber || '').toLowerCase();
  if (num === q || name === q) return 0;
  if (num.startsWith(q) || name.startsWith(q)) return 1;
  if (name.includes(q) || num.includes(q)) return 2;
  return 3;
}

/** Searchable employee picker for intervention assignment and similar forms. */
function EmployeeSearchSelect({ value, onChange, cohortDepartment, placeholder }) {
  const { data: employees, loading, error } = useLoad(() => apiGet('/api/v1/employees'));
  const { data: atRisk } = useLoad(() => apiGet('/api/v1/risk/at-risk'), []);
  const [query, setQuery] = useState('');
  const [open, setOpen] = useState(false);
  const [focusIndex, setFocusIndex] = useState(0);
  const rootRef = useRef(null);

  const atRiskByEmployeeId = useMemo(() => {
    const map = new Map();
    (atRisk || []).forEach((r) => map.set(String(r.employeeId), r.riskLevel));
    return map;
  }, [atRisk]);

  const assignable = useMemo(() => {
    let list = (employees || []).filter((e) => e.status === 'ACTIVE');
    if (cohortDepartment) {
      list = list.filter((e) => (e.department || '').toLowerCase() === cohortDepartment.toLowerCase());
    }
    const q = query.trim().toLowerCase();
    if (!q) {
      return [...list].sort((a, b) => {
        const aRisk = atRiskByEmployeeId.has(String(a.id)) ? 0 : 1;
        const bRisk = atRiskByEmployeeId.has(String(b.id)) ? 0 : 1;
        if (aRisk !== bRisk) return aRisk - bRisk;
        return (a.fullName || '').localeCompare(b.fullName || '');
      });
    }
    return list
      .filter((e) => employeeSearchText(e).includes(q))
      .sort((a, b) => rankEmployeeSearch(a, q) - rankEmployeeSearch(b, q) || (a.fullName || '').localeCompare(b.fullName || ''));
  }, [employees, cohortDepartment, query, atRiskByEmployeeId]);

  const options = useMemo(() => assignable.slice(0, 12), [assignable]);
  const selected = (employees || []).find((e) => String(e.id) === String(value));

  useEffect(() => {
    setFocusIndex(0);
  }, [query, options.length]);

  useEffect(() => {
    const onDocClick = (e) => {
      if (rootRef.current && !rootRef.current.contains(e.target)) setOpen(false);
    };
    document.addEventListener('mousedown', onDocClick);
    return () => document.removeEventListener('mousedown', onDocClick);
  }, []);

  const pick = (employee) => {
    onChange(String(employee.id), employee);
    setQuery('');
    setOpen(false);
  };

  const onKeyDown = (e) => {
    if (!open && (e.key === 'ArrowDown' || e.key === 'Enter')) {
      setOpen(true);
      return;
    }
    if (!open) return;
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setFocusIndex((i) => Math.min(i + 1, Math.max(options.length - 1, 0)));
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setFocusIndex((i) => Math.max(i - 1, 0));
    } else if (e.key === 'Enter' && options[focusIndex]) {
      e.preventDefault();
      pick(options[focusIndex]);
    } else if (e.key === 'Escape') {
      setOpen(false);
    }
  };

  const displayValue = open
    ? query
    : (selected
      ? `${selected.fullName} (${selected.employeeNumber})`
      : '');

  return (
    <div className="employee-picker" ref={rootRef}>
      <input
        type="search"
        className="employee-picker-input"
        placeholder={placeholder || 'Search by name, employee number, or department…'}
        value={displayValue}
        onChange={(e) => { setQuery(e.target.value); setOpen(true); }}
        onFocus={() => setOpen(true)}
        onKeyDown={onKeyDown}
        autoComplete="off"
        aria-autocomplete="list"
        aria-expanded={open}
      />
      {loading && <p className="employee-picker-hint">Loading employees…</p>}
      {error && <p className="status err">{error}</p>}
      {open && !loading && !error && (
        <div className="employee-picker-dropdown" role="listbox">
          {options.length === 0 ? (
            <p className="employee-picker-hint" style={{ padding: '0.75rem' }}>No matching active employees</p>
          ) : options.map((e, idx) => {
            const risk = atRiskByEmployeeId.get(String(e.id));
            return (
              <button
                key={e.id}
                type="button"
                role="option"
                className={`employee-picker-option${idx === focusIndex ? ' focused' : ''}`}
                onMouseEnter={() => setFocusIndex(idx)}
                onClick={() => pick(e)}
              >
                <span>
                  {e.fullName}
                  {risk && <span className="employee-picker-badge">AT-RISK {risk}</span>}
                </span>
                <span className="meta">{e.employeeNumber} · {e.department || 'No dept'} · {e.roleId}</span>
              </button>
            );
          })}
        </div>
      )}
      {selected && !open && (
        <p className="employee-picker-hint">
          Selected: {selected.fullName} · {selected.employeeNumber} · {selected.department || '—'}
          {atRiskByEmployeeId.get(String(selected.id)) && (
            <span className="employee-picker-badge"> · {atRiskByEmployeeId.get(String(selected.id))} risk</span>
          )}
        </p>
      )}
    </div>
  );
}

function TableSearchBar({ query, setQuery, total, filteredCount, placeholder = 'Search records…' }) {
  return (
    <div className="table-toolbar">
      <input
        type="search"
        className="search-input"
        placeholder={placeholder}
        value={query}
        onChange={(e) => setQuery(e.target.value)}
      />
      <span className="search-count">
        {filteredCount === total ? `${total} record${total === 1 ? '' : 's'}` : `${filteredCount} of ${total} records`}
      </span>
    </div>
  );
}

function TableEmptyRow({ colSpan, filteredCount, total, query }) {
  if (filteredCount > 0 || total === 0) return null;
  return (
    <tr>
      <td colSpan={colSpan} className="table-empty">
        No records match &ldquo;{query}&rdquo;
      </td>
    </tr>
  );
}

function TablePagination({ page, setPage, totalPages, rangeStart, rangeEnd, count }) {
  if (count === 0) return null;
  return (
    <div className="table-pagination">
      <span className="search-count">
        Showing {rangeStart}–{rangeEnd} of {count} (page size {TABLE_PAGE_SIZE})
      </span>
      <div className="pagination-actions">
        <button type="button" className="btn secondary" disabled={page <= 1} onClick={() => setPage(page - 1)}>
          Previous
        </button>
        <span className="search-count">Page {page} of {totalPages}</span>
        <button type="button" className="btn secondary" disabled={page >= totalPages} onClick={() => setPage(page + 1)}>
          Next
        </button>
      </div>
    </div>
  );
}

function NotificationBell() {
  const session = getSession();
  const [count, setCount] = useState(0);
  const [items, setItems] = useState([]);
  const [open, setOpen] = useState(false);

  const load = () => {
    if (!session?.role) return;
    apiGet('/api/v1/notifications/unread-count').then((r) => setCount(r.count)).catch(() => {});
    apiGet('/api/v1/notifications?unreadOnly=true').then(setItems).catch(() => {});
  };

  useEffect(load, [session?.role]);

  const markRead = (id) => {
    apiPatch(`/api/v1/notifications/${id}/read`, {}).then(load);
  };

  if (!session || session.role === 'INTEGRATOR') return null;

  return (
    <div style={{ position: 'relative', marginLeft: 'auto' }}>
      <button type="button" className="btn secondary" onClick={() => { setOpen(!open); load(); }}>
        Notifications {count > 0 ? `(${count})` : ''}
      </button>
      {open && (
        <div className="card" style={{ position: 'absolute', right: 0, top: '2.5rem', width: 320, zIndex: 10, maxHeight: 300, overflow: 'auto' }}>
          {items.length === 0 ? <p className="hint">No unread notifications</p> : items.map((n) => (
            <div key={n.id} style={{ borderBottom: '1px solid var(--border)', padding: '0.5rem 0' }}>
              <strong>{n.title}</strong>
              <p style={{ margin: '0.25rem 0', fontSize: '0.8rem' }}>{n.message}</p>
              <button type="button" className="btn secondary" style={{ fontSize: '0.75rem' }} onClick={() => markRead(n.id)}>Mark read</button>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

function Layout({ children }) {
  const session = getSession();
  const nav = getNavForRole();
  const navigate = useNavigate();

  useEffect(() => {
    touchSession();
    const timer = setInterval(() => checkSessionExpiry(), 60000);
    const onActivity = () => touchSession();
    window.addEventListener('click', onActivity);
    window.addEventListener('keydown', onActivity);
    return () => {
      clearInterval(timer);
      window.removeEventListener('click', onActivity);
      window.removeEventListener('keydown', onActivity);
    };
  }, []);

  const logout = () => {
    clearSession();
    navigate('/login', { replace: true });
  };

  return (
    <div className="layout">
      <header className="header">
        <div style={{ display: 'flex', alignItems: 'flex-start', gap: '1rem', flexWrap: 'wrap' }}>
          <div>
            <h1>Corporate Learning Tracker</h1>
            <small style={{ color: 'var(--muted)' }}>
              {session?.name || 'Employer Admin'}
              {session?.role ? ` (${session.role})` : ''}
            </small>
          </div>
          <NotificationBell />
        </div>
        <nav className="nav">
          {nav.map((n) => (
            <NavLink key={n.to} to={n.to} className={({ isActive }) => (isActive ? 'active' : '')}>
              {n.label}
            </NavLink>
          ))}
          <button type="button" className="link" onClick={logout}>
            Logout
          </button>
        </nav>
      </header>
      <main className="main">{children}</main>
    </div>
  );
}

const EMPLOYER_PORTAL_NAV = [
  { to: '/lnd', label: 'Dashboard' },
  { to: '/learning-records', label: 'Learning Records' },
  { to: '/admin', label: 'Employees & Depts' },
  { to: '/profiles', label: 'Profiles' },
  { to: '/interventions', label: 'Interventions' },
  { to: '/rules', label: 'Risk Rules' },
  { to: '/errors', label: 'Error Queue' },
  { to: '/audit', label: 'Audit Trail' },
];

/** Default landing route per role (Phase 1 routes wired in steps 1.2-1.4). */
const ROLE_HOME = {
  LND_ADMIN: '/lnd',
  TRAINER: '/trainer',
  COMPLIANCE: '/compliance',
  INTEGRATOR: '/ingestion',
  EMPLOYEE: '/my-learning',
  LINE_MANAGER: '/team',
};

/** Role-specific nav (Phase 1 + Step 2.1 multi-role login). LND_ADMIN keeps full employer portal. */
const ROLE_NAV = {
  LND_ADMIN: [
    { to: '/compliance', label: 'Compliance' },
    { to: '/trainer', label: 'Trainer View' },
    { to: '/ingestion', label: 'Data Ingestion' },
    { to: '/my-learning', label: 'My Learning' },
  ],
  TRAINER: [
    { to: '/trainer', label: 'Trainer Dashboard' },
    { to: '/profiles', label: 'Profiles' },
    { to: '/interventions', label: 'Interventions' },
  ],
  COMPLIANCE: [
    { to: '/compliance', label: 'Compliance' },
    { to: '/audit', label: 'Audit Trail' },
  ],
  INTEGRATOR: [
    { to: '/ingestion', label: 'Data Ingestion' },
    { to: '/errors', label: 'Error Queue' },
  ],
  EMPLOYEE: [
    { to: '/my-learning', label: 'My Learning' },
  ],
  LINE_MANAGER: [
    { to: '/team', label: 'Team Dashboard' },
    { to: '/profiles', label: 'Profiles' },
  ],
};

function mergeNavItems(...groups) {
  const seen = new Set();
  const items = [];
  for (const group of groups) {
    for (const item of group || []) {
      if (!seen.has(item.to)) {
        seen.add(item.to);
        items.push({ to: item.to, label: item.label });
      }
    }
  }
  return items;
}

function getNavForRole() {
  const role = getSession()?.role || 'LND_ADMIN';
  if (role === 'LND_ADMIN') {
    return mergeNavItems(EMPLOYER_PORTAL_NAV, ROLE_NAV.LND_ADMIN);
  }
  const roleNav = ROLE_NAV[role];
  if (roleNav?.length) return roleNav;
  return EMPLOYER_PORTAL_NAV;
}

function homeFor() {
  const role = getSession()?.role || 'LND_ADMIN';
  return ROLE_HOME[role] || '/lnd';
}

function RequireAuth({ children }) {
  const session = getSession();
  if (!session) return <Navigate to="/login" replace />;
  return <Layout>{children}</Layout>;
}

function LoginPage() {
  const navigate = useNavigate();
  const [error, setError] = useState('');
  const [busyRole, setBusyRole] = useState('');
  const [oauthUser, setOauthUser] = useState('trainer');
  const [oauthPass, setOauthPass] = useState('demo');
  const { data: demoUsers, loading: usersLoading } = useLoad(() => apiGet('/api/v1/auth/demo-users'));

  const applySession = (session) => {
    clearSession();
    setSession(session);
    navigate(ROLE_HOME[session.role] || '/lnd');
  };

  const signInEmployer = () => {
    setError('');
    applySession({
      role: 'LND_ADMIN',
      name: 'Employer Admin',
      ingestApiKey: 'demo-ingest-key',
    });
  };

  const signInDemoUser = (user) => {
    setError('');
    setBusyRole(user.role);
    oauthLogin(user.oauthUsername, 'demo')
      .then((tok) => {
        const session = {
          role: tok.role,
          name: tok.name,
          accessToken: tok.access_token,
        };
        const empNo = tok.employeeNumber || user.employeeNumber;
        if (empNo) session.employeeNumber = empNo;
        if (user.role === 'INTEGRATOR' || user.role === 'LND_ADMIN') {
          session.ingestApiKey = 'demo-ingest-key';
        }
        applySession(session);
      })
      .catch((e) => setError(e.message))
      .finally(() => setBusyRole(''));
  };

  const signInOAuthForm = (e) => {
    e.preventDefault();
    setError('');
    setBusyRole('oauth');
    oauthLogin(oauthUser.trim(), oauthPass)
      .then((tok) => {
        const session = {
          role: tok.role,
          name: tok.name,
          accessToken: tok.access_token,
        };
        if (tok.employeeNumber) session.employeeNumber = tok.employeeNumber;
        if (tok.role === 'INTEGRATOR' || tok.role === 'LND_ADMIN') {
          session.ingestApiKey = 'demo-ingest-key';
        }
        applySession(session);
      })
      .catch((err) => setError(err.message))
      .finally(() => setBusyRole(''));
  };

  return (
    <div className="login-box card">
      <h1>Corporate Learning Tracker</h1>
      <p className="hint">Employer portal — dashboards, learning records, employees, and risk rules</p>
      <button type="button" className="btn" style={{ width: '100%', marginTop: '1rem' }} onClick={signInEmployer}>
        Sign in as Employer
      </button>

      <div className="login-divider">Advanced — role-based demo login</div>
      <p className="hint" style={{ marginTop: 0 }}>
        Each role lands on its dashboard and sees role-specific navigation. Password for all demo OAuth accounts: <strong>demo</strong>.
      </p>

      {usersLoading && <p className="hint">Loading demo accounts…</p>}
      {(demoUsers || []).map((user) => (
        <button
          key={user.role}
          type="button"
          className="btn secondary login-role-btn"
          disabled={!!busyRole}
          onClick={() => signInDemoUser(user)}
        >
          {busyRole === user.role ? 'Signing in…' : `${user.description}`}
        </button>
      ))}

      <details className="login-oauth-details">
        <summary>OAuth username / password</summary>
        <form onSubmit={signInOAuthForm} style={{ marginTop: '0.75rem' }}>
          <div className="form-row">
            <label>Username</label>
            <input value={oauthUser} onChange={(e) => setOauthUser(e.target.value)} placeholder="e.g. trainer, employee.risk" />
          </div>
          <div className="form-row">
            <label>Password</label>
            <input type="password" value={oauthPass} onChange={(e) => setOauthPass(e.target.value)} />
          </div>
          <button type="submit" className="btn secondary" disabled={!!busyRole}>
            {busyRole === 'oauth' ? 'Signing in…' : 'Sign in with OAuth'}
          </button>
          <p className="hint">Extra accounts: lnd.admin, trainer, compliance, integrator, employee, employee.risk</p>
        </form>
      </details>

      {error && <p className="status err">{error}</p>}
    </div>
  );
}

function LndDashboard() {
  const { data: dash, error, loading, reload } = useLoad(() => apiGet('/api/v1/dashboard/lnd'));
  const { data: atRisk, reload: reloadRisk } = useLoad(() => apiGet('/api/v1/risk/at-risk'), []);
  const atRiskSearch = useTableView(atRisk || []);
  const [status, setStatus] = useState('');

  const runRisk = () => {
    apiPost('/api/v1/risk/evaluate', {})
      .then((r) => { setStatus(`Evaluated ${r.employeesEvaluated}, at-risk ${r.atRiskCount}`); reload(); reloadRisk(); })
      .catch((e) => setStatus(e.message));
  };

  if (loading) return <p>Loading…</p>;

  return (
    <>
      <div className="actions">
        <button type="button" className="btn" onClick={runRisk}>Run Risk Evaluation</button>
        <button type="button" className="btn secondary" onClick={() => { reload(); reloadRisk(); }}>Refresh</button>
      </div>
      {status && <p className="status ok">{status}</p>}
      {error && <p className="status err">{error}</p>}
      <div className="grid">
        <div className="card"><h2>Active Employees</h2><div className="metric">{dash?.activeEmployees}</div></div>
        <div className="card"><h2>At-Risk</h2><div className="metric">{dash?.atRiskCount}</div></div>
        <div className="card"><h2>Ingestion Errors</h2><div className="metric">{dash?.ingestionErrors}</div></div>
        <div className="card">
          <h2>Ingestion Health</h2>
          <div className="metric">{dash?.ingestionHealthStatus || '—'}</div>
          <p className="hint" style={{ marginTop: '0.5rem' }}>
            {dash?.lastIngestAt ? `Last ingest: ${String(dash.lastIngestAt).slice(0, 19).replace('T', ' ')}` : 'No ingest recorded yet'}
          </p>
          <Link to="/errors" className="link">View error queue →</Link>
        </div>
        <div className="card"><h2>Active Rules</h2><div className="metric">{dash?.activeRules}</div></div>
        <div className="card chart-card">
          <h2>At-Risk by Severity</h2>
          <AtRiskBySeverityChart byLevel={dash?.atRiskByLevel} />
        </div>
        <div className="card chart-card">
          <h2>Risk Evaluation Trend (7 days)</h2>
          <RiskEvaluationTrendChart trend={dash?.atRiskTrend} />
        </div>
        <div className="card full">
          <h2>At-Risk Queue</h2>
          <TableSearchBar {...atRiskSearch} filteredCount={atRiskSearch.count} placeholder="Search employee, department, risk…" />
          <table>
            <thead><tr><th>Employee</th><th>Dept</th><th>Risk</th><th>Recommended</th></tr></thead>
            <tbody>
              {atRiskSearch.paged.map((r) => (
                <tr key={r.employeeId}>
                  <td>{r.fullName}</td><td>{r.department}</td>
                  <td className={`risk-${r.riskLevel}`}>{r.riskLevel}</td>
                  <td>{fmtActions(r.recommendedActions)}</td>
                </tr>
              ))}
              <TableEmptyRow colSpan={4} filteredCount={atRiskSearch.count} total={atRiskSearch.total} query={atRiskSearch.query} />
            </tbody>
          </table>
          <TablePagination {...atRiskSearch} count={atRiskSearch.count} />
        </div>
      </div>
    </>
  );
}

// Phase 1 Step 1.3: wired at Route path="/trainer" (see scripts/PHASE1_WIRING_PLAN.md)
function TrainerDashboard() {
  const { data, error, loading } = useLoad(() => apiGet('/api/v1/dashboard/trainer?department=Operations'));
  const cohortSearch = useTableView(data?.cohortAtRisk || []);
  if (loading) return <p>Loading…</p>;
  if (error) return <p className="status err">{error}</p>;
  return (
    <div className="grid">
      <p className="hint">Operations cohort trainer view (full cohort filtering in Step 2.3).</p>
      <div className="card"><h2>Cohort Size</h2><div className="metric">{data?.cohortSize}</div></div>
      <div className="card"><h2>At-Risk in Cohort</h2><div className="metric">{data?.atRiskInCohort}</div></div>
      <div className="card"><h2>Open Interventions</h2><div className="metric">{data?.openInterventions}</div></div>
      <div className="card full">
        <h2>Cohort At-Risk</h2>
        <TableSearchBar {...cohortSearch} filteredCount={cohortSearch.count} placeholder="Search employee, risk…" />
        <table>
          <thead><tr><th>Employee</th><th>Risk</th><th>Actions</th><th>Review</th></tr></thead>
          <tbody>
            {cohortSearch.paged.map((r) => (
              <tr key={r.employeeNumber}>
                <td>{r.fullName}</td>
                <td className={`risk-${r.riskLevel}`}>{r.riskLevel}</td>
                <td>{fmtActions(r.recommendedActions)}</td>
                <td>
                  {r.employeeId ? (
                    <Link to={`/learning-records?employeeId=${r.employeeId}`} className="link">Learning records</Link>
                  ) : (
                    <Link to="/profiles" className="link">Profiles</Link>
                  )}
                </td>
              </tr>
            ))}
            <TableEmptyRow colSpan={4} filteredCount={cohortSearch.count} total={cohortSearch.total} query={cohortSearch.query} />
          </tbody>
        </table>
        <TablePagination {...cohortSearch} count={cohortSearch.count} />
      </div>
    </div>
  );
}

// Phase 1 Step 1.2: wired at Route path="/compliance" (see scripts/PHASE1_WIRING_PLAN.md)
function ComplianceDashboard() {
  const { data, error, loading, reload } = useLoad(() => apiGet('/api/v1/dashboard/compliance'));
  const { data: reportHistory, reload: reloadReports } = useLoad(() => apiGet('/api/v1/reports'));
  const deadlineSearch = useTableView(data?.complianceDeadlines || []);
  const historySearch = useTableView(reportHistory || []);
  const [reportId, setReportId] = useState(null);
  const [reportType, setReportType] = useState('COMPLIANCE_SUMMARY');
  const [status, setStatus] = useState('');

  const generate = () => {
    const end = new Date().toISOString().slice(0, 10);
    const start = new Date(Date.now() - 90 * 86400000).toISOString().slice(0, 10);
    apiPost('/api/v1/reports/compliance', { periodStart: start, periodEnd: end, reportType })
      .then((r) => { setReportId(r.id); setStatus(`Report #${r.id} generated`); reload(); reloadReports(); })
      .catch((e) => setStatus(e.message));
  };

  if (loading) return <p>Loading…</p>;

  return (
    <>
      <p className="hint">Generate a compliance report for the last 90 days, then export as CSV, HTML, or PDF. Exports are audit-logged.</p>
      <div className="form-row" style={{ maxWidth: 420 }}>
        <label>Report type</label>
        <select value={reportType} onChange={(e) => setReportType(e.target.value)}>
          <option value="COMPLIANCE_SUMMARY">Compliance Summary</option>
          <option value="AT_RISK_LEARNER_LIST">At-Risk Learner List</option>
          <option value="INTERVENTION_EFFECTIVENESS">Intervention Effectiveness Summary</option>
        </select>
      </div>
      <button type="button" className="btn" onClick={generate}>Generate Compliance Report</button>
      {status && <p className="status ok">{status}</p>}
      {error && <p className="status err">{error}</p>}
      {reportId ? (
        <p className="status ok">
          Export:
          {['csv', 'html', 'pdf'].map((fmt) => (
            <button key={fmt} type="button" className="btn secondary" style={{ marginLeft: '0.5rem' }}
              onClick={() => downloadReport(reportId, fmt)}>{fmt.toUpperCase()}</button>
          ))}
        </p>
      ) : (
        <p className="hint" style={{ marginTop: '0.75rem' }}>No report generated yet — click the button above to create one.</p>
      )}
      <div className="grid" style={{ marginTop: '1rem' }}>
        <div className="card"><h2>At-Risk (Org)</h2><div className="metric">{data?.atRiskCount}</div></div>
        <div className="card"><h2>Reports</h2><div className="metric">{data?.reportRunsTotal}</div></div>
        <div className="card"><h2>Success Rate</h2><div className="metric">{data?.interventionEffectivenessRate}%</div></div>
        <div className="card chart-card">
          <h2>Intervention Effectiveness</h2>
          <InterventionEffectivenessChart
            breakdown={data?.interventionEffectivenessBreakdown}
            rate={data?.interventionEffectivenessRate}
          />
        </div>
        <div className="card full">
          <h2>Report History</h2>
          <TableSearchBar {...historySearch} filteredCount={historySearch.count} placeholder="Search report ID, period, department…" />
          <table>
            <thead><tr><th>ID</th><th>Type</th><th>Period</th><th>Department</th><th>Generated</th><th>Export</th></tr></thead>
            <tbody>
              {historySearch.paged.map((r) => (
                <tr key={r.id}>
                  <td>{r.id}</td>
                  <td>{r.reportType || 'COMPLIANCE_SUMMARY'}</td>
                  <td>{r.periodStart} — {r.periodEnd}</td>
                  <td>{r.department || 'ALL'}</td>
                  <td>{r.generatedAt ? String(r.generatedAt).slice(0, 19).replace('T', ' ') : '—'}</td>
                  <td>
                    {['csv', 'html', 'pdf'].map((fmt) => (
                      <button key={fmt} type="button" className="btn secondary" style={{ marginRight: '0.25rem' }}
                        onClick={() => downloadReport(r.id, fmt)}>{fmt.toUpperCase()}</button>
                    ))}
                  </td>
                </tr>
              ))}
              <TableEmptyRow colSpan={6} filteredCount={historySearch.count} total={historySearch.total} query={historySearch.query} />
            </tbody>
          </table>
          <TablePagination {...historySearch} count={historySearch.count} />
        </div>
        <div className="card full">
          <h2>Compliance Deadlines</h2>
          <TableSearchBar {...deadlineSearch} filteredCount={deadlineSearch.count} placeholder="Search report, due date…" />
          <table>
            <thead><tr><th>Report</th><th>Due</th></tr></thead>
            <tbody>
              {deadlineSearch.paged.map((d, i) => (
                <tr key={i}><td>{d.report}</td><td>{d.dueDate}</td></tr>
              ))}
              <TableEmptyRow colSpan={2} filteredCount={deadlineSearch.count} total={deadlineSearch.total} query={deadlineSearch.query} />
            </tbody>
          </table>
          <TablePagination {...deadlineSearch} count={deadlineSearch.count} />
        </div>
      </div>
    </>
  );
}

function ProfilesPage() {
  const { data, error, loading } = useLoad(() => apiGet('/api/v1/profiles'));
  const profileSearch = useTableView(data || []);
  if (loading) return <p>Loading…</p>;
  if (error) return <p className="status err">{error}</p>;
  return (
    <div className="card">
      <h2>Employee Learning Profiles</h2>
      <TableSearchBar {...profileSearch} filteredCount={profileSearch.count} placeholder="Search ID, name, department…" />
      <table>
        <thead><tr><th>ID</th><th>Name</th><th>Att %</th><th>Score %</th><th>Trend ↓</th></tr></thead>
        <tbody>
          {profileSearch.paged.map((p) => (
            <tr key={p.employeeId}>
              <td>{p.employeeNumber}</td><td>{p.fullName}</td>
              <td>{p.attendancePctMandatory ?? '—'}</td>
              <td>{p.latestAssessmentPct ?? '—'}</td>
              <td>{p.scoreTrendDeclinePct ?? '—'}</td>
            </tr>
          ))}
          <TableEmptyRow colSpan={5} filteredCount={profileSearch.count} total={profileSearch.total} query={profileSearch.query} />
        </tbody>
      </table>
      <TablePagination {...profileSearch} count={profileSearch.count} />
    </div>
  );
}

function InterventionsPage() {
  const session = getSession();
  const isLnd = session?.role === 'LND_ADMIN';
  const isTrainer = session?.role === 'TRAINER';
  const { data, error, loading, reload } = useLoad(() => apiGet('/api/v1/interventions'));
  const [pendingOnly, setPendingOnly] = useState(false);
  const filteredData = useMemo(() => {
    const rows = data || [];
    if (!pendingOnly) return rows;
    return rows.filter((i) => i.status === 'PENDING_APPROVAL');
  }, [data, pendingOnly]);
  const interventionSearch = useTableView(filteredData);
  const [form, setForm] = useState({ employeeId: '', type: 'REMEDIAL_TRAINING', assignee: 'Sarah Jenkins', notes: '' });
  const [outcomeId, setOutcomeId] = useState('');
  const [status, setStatus] = useState('');

  const assign = () => {
    if (!form.employeeId) {
      setStatus('Select an employee before assigning');
      return;
    }
    apiPost('/api/v1/interventions', {
      ...form,
      employeeId: Number(form.employeeId),
      requireApproval: isTrainer || !isLnd,
    })
      .then(() => { setStatus(isLnd ? 'Intervention assigned' : 'Submitted for L&D approval'); reload(); })
      .catch((e) => setStatus(e.message));
  };

  const approve = (id) => {
    apiPost(`/api/v1/interventions/${id}/approve`, {})
      .then(() => { setStatus('Intervention approved'); reload(); })
      .catch((e) => setStatus(e.message));
  };

  const recordOutcome = () => {
    apiPost(`/api/v1/interventions/${outcomeId}/outcome`, { outcome: 'COMPLETED', summary: 'Sessions completed' })
      .then(() => { setStatus('Outcome recorded'); reload(); })
      .catch((e) => setStatus(e.message));
  };

  const setInProgress = (id) => {
    apiPatch(`/api/v1/interventions/${id}/status`, { status: 'IN_PROGRESS', notes: 'Session started' })
      .then(() => reload()).catch((e) => setStatus(e.message));
  };

  return (
    <>
      <div className="card">
        <h2>Assign Intervention (UC-INTERVENTION-001)</h2>
        <div className="form-row">
          <label>Employee</label>
          <EmployeeSearchSelect
            value={form.employeeId}
            cohortDepartment={isTrainer ? 'Operations' : null}
            onChange={(id) => setForm({ ...form, employeeId: id })}
          />
          <p className="hint" style={{ marginTop: '0.35rem' }}>
            {isTrainer
              ? 'Search your Operations cohort. At-risk employees appear first.'
              : 'Search by name or employee number. At-risk employees are highlighted.'}
          </p>
        </div>
        <div className="form-row"><label>Type</label>
          <select value={form.type} onChange={(e) => setForm({ ...form, type: e.target.value })}>
            <option value="REMEDIAL_TRAINING">Remedial Training</option>
            <option value="COACHING">Coaching</option>
            <option value="MENTORING">Mentoring</option>
          </select></div>
        <div className="form-row"><label>Assignee</label>
          <input value={form.assignee} onChange={(e) => setForm({ ...form, assignee: e.target.value })} /></div>
        <button type="button" className="btn" onClick={assign}>Assign</button>
      </div>
      <div className="card" style={{ marginTop: '1rem' }}>
        <h2>Record Outcome (UC-INTERVENTION-004)</h2>
        <div className="form-row"><label>Intervention ID</label>
          <input value={outcomeId} onChange={(e) => setOutcomeId(e.target.value)} /></div>
        <button type="button" className="btn" onClick={recordOutcome}>Record Outcome</button>
      </div>
      {status && (
        <p className={`status ${status.includes('Select an employee') || status.includes('Error') || status.includes('not found') ? 'err' : 'ok'}`}>
          {status}
        </p>
      )}
      {error && <p className="status err">{error}</p>}
      <div className="card full" style={{ marginTop: '1rem' }}>
        <h2>Intervention List</h2>
        {isLnd && (
          <label style={{ display: 'block', marginBottom: '0.5rem' }}>
            <input type="checkbox" checked={pendingOnly} onChange={(e) => setPendingOnly(e.target.checked)} />
            {' '}Show pending approval only
          </label>
        )}
        <TableSearchBar {...interventionSearch} filteredCount={interventionSearch.count} placeholder="Search employee, type, status…" />
        <table>
          <thead><tr><th>ID</th><th>Employee</th><th>Type</th><th>Status</th><th>Effectiveness</th><th></th></tr></thead>
          <tbody>
            {interventionSearch.paged.map((i) => (
              <tr key={i.id}>
                <td>{i.id}</td><td>{i.fullName}</td><td>{i.type}</td><td>{i.status}</td>
                <td>{i.effectiveness || '—'}</td>
                <td>
                  {i.status === 'PENDING_APPROVAL' && isLnd && (
                    <button type="button" className="btn" onClick={() => approve(i.id)}>Approve</button>
                  )}
                  {i.status === 'ASSIGNED' && (
                    <button type="button" className="btn secondary" onClick={() => setInProgress(i.id)}>Start</button>
                  )}
                </td>
              </tr>
            ))}
            <TableEmptyRow colSpan={6} filteredCount={interventionSearch.count} total={interventionSearch.total} query={interventionSearch.query} />
          </tbody>
        </table>
        <TablePagination {...interventionSearch} count={interventionSearch.count} />
      </div>
    </>
  );
}

function parseRuleForm(rule) {
  const defaults = {
    ruleId: rule.ruleId,
    name: rule.name,
    severity: rule.severity,
    metric: 'attendance_percentage',
    operator: 'less_than',
    value: '80',
    scope: 'mandatory_courses',
    alertRole: 'ld_admin',
    interventionType: 'remedial_training',
  };
  try {
    const def = JSON.parse(rule.definitionJson);
    const c = def.conditions?.criteria?.[0] || {};
    const actions = def.actions || {};
    return {
      ...defaults,
      name: rule.name,
      severity: rule.severity,
      metric: c.metric || defaults.metric,
      operator: c.operator || defaults.operator,
      value: String(c.value ?? defaults.value),
      scope: c.scope || defaults.scope,
      alertRole: (actions.alert || [defaults.alertRole])[0],
      interventionType: (actions.intervention || [defaults.interventionType])[0],
    };
  } catch {
    return defaults;
  }
}

function RuleFormFields({ form, setForm, ruleIdDisabled }) {
  return (
    <>
      <div className="form-row"><label>Rule ID</label>
        <input value={form.ruleId} disabled={ruleIdDisabled}
          onChange={(e) => setForm({ ...form, ruleId: e.target.value })} /></div>
      <div className="form-row"><label>Name</label>
        <input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} /></div>
      <div className="form-row"><label>Severity</label>
        <select value={form.severity} onChange={(e) => setForm({ ...form, severity: e.target.value })}>
          <option>LOW</option><option>MEDIUM</option><option>HIGH</option><option>CRITICAL</option>
        </select></div>
      <div className="form-row"><label>Metric</label>
        <select value={form.metric} onChange={(e) => setForm({ ...form, metric: e.target.value })}>
          <option value="attendance_percentage">attendance_percentage</option>
          <option value="latest_assessment_percentage">latest_assessment_percentage</option>
          <option value="consecutive_low_assessments">consecutive_low_assessments</option>
          <option value="score_trend_decline">score_trend_decline</option>
          <option value="competency_milestone_gap">competency_milestone_gap</option>
        </select></div>
      <div className="form-row"><label>Operator</label>
        <select value={form.operator} onChange={(e) => setForm({ ...form, operator: e.target.value })}>
          <option>less_than</option><option>greater_than</option><option>equals</option>
        </select></div>
      <div className="form-row"><label>Threshold value</label>
        <input value={form.value} onChange={(e) => setForm({ ...form, value: e.target.value })} /></div>
      <div className="form-row"><label>Scope</label>
        <select value={form.scope} onChange={(e) => setForm({ ...form, scope: e.target.value })}>
          <option value="mandatory_courses">mandatory_courses</option>
          <option value="all_courses">all_courses</option>
          <option value="role_competencies">role_competencies</option>
        </select></div>
    </>
  );
}

function AdministrationPage() {
  const [adminTab, setAdminTab] = useState('employees');
  const { data: employees, error: empError, loading: empLoading, reload: reloadEmployees } =
    useLoad(() => apiGet('/api/v1/employees'));
  const { data: departments, error: deptError, loading: deptLoading, reload: reloadDepartments } =
    useLoad(() => apiGet('/api/v1/departments'));
  const { data: competencies, error: compError, loading: compLoading, reload: reloadCompetencies } =
    useLoad(() => (adminTab === 'competencies' ? apiGet('/api/v1/competencies') : Promise.resolve(null)), [adminTab]);
  const { data: requirements, reload: reloadRequirements } =
    useLoad(() => (adminTab === 'competencies' ? apiGet('/api/v1/competency-requirements') : Promise.resolve(null)), [adminTab]);
  const employeeSearch = useTableView(employees || []);
  const departmentSearch = useTableView(departments || []);
  const competencySearch = useTableView(competencies || []);
  const requirementSearch = useTableView(requirements || []);

  const emptyEmployee = { employeeNumber: '', fullName: '', department: '', roleId: 'GENERAL', status: 'ACTIVE' };
  const emptyDepartment = { code: '', name: '', description: '', status: 'ACTIVE' };
  const emptyCompetency = { code: '', name: '', maxLevel: 5 };
  const emptyRequirement = { roleId: 'WAREHOUSE_OPERATOR', competencyId: '', requiredLevel: 1 };

  const [empForm, setEmpForm] = useState(emptyEmployee);
  const [empEditId, setEmpEditId] = useState(null);
  const [deptForm, setDeptForm] = useState(emptyDepartment);
  const [deptEditId, setDeptEditId] = useState(null);
  const [compForm, setCompForm] = useState(emptyCompetency);
  const [compEditId, setCompEditId] = useState(null);
  const [reqForm, setReqForm] = useState(emptyRequirement);
  const [status, setStatus] = useState('');

  const deptNames = (departments || []).map((d) => d.name);

  const saveCompetency = () => {
    setStatus('');
    const req = compEditId
      ? apiPut(`/api/v1/competencies/${compEditId}`, compForm)
      : apiPost('/api/v1/competencies', compForm);
    req.then(() => {
      setStatus(compEditId ? 'Competency updated' : 'Competency created');
      setCompForm(emptyCompetency);
      setCompEditId(null);
      reloadCompetencies();
      reloadRequirements();
    }).catch((e) => setStatus(e.message));
  };

  const saveRequirement = () => {
    setStatus('');
    apiPost('/api/v1/competency-requirements', {
      ...reqForm,
      competencyId: Number(reqForm.competencyId),
      requiredLevel: Number(reqForm.requiredLevel),
    })
      .then(() => { setStatus('Role requirement saved'); reloadRequirements(); })
      .catch((e) => setStatus(e.message));
  };

  const saveEmployee = () => {
    setStatus('');
    const req = empEditId
      ? apiPut(`/api/v1/employees/${empEditId}`, empForm)
      : apiPost('/api/v1/employees', empForm);
    req
      .then(() => {
        setStatus(empEditId ? 'Employee updated' : 'Employee created');
        setEmpForm(emptyEmployee);
        setEmpEditId(null);
        reloadEmployees();
      })
      .catch((e) => setStatus(e.message));
  };

  const editEmployee = (e) => {
    setEmpEditId(e.id);
    setEmpForm({
      employeeNumber: e.employeeNumber,
      fullName: e.fullName,
      department: e.department || '',
      roleId: e.roleId || 'GENERAL',
      status: e.status || 'ACTIVE',
    });
  };

  const saveDepartment = () => {
    setStatus('');
    const req = deptEditId
      ? apiPut(`/api/v1/departments/${deptEditId}`, deptForm)
      : apiPost('/api/v1/departments', deptForm);
    req
      .then(() => {
        setStatus(deptEditId ? 'Department updated' : 'Department created');
        setDeptForm(emptyDepartment);
        setDeptEditId(null);
        reloadDepartments();
        reloadEmployees();
      })
      .catch((e) => setStatus(e.message));
  };

  const editDepartment = (d) => {
    setDeptEditId(d.id);
    setDeptForm({
      code: d.code,
      name: d.name,
      description: d.description || '',
      status: d.status || 'ACTIVE',
    });
  };

  if (empLoading || deptLoading || (adminTab === 'competencies' && compLoading)) return <p>Loading…</p>;

  return (
    <>
      <div className="tabs">
        <button type="button" className={`tab ${adminTab === 'employees' ? 'active' : ''}`} onClick={() => setAdminTab('employees')}>Employees & Depts</button>
        <button type="button" className={`tab ${adminTab === 'competencies' ? 'active' : ''}`} onClick={() => setAdminTab('competencies')}>Competencies</button>
      </div>
      {status && <p className="status ok">{status}</p>}
      {(empError || deptError || compError) && <p className="status err">{empError || deptError || compError}</p>}

      {adminTab === 'competencies' ? (
        <div className="grid">
          <div className="card">
            <h2>{compEditId ? 'Edit Competency' : 'Add Competency'}</h2>
            <div className="form-row"><label>Code</label>
              <input value={compForm.code} disabled={!!compEditId}
                onChange={(e) => setCompForm({ ...compForm, code: e.target.value.toUpperCase() })} /></div>
            <div className="form-row"><label>Name</label>
              <input value={compForm.name} onChange={(e) => setCompForm({ ...compForm, name: e.target.value })} /></div>
            <div className="form-row"><label>Max Level (1–5)</label>
              <input type="number" min={1} max={5} value={compForm.maxLevel}
                onChange={(e) => setCompForm({ ...compForm, maxLevel: Number(e.target.value) })} /></div>
            <button type="button" className="btn" onClick={saveCompetency}>{compEditId ? 'Save' : 'Add Competency'}</button>
            {compEditId && (
              <button type="button" className="btn secondary" onClick={() => { setCompEditId(null); setCompForm(emptyCompetency); }}>Cancel</button>
            )}
          </div>
          <div className="card">
            <h2>Role Requirement</h2>
            <div className="form-row"><label>Role ID</label>
              <input value={reqForm.roleId} onChange={(e) => setReqForm({ ...reqForm, roleId: e.target.value })} /></div>
            <div className="form-row"><label>Competency</label>
              <select value={reqForm.competencyId} onChange={(e) => setReqForm({ ...reqForm, competencyId: e.target.value })}>
                <option value="">— Select —</option>
                {(competencies || []).map((c) => (
                  <option key={c.id} value={c.id}>{c.code} — {c.name}</option>
                ))}
              </select></div>
            <div className="form-row"><label>Required Level</label>
              <input type="number" min={1} max={5} value={reqForm.requiredLevel}
                onChange={(e) => setReqForm({ ...reqForm, requiredLevel: Number(e.target.value) })} /></div>
            <button type="button" className="btn" onClick={saveRequirement}>Save Requirement</button>
          </div>
          <div className="card full">
            <h2>Competency Catalog ({competencySearch.total})</h2>
            <TableSearchBar {...competencySearch} filteredCount={competencySearch.count} placeholder="Search code, name…" />
            <table>
              <thead><tr><th>Code</th><th>Name</th><th>Max Level</th><th></th></tr></thead>
              <tbody>
                {competencySearch.paged.map((c) => (
                  <tr key={c.id}>
                    <td>{c.code}</td><td>{c.name}</td><td>L{c.maxLevel}</td>
                    <td><button type="button" className="btn secondary" onClick={() => { setCompEditId(c.id); setCompForm({ code: c.code, name: c.name, maxLevel: c.maxLevel }); }}>Edit</button></td>
                  </tr>
                ))}
                <TableEmptyRow colSpan={4} filteredCount={competencySearch.count} total={competencySearch.total} query={competencySearch.query} />
              </tbody>
            </table>
            <TablePagination {...competencySearch} count={competencySearch.count} />
          </div>
          <div className="card full">
            <h2>Role Requirements ({requirementSearch.total})</h2>
            <TableSearchBar {...requirementSearch} filteredCount={requirementSearch.count} placeholder="Search role, competency…" />
            <table>
              <thead><tr><th>Role</th><th>Competency</th><th>Required Level</th></tr></thead>
              <tbody>
                {requirementSearch.paged.map((r) => (
                  <tr key={r.id}>
                    <td>{r.roleId}</td><td>{r.competencyCode || r.competencyId}</td><td>L{r.requiredLevel}</td>
                  </tr>
                ))}
                <TableEmptyRow colSpan={3} filteredCount={requirementSearch.count} total={requirementSearch.total} query={requirementSearch.query} />
              </tbody>
            </table>
            <TablePagination {...requirementSearch} count={requirementSearch.count} />
          </div>
        </div>
      ) : (
      <div className="grid">
        <div className="card">
          <h2>{empEditId ? 'Edit Employee' : 'Add Employee'}</h2>
          <div className="form-row"><label>Employee Number</label>
            <input value={empForm.employeeNumber}
              onChange={(e) => setEmpForm({ ...empForm, employeeNumber: e.target.value })} /></div>
          <div className="form-row"><label>Full Name</label>
            <input value={empForm.fullName}
              onChange={(e) => setEmpForm({ ...empForm, fullName: e.target.value })} /></div>
          <div className="form-row"><label>Department</label>
            <select value={empForm.department}
              onChange={(e) => setEmpForm({ ...empForm, department: e.target.value })}>
              <option value="">— Select —</option>
              {deptNames.map((n) => <option key={n} value={n}>{n}</option>)}
            </select></div>
          <div className="form-row"><label>Role ID</label>
            <input value={empForm.roleId}
              onChange={(e) => setEmpForm({ ...empForm, roleId: e.target.value })} /></div>
          <div className="form-row"><label>Status</label>
            <select value={empForm.status}
              onChange={(e) => setEmpForm({ ...empForm, status: e.target.value })}>
              <option value="ACTIVE">ACTIVE</option>
              <option value="TERMINATED">TERMINATED</option>
            </select></div>
          <button type="button" className="btn" onClick={saveEmployee}>
            {empEditId ? 'Save Employee' : 'Add Employee'}
          </button>
          {empEditId && (
            <button type="button" className="btn secondary"
              onClick={() => { setEmpEditId(null); setEmpForm(emptyEmployee); }}>Cancel</button>
          )}
        </div>

        <div className="card">
          <h2>{deptEditId ? 'Edit Department' : 'Add Department'}</h2>
          <div className="form-row"><label>Code</label>
            <input value={deptForm.code}
              onChange={(e) => setDeptForm({ ...deptForm, code: e.target.value })} /></div>
          <div className="form-row"><label>Name</label>
            <input value={deptForm.name}
              onChange={(e) => setDeptForm({ ...deptForm, name: e.target.value })} /></div>
          <div className="form-row"><label>Description</label>
            <input value={deptForm.description}
              onChange={(e) => setDeptForm({ ...deptForm, description: e.target.value })} /></div>
          <div className="form-row"><label>Status</label>
            <select value={deptForm.status}
              onChange={(e) => setDeptForm({ ...deptForm, status: e.target.value })}>
              <option value="ACTIVE">ACTIVE</option>
              <option value="TERMINATED">TERMINATED</option>
            </select></div>
          <button type="button" className="btn" onClick={saveDepartment}>
            {deptEditId ? 'Save Department' : 'Add Department'}
          </button>
          {deptEditId && (
            <button type="button" className="btn secondary"
              onClick={() => { setDeptEditId(null); setDeptForm(emptyDepartment); }}>Cancel</button>
          )}
        </div>

        <div className="card full">
          <h2>Employees ({employeeSearch.total})</h2>
          <TableSearchBar {...employeeSearch} filteredCount={employeeSearch.count} placeholder="Search number, name, department, role…" />
          <table>
            <thead><tr><th>Number</th><th>Name</th><th>Department</th><th>Role</th><th>Status</th><th></th></tr></thead>
            <tbody>
              {employeeSearch.paged.map((e) => (
                <tr key={e.id}>
                  <td>{e.employeeNumber}</td><td>{e.fullName}</td><td>{e.department || '—'}</td>
                  <td>{e.roleId}</td><td>{e.status}</td>
                  <td><button type="button" className="btn secondary" onClick={() => editEmployee(e)}>Edit</button></td>
                </tr>
              ))}
              <TableEmptyRow colSpan={6} filteredCount={employeeSearch.count} total={employeeSearch.total} query={employeeSearch.query} />
            </tbody>
          </table>
          <TablePagination {...employeeSearch} count={employeeSearch.count} />
        </div>

        <div className="card full">
          <h2>Departments ({departmentSearch.total})</h2>
          <TableSearchBar {...departmentSearch} filteredCount={departmentSearch.count} placeholder="Search code, name, description…" />
          <table>
            <thead><tr><th>Code</th><th>Name</th><th>Description</th><th>Employees</th><th>Status</th><th></th></tr></thead>
            <tbody>
              {departmentSearch.paged.map((d) => (
                <tr key={d.id}>
                  <td>{d.code}</td><td>{d.name}</td><td>{d.description || '—'}</td>
                  <td>{d.employeeCount}</td><td>{d.status}</td>
                  <td><button type="button" className="btn secondary" onClick={() => editDepartment(d)}>Edit</button></td>
                </tr>
              ))}
              <TableEmptyRow colSpan={6} filteredCount={departmentSearch.count} total={departmentSearch.total} query={departmentSearch.query} />
            </tbody>
          </table>
          <TablePagination {...departmentSearch} count={departmentSearch.count} />
        </div>
      </div>
      )}
    </>
  );
}

function RulesPage() {
  const { data, error, loading, reload } = useLoad(() => apiGet('/api/v1/rules'));
  const ruleSearch = useTableView(data || []);
  const [dryResult, setDryResult] = useState(null);
  const [status, setStatus] = useState('');
  const [createForm, setCreateForm] = useState({
    ruleId: 'R-CUSTOM-01',
    name: 'Custom Attendance Rule',
    severity: 'MEDIUM',
    metric: 'attendance_percentage',
    operator: 'less_than',
    value: '80',
    scope: 'mandatory_courses',
    alertRole: 'ld_admin',
    interventionType: 'remedial_training',
  });
  const [editRuleId, setEditRuleId] = useState(null);

  const saveRule = () => {
    const req = editRuleId
      ? apiPut(`/api/v1/rules/${editRuleId}`, createForm)
      : apiPost('/api/v1/rules', createForm);
    req
      .then(() => {
        setStatus(editRuleId ? 'Rule updated (draft saved)' : 'Rule draft created — activate when ready');
        setEditRuleId(null);
        setCreateForm({
          ruleId: 'R-CUSTOM-01',
          name: 'Custom Attendance Rule',
          severity: 'MEDIUM',
          metric: 'attendance_percentage',
          operator: 'less_than',
          value: '80',
          scope: 'mandatory_courses',
          alertRole: 'ld_admin',
          interventionType: 'remedial_training',
        });
        reload();
      })
      .catch((e) => setStatus(e.message));
  };

  const startEditRule = (rule) => {
    setEditRuleId(rule.id);
    setCreateForm(parseRuleForm(rule));
    setStatus('');
  };

  const cancelEditRule = () => {
    setEditRuleId(null);
    setCreateForm({
      ruleId: 'R-CUSTOM-01',
      name: 'Custom Attendance Rule',
      severity: 'MEDIUM',
      metric: 'attendance_percentage',
      operator: 'less_than',
      value: '80',
      scope: 'mandatory_courses',
      alertRole: 'ld_admin',
      interventionType: 'remedial_training',
    });
  };

  const dryRun = () => {
    const def = '{"conditions":{"operator":"AND","criteria":[{"metric":"attendance_percentage","scope":"mandatory_courses","operator":"less_than","value":75}]}}';
    apiPost('/api/v1/rules/dry-run', { definitionJson: def, employeeIds: [2, 3] })
      .then(setDryResult).catch((e) => setStatus(e.message));
  };

  const activate = (id) => {
    apiPost(`/api/v1/rules/${id}/activate`, {})
      .then(() => { setStatus('Rule activated'); reload(); })
      .catch((e) => setStatus(e.message));
  };

  const importYaml = () => {
    const yaml = `ruleId: R-YAML-01
name: YAML Imported Attendance Rule
severity: MEDIUM
conditions:
  operator: AND
  criteria:
    - metric: attendance_percentage
      scope: mandatory_courses
      operator: less_than
      value: 85
actions:
  alert: [trainer]
  intervention: [remedial_training]`;
    fetch('/api/v1/rules/import-yaml', {
      method: 'POST',
      headers: { ...authHeaders('/api/v1/rules/import-yaml'), 'Content-Type': 'text/plain' },
      body: yaml,
    })
      .then((r) => r.ok ? r.json() : r.text().then((t) => { throw new Error(t); }))
      .then(() => { setStatus('YAML rule imported as draft'); reload(); })
      .catch((e) => setStatus(e.message));
  };

  if (loading) return <p>Loading…</p>;
  return (
    <>
      <div className="card" style={{ marginBottom: '1rem' }}>
        <h2>{editRuleId ? 'Edit Risk Rule' : 'Create Risk Rule (UC-RISK-001)'}</h2>
        <RuleFormFields form={createForm} setForm={setCreateForm} ruleIdDisabled={!!editRuleId} />
        <button type="button" className="btn" onClick={saveRule}>
          {editRuleId ? 'Save Changes' : 'Save as Draft'}
        </button>
        {editRuleId && (
          <button type="button" className="btn secondary" onClick={cancelEditRule}>Cancel</button>
        )}
      </div>
      <button type="button" className="btn secondary" onClick={dryRun}>Dry-Run Sample Rule (UC-RISK-002)</button>
      <button type="button" className="btn secondary" style={{ marginLeft: '0.25rem' }} onClick={importYaml}>Import YAML Rule</button>
      {status && <p className="status ok">{status}</p>}
      {dryResult && <pre className="card">{JSON.stringify(dryResult, null, 2)}</pre>}
      <div className="card full" style={{ marginTop: '1rem' }}>
        <h2>Risk Rules ({(data || []).filter((r) => r.status === 'ACTIVE').length} active / {ruleSearch.total} total)</h2>
        <TableSearchBar {...ruleSearch} filteredCount={ruleSearch.count} placeholder="Search rule ID, name, severity, status…" />
        <table>
          <thead><tr><th>ID</th><th>Name</th><th>Severity</th><th>Status</th><th></th></tr></thead>
          <tbody>
            {ruleSearch.paged.map((r) => (
              <tr key={r.id}>
                <td>{r.ruleId} v{r.version}</td><td>{r.name}</td>
                <td className={`risk-${r.severity}`}>{r.severity}</td><td>{r.status}</td>
                <td>{r.status === 'DRAFT' && (
                  <button type="button" className="btn secondary" onClick={() => activate(r.id)}>Activate</button>
                )}
                {(r.status === 'DRAFT' || r.status === 'ACTIVE') && (
                  <button type="button" className="btn secondary" style={{ marginLeft: '0.25rem' }}
                    onClick={() => startEditRule(r)}>Edit</button>
                )}</td>
              </tr>
            ))}
            <TableEmptyRow colSpan={5} filteredCount={ruleSearch.count} total={ruleSearch.total} query={ruleSearch.query} />
          </tbody>
        </table>
        <TablePagination {...ruleSearch} count={ruleSearch.count} />
      </div>
      {error && <p className="status err">{error}</p>}
    </>
  );
}

const INGEST_SAMPLES = {
  attendance: `[{"employeeNumber":"EMP-ACTIVE-01","sessionId":"S-LIVE-1","courseId":"MAND-101","sessionDate":"2026-06-03","status":"PRESENT","mandatory":true}]`,
  assessments: `[{"employeeNumber":"EMP-ACTIVE-01","assessmentId":"ASSESS-LIVE-1","assessedAt":"2026-06-03","score":72,"maxScore":100,"competencyCode":"FORKLIFT"}]`,
  milestones: `[{"employeeNumber":"EMP-ACTIVE-01","competencyCode":"FORKLIFT","achievedLevel":2,"effectiveDate":"2026-06-03","status":"ACHIEVED"}]`,
};

// Phase 1 Step 1.4: wired at Route path="/my-learning" (see scripts/PHASE1_WIRING_PLAN.md)
// Phase 1 Step 1.4: wired at Route path="/my-learning"
function TeamDashboard() {
  const { data, error, loading } = useLoad(() => apiGet('/api/v1/dashboard/team'));
  const teamSearch = useTableView(data?.teamMembers || []);
  if (loading) return <p>Loading…</p>;
  if (error) return <p className="status err">{error}</p>;
  return (
    <div className="grid">
      <p className="hint">Read-only team compliance summary for direct reports (line manager view).</p>
      <div className="card"><h2>Team Size</h2><div className="metric">{data?.teamSize}</div></div>
      <div className="card"><h2>At-Risk</h2><div className="metric">{data?.atRiskCount}</div></div>
      <div className="card"><h2>Team Compliance</h2><div className="metric">{data?.teamCompliancePct}%</div></div>
      <div className="card full">
        <h2>Direct Reports</h2>
        <TableSearchBar {...teamSearch} filteredCount={teamSearch.count} placeholder="Search employee, risk…" />
        <table>
          <thead><tr><th>Employee</th><th>Department</th><th>Risk</th></tr></thead>
          <tbody>
            {teamSearch.paged.map((m) => (
              <tr key={m.employeeNumber}>
                <td>{m.fullName}</td><td>{m.department}</td>
                <td className={`risk-${m.riskLevel}`}>{m.riskLevel}</td>
              </tr>
            ))}
            <TableEmptyRow colSpan={3} filteredCount={teamSearch.count} total={teamSearch.total} query={teamSearch.query} />
          </tbody>
        </table>
        <TablePagination {...teamSearch} count={teamSearch.count} />
      </div>
    </div>
  );
}

function EmployeeSelfViewPage() {
  const session = getSession();
  const isEmployeeRole = session?.role === 'EMPLOYEE';
  const lockedNumber = isEmployeeRole ? session?.employeeNumber : null;
  const [employeeNumber, setEmployeeNumber] = useState(lockedNumber || 'EMP-ACTIVE-01');
  const [tab, setTab] = useState('assessments');

  const { data: employees } = useLoad(
    () => (isEmployeeRole ? Promise.resolve(null) : apiGet('/api/v1/employees')),
    [isEmployeeRole],
  );

  const activeNumber = lockedNumber || employeeNumber;

  const { data: profile, error: profileError, loading: profileLoading } = useLoad(
    () => apiGet(`/api/v1/profiles/me?employeeNumber=${encodeURIComponent(activeNumber)}`),
    [activeNumber],
  );

  const { data: history, error: histError, loading: histLoading } = useLoad(
    () => apiGet(`/api/v1/profiles/me/history?employeeNumber=${encodeURIComponent(activeNumber)}`),
    [activeNumber],
  );

  const recommended = profile?.recommendedActions
    ? (typeof profile.recommendedActions === 'string'
      ? JSON.parse(profile.recommendedActions)
      : profile.recommendedActions)
    : null;

  return (
    <div className="card full">
      <h2>My Learning (UC-DASH-003)</h2>
      <p className="hint">
        {isEmployeeRole
          ? 'Your personal learning profile, risk status, and history.'
          : 'Employer demo: pick an employee to preview the employee self-service view.'}
      </p>

      {!isEmployeeRole && (
        <div className="form-row" style={{ marginTop: '1rem' }}>
          <label>Preview as employee</label>
          <select value={employeeNumber} onChange={(e) => { setEmployeeNumber(e.target.value); setTab('assessments'); }}>
            {(employees || [{ employeeNumber: 'EMP-ACTIVE-01', fullName: 'Alex Morgan' }]).map((e) => (
              <option key={e.employeeNumber} value={e.employeeNumber}>
                {e.fullName} ({e.employeeNumber})
              </option>
            ))}
          </select>
        </div>
      )}

      {profileLoading && <p>Loading profile…</p>}
      {profileError && <p className="status err">{profileError}</p>}

      {profile && !profileLoading && (
        <>
          <div className="kpi-row" style={{ marginTop: '1rem' }}>
            <div className="kpi"><span className="kpi-val">{profile.attendancePctMandatory ?? '—'}%</span><span className="kpi-label">Mandatory attendance</span></div>
            <div className="kpi"><span className="kpi-val">{profile.latestAssessmentPct ?? '—'}%</span><span className="kpi-label">Latest assessment</span></div>
            <div className="kpi"><span className="kpi-val">{profile.scoreTrendDeclinePct ?? '—'}%</span><span className="kpi-label">Score trend decline</span></div>
            <div className="kpi"><span className={`kpi-val risk-${(profile.riskLevel || 'none').toLowerCase()}`}>{profile.riskLevel || '—'}</span><span className="kpi-label">Risk level</span></div>
          </div>

          {recommended?.recommendedInterventions?.length > 0 && (
            <div className="card" style={{ marginTop: '1rem' }}>
              <h3>Recommended actions</h3>
              <ul>
                {recommended.recommendedInterventions.map((a) => <li key={a}>{a}</li>)}
              </ul>
            </div>
          )}

          {(profile.interventions || []).length > 0 && (
            <div className="card" style={{ marginTop: '1rem' }}>
              <h3>Your interventions</h3>
              <table>
                <thead><tr><th>Type</th><th>Status</th><th>Assignee</th><th>Created</th></tr></thead>
                <tbody>
                  {profile.interventions.map((i) => (
                    <tr key={i.id}>
                      <td>{i.type}</td><td>{i.status}</td><td>{i.assignee || '—'}</td><td>{i.createdAt || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      )}

      {histLoading && <p style={{ marginTop: '1rem' }}>Loading learning history…</p>}
      {histError && <p className="status err">{histError}</p>}
      {history && !histLoading && (
        <div style={{ marginTop: '1.5rem' }}>
          <h3>Learning history — {history.fullName}</h3>
          <LearningHistoryTabs history={history} tab={tab} setTab={setTab} showClarification />
        </div>
      )}
    </div>
  );
}

// Phase 1 Step 1.4: wired at Route path="/ingestion" (see scripts/PHASE1_WIRING_PLAN.md)
function IngestionPage() {
  const [payload, setPayload] = useState(INGEST_SAMPLES.attendance);
  const [status, setStatus] = useState('');
  const [csvType, setCsvType] = useState('attendance');

  const loadSample = (key) => {
    setPayload(INGEST_SAMPLES[key]);
    setStatus('');
  };

  const ingest = (path) => {
    try {
      const body = JSON.parse(payload);
      apiPost(`/api/v1/ingest/${path}`, body)
        .then((r) => setStatus(JSON.stringify(r, null, 2)))
        .catch((e) => setStatus(e.message));
    } catch {
      setStatus('Invalid JSON');
    }
  };

  const onCsvUpload = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    uploadCsv('/api/v1/ingest/csv', csvType, file)
      .then((r) => setStatus(JSON.stringify(r, null, 2)))
      .catch((err) => setStatus(err.message));
    e.target.value = '';
  };

  return (
    <div className="card">
      <h2>Data Ingestion (UC-INGEST-001/002/003)</h2>
      <p className="status">Uses X-API-Key: demo-ingest-key (set on employer sign-in)</p>
      <p className="hint">Load a sample payload, edit if needed, then submit — or upload a CSV file.</p>
      <div className="card" style={{ marginBottom: '1rem', padding: '0.75rem' }}>
        <h3>CSV bulk import</h3>
        <div className="form-row">
          <label>Type</label>
          <select value={csvType} onChange={(ev) => setCsvType(ev.target.value)}>
            <option value="attendance">Attendance</option>
            <option value="assessments">Assessments</option>
            <option value="milestones">Milestones</option>
          </select>
        </div>
        <input type="file" accept=".csv,text/csv" onChange={onCsvUpload} />
        <p className="hint">Sample template: docs/samples/attendance-import.csv</p>
      </div>
      <div style={{ marginBottom: '0.75rem' }}>
        <button type="button" className="btn secondary" onClick={() => loadSample('attendance')}>Sample: Attendance</button>
        <button type="button" className="btn secondary" style={{ marginLeft: '0.25rem' }} onClick={() => loadSample('assessments')}>Sample: Assessments</button>
        <button type="button" className="btn secondary" style={{ marginLeft: '0.25rem' }} onClick={() => loadSample('milestones')}>Sample: Milestones</button>
      </div>
      <div className="form-row"><label>JSON payload</label>
        <textarea rows={8} value={payload} onChange={(e) => setPayload(e.target.value)} style={{ width: '100%', maxWidth: '640px', fontFamily: 'monospace' }} /></div>
      <button type="button" className="btn" onClick={() => ingest('attendance')}>Ingest Attendance</button>
      <button type="button" className="btn secondary" onClick={() => ingest('assessments')}>Ingest Assessments</button>
      <button type="button" className="btn secondary" onClick={() => ingest('milestones')}>Ingest Milestones</button>
      {status && <pre className="status ok" style={{ marginTop: '1rem', whiteSpace: 'pre-wrap' }}>{status}</pre>}
    </div>
  );
}

function ErrorsPage() {
  const { data, error, loading, reload } = useLoad(() => apiGet('/api/v1/ingestion-errors'));
  const errorSearch = useTableView(data || []);
  const [status, setStatus] = useState('');

  const resolve = (id) => {
    apiPost(`/api/v1/ingestion-errors/${id}/resolve`, {})
      .then(() => reload()).catch((e) => setStatus(e.message));
  };

  const replay = (id) => {
    setStatus('');
    apiPost(`/api/v1/ingestion-errors/${id}/replay`, {})
      .then((r) => { setStatus(`Replay OK: ${JSON.stringify(r)}`); reload(); })
      .catch((e) => setStatus(e.message));
  };

  return (
    <div className="card full">
      <h2>Ingestion Error Queue (UC-INGEST-005)</h2>
      <p className="hint">Fix the underlying issue (e.g. add employee), edit stored payload if needed, then Replay. Use Resolve to close without replay.</p>
      {status && <p className="status ok">{status}</p>}
      {error && <p className="status err">{error}</p>}
      {loading ? <p>Loading…</p> : (
        <>
          <TableSearchBar {...errorSearch} filteredCount={errorSearch.count} placeholder="Search source, error message, correlation…" />
          <table>
            <thead><tr><th>ID</th><th>Source</th><th>Error</th><th>Payload</th><th></th></tr></thead>
            <tbody>
              {errorSearch.paged.map((e) => (
                <tr key={e.id}>
                  <td>{e.id}{e.correlationId ? ` (${e.correlationId})` : ''}</td>
                  <td>{e.sourceType}</td><td>{e.errorMessage}</td>
                  <td style={{ maxWidth: 240, overflow: 'hidden', textOverflow: 'ellipsis' }}>{e.payloadJson || '—'}</td>
                  <td>
                    {e.payloadJson && (
                      <button type="button" className="btn" style={{ marginRight: '0.25rem' }} onClick={() => replay(e.id)}>Replay</button>
                    )}
                    <button type="button" className="btn secondary" onClick={() => resolve(e.id)}>Resolve</button>
                  </td>
                </tr>
              ))}
              <TableEmptyRow colSpan={5} filteredCount={errorSearch.count} total={errorSearch.total} query={errorSearch.query} />
            </tbody>
          </table>
          <TablePagination {...errorSearch} count={errorSearch.count} />
        </>
      )}
    </div>
  );
}

function AuditPage() {
  const { data, error, loading } = useLoad(() => apiGet('/api/v1/audit'));
  const auditSearch = useTableView(data || []);
  return (
    <div className="card">
      <h2>Audit Trail (UC-REPORT-003)</h2>
      {error && <p className="status err">{error}</p>}
      {loading ? <p>Loading…</p> : (
        <>
          <TableSearchBar {...auditSearch} filteredCount={auditSearch.count} placeholder="Search action, entity, details…" />
          <table>
            <thead><tr><th>Time</th><th>Action</th><th>Entity</th><th>Details</th></tr></thead>
            <tbody>
              {auditSearch.paged.map((a) => (
                <tr key={a.id}>
                  <td>{String(a.createdAt).replace('T', ' ').slice(0, 19)}</td>
                  <td>{a.action}</td><td>{a.entityType} {a.entityId}</td><td>{a.detailsJson}</td>
                </tr>
              ))}
              <TableEmptyRow colSpan={4} filteredCount={auditSearch.count} total={auditSearch.total} query={auditSearch.query} />
            </tbody>
          </table>
          <TablePagination {...auditSearch} count={auditSearch.count} />
        </>
      )}
    </div>
  );
}

function LearningHistoryTabs({ history, tab, setTab, showClarification }) {
  const notes = history?.clarificationNotes || {};
  const assessments = history?.assessments || [];
  const lowScores = assessments.filter((a) => a.result === 'NEEDS_IMPROVEMENT');
  const attendanceSearch = useTableView(history?.attendance || []);
  const assessmentSearch = useTableView(assessments);
  const milestoneSearch = useTableView(history?.milestones || []);

  const activeSearch = tab === 'attendance' ? attendanceSearch
    : tab === 'assessments' ? assessmentSearch
    : milestoneSearch;

  const searchPlaceholder = tab === 'attendance'
    ? 'Search date, session, course, status…'
    : tab === 'assessments'
      ? 'Search assessment ID, competency, result…'
      : 'Search competency, level, status…';

  return (
    <>
      {showClarification && (
        <div className="clarify-box">
          <h3>Assessment clarification reference</h3>
          <p>
            Pass threshold: <strong>{notes.assessmentPassThreshold ?? 60}%</strong>.
            Mandatory attendance target: <strong>{notes.attendanceMandatoryThreshold ?? 75}%</strong>.
          </p>
          <p style={{ marginTop: '0.5rem' }}>{notes.howToDispute}</p>
          {lowScores.length > 0 && (
            <ul>
              {lowScores.map((a) => (
                <li key={`${a.assessmentId}-${a.assessedAt}`}>
                  <strong>{a.assessmentId}</strong> on {a.assessedAt}: {a.percentage}% — below pass threshold
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      <div className="tabs">
        {[
          { id: 'assessments', label: `Assessments (${assessments.length})` },
          { id: 'attendance', label: `Attendance (${(history?.attendance || []).length})` },
          { id: 'milestones', label: `Milestones (${(history?.milestones || []).length})` },
        ].map((t) => (
          <button key={t.id} type="button" className={`tab ${tab === t.id ? 'active' : ''}`}
            onClick={() => setTab(t.id)}>{t.label}</button>
        ))}
      </div>

      <TableSearchBar
        query={activeSearch.query}
        setQuery={activeSearch.setQuery}
        total={activeSearch.total}
        filteredCount={activeSearch.count}
        placeholder={searchPlaceholder}
      />

      {tab === 'attendance' && (
        <>
        <table>
          <thead>
            <tr><th>Date</th><th>Session</th><th>Course</th><th>Mandatory</th><th>Status</th></tr>
          </thead>
          <tbody>
            {attendanceSearch.paged.map((a) => (
              <tr key={`${a.sessionId}-${a.sessionDate}`}>
                <td>{a.sessionDate}</td>
                <td>{a.sessionId}</td>
                <td>{a.courseId || '—'}</td>
                <td>{a.mandatory ? 'Yes' : 'No'}</td>
                <td>
                  <span className={`badge ${a.status === 'PRESENT' ? 'present' : 'absent'}`}>
                    {a.status}
                  </span>
                </td>
              </tr>
            ))}
            <TableEmptyRow colSpan={5} filteredCount={attendanceSearch.count} total={attendanceSearch.total} query={attendanceSearch.query} />
          </tbody>
        </table>
        <TablePagination {...attendanceSearch} count={attendanceSearch.count} />
        </>
      )}

      {tab === 'assessments' && (
        <>
        <table>
          <thead>
            <tr>
              <th>Date</th><th>Assessment ID</th><th>Competency</th>
              <th>Score</th><th>%</th><th>Result</th>
            </tr>
          </thead>
          <tbody>
            {assessmentSearch.paged.map((a) => (
              <tr key={`${a.assessmentId}-${a.assessedAt}`}>
                <td>{a.assessedAt}</td>
                <td><strong>{a.assessmentId}</strong></td>
                <td>{a.competencyName || a.competencyCode || '—'}</td>
                <td>{a.score} / {a.maxScore}</td>
                <td>{a.percentage}%</td>
                <td>
                  <span className={`badge ${a.result === 'PASS' ? 'pass' : 'fail'}`}>
                    {a.result === 'PASS' ? 'Pass' : 'Needs improvement'}
                  </span>
                </td>
              </tr>
            ))}
            <TableEmptyRow colSpan={6} filteredCount={assessmentSearch.count} total={assessmentSearch.total} query={assessmentSearch.query} />
          </tbody>
        </table>
        <TablePagination {...assessmentSearch} count={assessmentSearch.count} />
        </>
      )}

      {tab === 'milestones' && (
        <>
        <table>
          <thead>
            <tr>
              <th>Effective date</th><th>Competency</th><th>Achieved</th>
              <th>Required</th><th>Gap</th><th>Target date</th><th>Status</th>
            </tr>
          </thead>
          <tbody>
            {milestoneSearch.paged.map((m, i) => (
              <tr key={`${m.competencyCode}-${m.effectiveDate}-${i}`}>
                <td>{m.effectiveDate}</td>
                <td>{m.competencyName || m.competencyCode}</td>
                <td>Level {m.achievedLevel}</td>
                <td>{m.requiredLevel != null ? `Level ${m.requiredLevel}` : '—'}</td>
                <td>{m.gap ?? '—'}</td>
                <td>{m.targetDate || '—'}</td>
                <td>{m.status}</td>
              </tr>
            ))}
            <TableEmptyRow colSpan={7} filteredCount={milestoneSearch.count} total={milestoneSearch.total} query={milestoneSearch.query} />
          </tbody>
        </table>
        <TablePagination {...milestoneSearch} count={milestoneSearch.count} />
        </>
      )}
    </>
  );
}

function LearningRecordsPage() {
  const [searchParams] = useSearchParams();
  const { data: employees, error: empError, loading: empLoading } =
    useLoad(() => apiGet('/api/v1/employees'));
  const [employeeId, setEmployeeId] = useState(() => searchParams.get('employeeId') || '');
  const [tab, setTab] = useState('assessments');

  useEffect(() => {
    const fromUrl = searchParams.get('employeeId');
    if (!employees?.length) return;
    if (fromUrl && employees.some((e) => String(e.id) === fromUrl)) {
      setEmployeeId(fromUrl);
    } else if (!employeeId) {
      setEmployeeId(String(employees[0].id));
    }
  }, [employees, searchParams, employeeId]);

  const { data: history, error: histError, loading: histLoading } = useLoad(
    () => (employeeId ? apiGet(`/api/v1/profiles/${employeeId}/history`) : Promise.resolve(null)),
    [employeeId],
  );

  if (empLoading) return <p>Loading…</p>;
  if (empError) return <p className="status err">{empError}</p>;

  const selected = (employees || []).find((e) => String(e.id) === employeeId);

  return (
    <div className="card full">
      <h2>Learning Records — Attendance, Assessments & Milestones</h2>
      <p className="hint">Select an employee to review their full learning history for clarification or support.</p>

      <div className="form-row" style={{ marginTop: '1rem' }}>
        <label>Employee</label>
        <select value={employeeId} onChange={(e) => { setEmployeeId(e.target.value); setTab('assessments'); }}>
          {(employees || []).map((e) => (
            <option key={e.id} value={e.id}>
              {e.fullName} ({e.employeeNumber}) — {e.department || 'No dept'}
            </option>
          ))}
        </select>
      </div>

      {selected && (
        <p className="hint">
          {selected.fullName} · {selected.employeeNumber} · {selected.department || '—'} · Role: {selected.roleId}
        </p>
      )}

      {histLoading && <p>Loading records…</p>}
      {histError && <p className="status err">{histError}</p>}
      {history && !histLoading && (
        <LearningHistoryTabs history={history} tab={tab} setTab={setTab} showClarification />
      )}
    </div>
  );
}

/** Routes inside HashRouter so session is re-read on every navigation (fixes logout blank page). */
function AppRoutes() {
  const location = useLocation();
  const session = getSession();

  // Re-evaluate session when route changes (location.key updates even on same path replace).
  void location.key;

  return (
    <Routes>
      <Route path="/login" element={session ? <Navigate to={homeFor()} replace /> : <LoginPage />} />
      <Route path="/lnd" element={<RequireAuth><LndDashboard /></RequireAuth>} />
      <Route path="/learning-records" element={<RequireAuth><LearningRecordsPage /></RequireAuth>} />
      <Route path="/profiles" element={<RequireAuth><ProfilesPage /></RequireAuth>} />
      <Route path="/interventions" element={<RequireAuth><InterventionsPage /></RequireAuth>} />
      <Route path="/admin" element={<RequireAuth><AdministrationPage /></RequireAuth>} />
      <Route path="/rules" element={<RequireAuth><RulesPage /></RequireAuth>} />
      <Route path="/errors" element={<RequireAuth><ErrorsPage /></RequireAuth>} />
      <Route path="/audit" element={<RequireAuth><AuditPage /></RequireAuth>} />
      <Route path="/compliance" element={<RequireAuth><ComplianceDashboard /></RequireAuth>} />
      <Route path="/trainer" element={<RequireAuth><TrainerDashboard /></RequireAuth>} />
      <Route path="/ingestion" element={<RequireAuth><IngestionPage /></RequireAuth>} />
      <Route path="/my-learning" element={<RequireAuth><EmployeeSelfViewPage /></RequireAuth>} />
      <Route path="/team" element={<RequireAuth><TeamDashboard /></RequireAuth>} />
      <Route path="/" element={<Navigate to={session ? homeFor() : '/login'} replace />} />
      <Route path="*" element={<Navigate to={session ? homeFor() : '/login'} replace />} />
    </Routes>
  );
}

export default function App() {
  return (
    <HashRouter>
      <AppRoutes />
    </HashRouter>
  );
}
