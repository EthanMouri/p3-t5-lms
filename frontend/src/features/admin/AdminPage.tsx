import axios from "axios";
import { useEffect, useState } from "react";
import { LuArrowLeft } from "react-icons/lu";
import { Link, Navigate } from "react-router";
import type { AdminDashboard } from "../../api/AdminAPIService";
import { adminAPIService } from "../../api/AdminAPIService";
import { useAuth } from "../../hooks/useAuth";
import "../../styles/dashboard-theme.css";
import "./admin.css";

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
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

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
                <p>HTTP traffic shown is for the reporting service since startup.</p>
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
                <p>Most requested reporting-service routes since startup.</p>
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
                  Latest 100 supported service events received by Notifications.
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

        </main>
      </div>
    </div>
  );
}

function Metric({ label, value }: { label: string; value: number | null }) {
  return (
    <article className="admin-metric">
      <span>{label}</span>
      <strong>{value === null ? 'Pending integration' : value.toLocaleString()}</strong>
    </article>
  );
}

export default AdminPage;
