import axios from "axios";
import { useEffect, useState, type FormEvent } from "react";
import { LuArrowLeft } from "react-icons/lu";
import { Link, Navigate } from "react-router";
import type {
  AdminDashboard,
  CreateAdminInput,
} from "../../api/AdminAPIService";
import { adminAPIService } from "../../api/AdminAPIService";
import { useAuth } from "../../hooks/useAuth";
import "../../styles/dashboard-theme.css";
import "./admin.css";

const EMPTY_FORM: CreateAdminInput = {
  firstName: "",
  lastName: "",
  email: "",
  password: "",
};

function formatDate(value: string) {
  return new Date(value).toLocaleString(undefined, { timeZone: "UTC" });
}

function getErrorMessage(failure: unknown) {
  if (axios.isAxiosError(failure)) {
    const data = failure.response?.data;
    if (typeof data === "object" && data !== null) {
      if ("detail" in data && typeof data.detail === "string") return data.detail;
      if ("message" in data && typeof data.message === "string") return data.message;
    }
    if (failure.response?.status === 403) {
      return "Administrator access is required.";
    }
  }
  return failure instanceof Error
    ? failure.message
    : "The administrator request failed.";
}

function AdminPage() {
  const { user } = useAuth();
  const [dashboard, setDashboard] = useState<AdminDashboard>();
  const [form, setForm] = useState(EMPTY_FORM);
  const [loading, setLoading] = useState(true);
  const [creating, setCreating] = useState(false);
  const [error, setError] = useState("");
  const [formError, setFormError] = useState("");
  const [message, setMessage] = useState("");

  useEffect(() => {
    if (user?.role !== "ADMIN") return;

    let active = true;
    adminAPIService
      .getDashboard()
      .then((data) => {
        if (active) setDashboard(data);
      })
      .catch((failure: unknown) => {
        if (active) setError(getErrorMessage(failure));
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [user?.role]);

  if (user?.role !== "ADMIN") {
    return <Navigate to="/dashboard" replace />;
  }

  async function handleCreateAdmin(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setCreating(true);
    setFormError("");
    setMessage("");

    try {
      const created = await adminAPIService.createAdmin(form);
      setForm(EMPTY_FORM);
      setMessage(`Administrator account created for ${created.email}.`);
      try {
        setDashboard(await adminAPIService.getDashboard());
      } catch (failure) {
        setError(getErrorMessage(failure));
      }
    } catch (failure) {
      setFormError(getErrorMessage(failure));
    } finally {
      setCreating(false);
    }
  }

  return (
    <div className="dashboard-app">
      <div className="main">
        <main className="content admin-page">
          <header className="admin-header">
            <div>
              <Link className="admin-back-link" to="/dashboard">
                <LuArrowLeft /> Back to dashboard
              </Link>
              <h1>Administrator console</h1>
              <p>Platform activity, data audit history, and administrator accounts.</p>
            </div>
          </header>

      {loading && <p role="status">Loading administrator metrics…</p>}
      {error && <p className="admin-error" role="alert">{error}</p>}

      {dashboard && (
        <>
          <section aria-labelledby="metrics-heading">
            <div className="admin-section-heading">
              <div>
                <h2 id="metrics-heading">Platform metrics</h2>
                <p>HTTP traffic is counted since the backend was started.</p>
              </div>
            </div>
            <div className="admin-metrics-grid">
              <Metric label="HTTP requests" value={dashboard.metrics.httpRequestsSinceStartup} />
              <Metric label="Users" value={dashboard.metrics.totalUsers} />
              <Metric label="Administrators" value={dashboard.metrics.admins} />
              <Metric label="Classes" value={dashboard.metrics.classes} />
              <Metric label="Enrollments" value={dashboard.metrics.enrollments} />
              <Metric label="Assessments" value={dashboard.metrics.assessments} />
              <Metric label="Reviews" value={dashboard.metrics.reviews} />
              <Metric label="Notifications" value={dashboard.metrics.notifications} />
            </div>
            <div className="admin-role-summary" aria-label="User roles">
              <span>Students <strong>{dashboard.metrics.students}</strong></span>
              <span>Teachers <strong>{dashboard.metrics.teachers}</strong></span>
              <span>Admins <strong>{dashboard.metrics.admins}</strong></span>
            </div>
          </section>

          <section className="admin-panel" aria-labelledby="traffic-heading">
            <div className="admin-section-heading">
              <div>
                <h2 id="traffic-heading">Site traffic</h2>
                <p>Most requested backend routes since startup.</p>
              </div>
            </div>
            {dashboard.trafficEndpoints.length === 0 ? (
              <p>No HTTP request metrics have been recorded yet.</p>
            ) : (
              <div className="admin-table-wrap">
                <table className="admin-table">
                  <thead>
                    <tr><th scope="col">Method</th><th scope="col">Route</th><th scope="col">Requests</th></tr>
                  </thead>
                  <tbody>
                    {dashboard.trafficEndpoints.map((endpoint) => (
                      <tr key={`${endpoint.method}:${endpoint.route}`}>
                        <td>{endpoint.method}</td>
                        <td><code>{endpoint.route}</code></td>
                        <td>{endpoint.requestCount}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <section className="admin-panel" aria-labelledby="audit-heading">
            <div className="admin-section-heading">
              <div>
                <h2 id="audit-heading">Recent audit activity</h2>
                <p>
                  Latest 100 entries from available row metadata; the schema
                  retains only the latest modification, not a full change history.
                </p>
              </div>
            </div>
            {dashboard.auditEvents.length === 0 ? (
              <p>No database audit activity is available.</p>
            ) : (
              <div className="admin-table-wrap">
                <table className="admin-table">
                  <thead>
                    <tr>
                      <th scope="col">When (UTC)</th>
                      <th scope="col">Action</th>
                      <th scope="col">Record</th>
                      <th scope="col">Actor</th>
                      <th scope="col">Details</th>
                    </tr>
                  </thead>
                  <tbody>
                    {dashboard.auditEvents.map((event, index) => (
                      <tr key={`${event.recordType}-${event.recordId}-${event.action}-${event.occurredAt}-${index}`}>
                        <td>{formatDate(event.occurredAt)}</td>
                        <td>{event.action}</td>
                        <td>{event.recordType} #{event.recordId}</td>
                        <td>
                          {event.actorName ?? "Not recorded"}
                          {event.actorId !== null && ` (#${event.actorId})`}
                        </td>
                        <td>{event.summary}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

        </>
      )}

          <section className="admin-panel" aria-labelledby="create-admin-heading">
            <div className="admin-section-heading">
              <div>
                <h2 id="create-admin-heading">Create administrator account</h2>
                <p>The new account will be assigned the administrator role.</p>
              </div>
            </div>
            <form className="admin-form" onSubmit={handleCreateAdmin}>
              <label>
                First name
                <input
                  autoComplete="given-name"
                  maxLength={255}
                  required
                  value={form.firstName}
                  onChange={(event) => setForm({ ...form, firstName: event.target.value })}
                />
              </label>
              <label>
                Last name
                <input
                  autoComplete="family-name"
                  maxLength={255}
                  required
                  value={form.lastName}
                  onChange={(event) => setForm({ ...form, lastName: event.target.value })}
                />
              </label>
              <label>
                Email
                <input
                  autoComplete="email"
                  maxLength={255}
                  required
                  type="email"
                  value={form.email}
                  onChange={(event) => setForm({ ...form, email: event.target.value })}
                />
              </label>
              <label>
                Initial password
                <input
                  autoComplete="new-password"
                  minLength={8}
                  maxLength={72}
                  pattern="(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?.]).+"
                  required
                  title="Use at least 8 characters with uppercase and lowercase letters, a number, and one of @$!%*?."
                  type="password"
                  value={form.password}
                  onChange={(event) => setForm({ ...form, password: event.target.value })}
                />
              </label>
              {formError && <p className="admin-error" role="alert">{formError}</p>}
              {message && <p className="admin-success" role="status">{message}</p>}
              <button className="btn btn-primary" disabled={creating} type="submit">
                {creating ? "Creating…" : "Create admin"}
              </button>
            </form>
          </section>
        </main>
      </div>
    </div>
  );
}

function Metric({ label, value }: { label: string; value: number }) {
  return (
    <article className="admin-metric">
      <span>{label}</span>
      <strong>{value.toLocaleString()}</strong>
    </article>
  );
}

export default AdminPage;
