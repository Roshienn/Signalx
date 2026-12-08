import { useCallback, useEffect, useMemo, useState } from 'react'
import { apiRequest, normalizeJwtToken } from './api'
import './App.css'

const SEVERITIES = [
  { name: 'CRITICAL', label: 'Critical', color: 'critical' },
  { name: 'HIGH', label: 'High', color: 'high' },
  { name: 'MEDIUM', label: 'Medium', color: 'medium' },
  { name: 'LOW', label: 'Low', color: 'low' },
]

const EMPTY_FORM = {
  type: 'Flood',
  location: '',
  description: '',
}

function formatTime(value) {
  if (!value) return 'Time unavailable'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return 'Time unavailable'
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date)
}

function SeverityBadge({ value }) {
  const severity = String(value || 'PENDING').toUpperCase()
  const knownSeverity = SEVERITIES.find((item) => item.name === severity)

  return (
    <span className={`severity-badge ${knownSeverity?.color || 'pending'}`}>
      <span className="severity-dot" />
      {knownSeverity?.label || 'Pending'}
    </span>
  )
}

function StatusBadge({ value }) {
  const status = String(value || 'UNKNOWN')

  return (
    <span className={`status-badge ${status.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`}>
      {status}
    </span>
  )
}

function App() {
  const [tokenDraft, setTokenDraft] = useState('')
  const [token, setToken] = useState('')
  const [connected, setConnected] = useState(false)
  const [incidents, setIncidents] = useState([])
  const [alerts, setAlerts] = useState([])
  const [form, setForm] = useState(EMPTY_FORM)
  const [loading, setLoading] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [lastUpdated, setLastUpdated] = useState(null)

  const summary = useMemo(() => {
    const counts = Object.fromEntries(SEVERITIES.map(({ name }) => [name, 0]))
    let pending = 0

    incidents.forEach((incident) => {
      const severity = String(incident.severity || 'PENDING').toUpperCase()
      if (Object.hasOwn(counts, severity)) counts[severity] += 1
      else pending += 1
    })

    return { total: incidents.length, counts, pending }
  }, [incidents])

  const refreshDashboard = useCallback(async (accessToken, quiet = false) => {
    if (!accessToken) return false
    if (!quiet) setLoading(true)

    try {
      const [incidentData, alertData] = await Promise.all([
        apiRequest('/incidents', accessToken),
        apiRequest('/alerts', accessToken),
      ])

      if (!Array.isArray(incidentData) || !Array.isArray(alertData)) {
        throw new Error('The Gateway returned an unexpected list response.')
      }

      setIncidents(incidentData)
      setAlerts(alertData)
      setLastUpdated(new Date())
      setError('')
      return true
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Could not load dashboard data.')
      return false
    } finally {
      if (!quiet) setLoading(false)
    }
  }, [])

  useEffect(() => {
    if (!token) return undefined

    let active = true
    const refresh = async (quiet = false) => {
      const success = await refreshDashboard(token, quiet)
      if (active) setConnected(success)
    }

    void refresh()
    const timer = window.setInterval(() => {
      void refresh(true)
    }, 15000)

    return () => {
      active = false
      window.clearInterval(timer)
    }
  }, [token, refreshDashboard])

  function connect(event) {
    event.preventDefault()
    let value
    try {
      value = normalizeJwtToken(tokenDraft)
    } catch (validationError) {
      setError(validationError instanceof Error ? validationError.message : 'JWT format is invalid.')
      return
    }

    setError('')
    setNotice('')
    setConnected(false)
    setLoading(true)
    setToken(value)
    setTokenDraft('')
  }

  function disconnect() {
    setToken('')
    setTokenDraft('')
    setConnected(false)
    setIncidents([])
    setAlerts([])
    setLastUpdated(null)
    setError('')
    setNotice('')
  }

  async function submitIncident(event) {
    event.preventDefault()
    if (!token || submitting) return

    setSubmitting(true)
    setError('')
    setNotice('')

    try {
      const createdIncident = await apiRequest('/incidents', token, {
        method: 'POST',
        body: JSON.stringify(form),
      })

      setForm(EMPTY_FORM)
      let alertError = null

      try {
        await apiRequest('/alerts', token, {
          method: 'POST',
          body: JSON.stringify({
            incidentId: String(createdIncident.id),
            incidentType: createdIncident.type,
            message: createdIncident.description,
          }),
        })
      } catch (requestError) {
        alertError = requestError
      }

      const refreshed = await refreshDashboard(token, true)
      if (alertError) {
        const refreshNote = refreshed ? '' : ' Dashboard refresh also failed.'
        setNotice(
          `Incident #${createdIncident.id} was saved, but alert creation failed: ${alertError.message}.${refreshNote} Check the alert feed before trying again; a retry can create a duplicate event.`,
        )
      } else if (!refreshed) {
        setNotice(`Incident #${createdIncident.id} and its alert were submitted, but the dashboard could not refresh.`)
      } else {
        setNotice(`Incident #${createdIncident.id} reported and alert event created.`)
      }
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Incident could not be submitted.')
    } finally {
      setSubmitting(false)
    }
  }

  const sortedIncidents = [...incidents].sort((first, second) => Number(second.id) - Number(first.id))
  const sortedAlerts = [...alerts].sort(
    (first, second) => new Date(second.createdAt).getTime() - new Date(first.createdAt).getTime(),
  )

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <a className="brand" href="#overview" aria-label="SignalX dashboard">
          <span className="brand-mark">SX</span>
          <span className="brand-copy">
            <strong>SignalX</strong>
            <small>DISASTER INTELLIGENCE</small>
          </span>
        </a>

        <div className="workspace-label">WORKSPACE</div>
        <nav className="side-nav" aria-label="Dashboard sections">
          <a className="nav-link active" href="#overview">
            <span className="nav-icon overview-icon" aria-hidden="true" />
            Overview
          </a>
          <a className="nav-link" href="#incidents">
            <span className="nav-icon incident-icon" aria-hidden="true" />
            Incidents
            <span className="nav-count">{incidents.length}</span>
          </a>
          <a className="nav-link" href="#alerts">
            <span className="nav-icon alert-icon" aria-hidden="true" />
            Alert feed
            <span className="nav-count">{alerts.length}</span>
          </a>
        </nav>

        <div className="sidebar-spacer" />
        <div className="sidebar-status">
          <span className={`connection-dot ${connected ? 'online' : ''}`} />
          <div>
            <strong>{connected ? 'Gateway connected' : 'Gateway not connected'}</strong>
            <span>{connected ? 'Protected API ready' : 'Connect to load live data'}</span>
          </div>
        </div>
        <div className="sidebar-footer">SignalX local operations</div>
      </aside>

      <main className="main-content">
        <header className="topbar">
          <div className="breadcrumbs">
            <span>Operations</span>
            <span className="breadcrumb-divider">/</span>
            <strong>Command center</strong>
          </div>
          <div className="topbar-meta">
            <span className="live-indicator">
              <span className={`connection-dot ${connected ? 'online' : ''}`} />
              {connected ? 'LIVE UPDATES' : 'OFFLINE'}
            </span>
            <span className="topbar-date">Gateway :8083</span>
          </div>
        </header>

        <div className="page-content" id="overview">
          <section className="page-heading">
            <div>
              <p className="eyebrow">SITUATIONAL AWARENESS</p>
              <h1>Disaster intelligence</h1>
              <p className="page-subtitle">Monitor incidents, assess severity, and coordinate alert response.</p>
            </div>
            <button
              className="button button-secondary refresh-button"
              type="button"
              onClick={() => void refreshDashboard(token)}
              disabled={!token || loading}
            >
              <span className={`refresh-icon ${loading ? 'spinning' : ''}`} aria-hidden="true">↻</span>
              Refresh data
            </button>
          </section>

          <section className="session-panel" aria-label="Gateway authentication">
            <div className="session-copy">
              <span className={`session-icon ${connected ? 'session-icon-online' : ''}`} aria-hidden="true">
                {connected ? '✓' : '↗'}
              </span>
              <div>
                <strong>{connected ? 'Secure Gateway session' : 'Connect to the API Gateway'}</strong>
                <p>
                  {connected
                    ? lastUpdated
                      ? `Data refreshed ${formatTime(lastUpdated)}`
                      : 'Checking protected API access...'
                    : 'Paste a short-lived JWT from the existing local token utility.'}
                </p>
              </div>
            </div>
            {connected ? (
              <button className="button button-quiet" type="button" onClick={disconnect}>
                Disconnect
              </button>
            ) : token ? (
              <div className="connection-attempt">
                <span className={`connection-dot ${loading ? 'online' : ''}`} />
                <span className="connection-attempt-label">
                  {loading ? 'Verifying Gateway access...' : 'Connection unsuccessful'}
                </span>
                {!loading && (
                  <button className="button button-quiet" type="button" onClick={disconnect}>
                    Change token
                  </button>
                )}
              </div>
            ) : (
              <form className="token-form" onSubmit={connect}>
                <label className="visually-hidden" htmlFor="jwt-token">Short-lived JWT</label>
                <input
                  id="jwt-token"
                  type="password"
                  autoComplete="off"
                  spellCheck="false"
                  placeholder="Paste Bearer token"
                  value={tokenDraft}
                  onChange={(event) => setTokenDraft(event.target.value)}
                />
                <button className="button button-primary" type="submit">Connect</button>
              </form>
            )}
            <span className="session-footnote">Token stays in page memory only. Never enter JWT_SECRET here.</span>
          </section>

          {error && <div className="message-banner error-banner" role="alert">{error}</div>}
          {notice && <div className="message-banner notice-banner" role="status">{notice}</div>}

          <section className="summary-grid" aria-label="Incident summary">
            <article className="summary-card total-card">
              <div className="summary-topline">
                <span className="summary-label">Total incidents</span>
                <span className="summary-icon total-icon" aria-hidden="true">#</span>
              </div>
              <strong className="summary-value">{connected ? summary.total : '--'}</strong>
              <span className="summary-caption">Across all reported events</span>
            </article>
            {SEVERITIES.map((severity) => (
              <article className={`summary-card ${severity.color}-card`} key={severity.name}>
                <div className="summary-topline">
                  <span className="summary-label">{severity.label}</span>
                  <span className={`severity-dot ${severity.color}`} />
                </div>
                <strong className="summary-value">
                  {connected ? summary.counts[severity.name] : '--'}
                </strong>
                <span className="summary-caption">{severity.name.toLowerCase()} severity</span>
              </article>
            ))}
          </section>

          <div className="dashboard-grid">
            <section className="panel incident-panel" id="incidents">
              <div className="panel-heading">
                <div>
                  <p className="eyebrow">FIELD REPORTS</p>
                  <h2>Incident overview</h2>
                </div>
                <span className="panel-count">{connected ? `${incidents.length} records` : 'Connect to view'}</span>
              </div>
              <div className="severity-distribution" aria-label="Severity distribution">
                {SEVERITIES.map((severity) => {
                  const count = summary.counts[severity.name]
                  const percentage = summary.total ? (count / summary.total) * 100 : 0
                  return (
                    <div className="distribution-item" key={severity.name}>
                      <div className="distribution-label">
                        <span className={`severity-dot ${severity.color}`} />
                        <span>{severity.label}</span>
                        <strong>{connected ? count : '--'}</strong>
                      </div>
                      <div className="distribution-track">
                        <span className={`distribution-fill ${severity.color}`} style={{ width: `${percentage}%` }} />
                      </div>
                    </div>
                  )
                })}
                {connected && summary.pending > 0 && (
                  <p className="pending-note">{summary.pending} incident{summary.pending === 1 ? '' : 's'} pending severity assessment</p>
                )}
              </div>

              <div className="list-heading">
                <span>RECENT INCIDENTS</span>
                <span>{connected ? incidents.length : '--'}</span>
              </div>
              {!connected ? (
                <div className="empty-state">
                  <span className="empty-mark" aria-hidden="true">S</span>
                  <strong>Connect to view incidents</strong>
                  <p>Your protected incident feed will appear here.</p>
                </div>
              ) : loading && incidents.length === 0 ? (
                <div className="empty-state"><span className="loader" /> Loading incident data...</div>
              ) : sortedIncidents.length === 0 ? (
                <div className="empty-state">
                  <span className="empty-mark" aria-hidden="true">+</span>
                  <strong>No incidents reported yet</strong>
                  <p>Use the reporting form to create the first incident.</p>
                </div>
              ) : (
                <div className="incident-list">
                  {sortedIncidents.map((incident) => (
                    <article className="incident-row" key={incident.id}>
                      <div className="incident-symbol" aria-hidden="true">{String(incident.type || 'I').slice(0, 1).toUpperCase()}</div>
                      <div className="incident-main">
                        <div className="incident-title-line">
                          <h3>{incident.type || 'Incident'}</h3>
                          <span className="incident-id">#{incident.id}</span>
                        </div>
                        <p className="incident-location">{incident.location || 'Location unavailable'}</p>
                        <p className="incident-description">{incident.description || 'No description provided.'}</p>
                      </div>
                      <div className="incident-tags">
                        <SeverityBadge value={incident.severity} />
                        <StatusBadge value={incident.status} />
                      </div>
                    </article>
                  ))}
                </div>
              )}
            </section>

            <section className="panel report-panel" id="report">
              <div className="panel-heading report-heading">
                <div>
                  <p className="eyebrow">NEW FIELD REPORT</p>
                  <h2>Report an incident</h2>
                </div>
                <span className="report-icon" aria-hidden="true">+</span>
              </div>
              <p className="form-intro">Submit an incident for severity assessment and alert distribution.</p>

              <form className="incident-form" onSubmit={submitIncident}>
                <label htmlFor="incident-type">Incident type <span>*</span></label>
                <input
                  id="incident-type"
                  name="type"
                  value={form.type}
                  onChange={(event) => setForm({ ...form, type: event.target.value })}
                  placeholder="e.g. Flood"
                  required
                  disabled={!connected || submitting}
                />

                <label htmlFor="incident-location">Location <span>*</span></label>
                <input
                  id="incident-location"
                  name="location"
                  value={form.location}
                  onChange={(event) => setForm({ ...form, location: event.target.value })}
                  placeholder="City, district, or landmark"
                  required
                  disabled={!connected || submitting}
                />

                <label htmlFor="incident-description">Description <span>*</span></label>
                <textarea
                  id="incident-description"
                  name="description"
                  value={form.description}
                  onChange={(event) => setForm({ ...form, description: event.target.value })}
                  placeholder="Describe the incident and its impact..."
                  rows="5"
                  required
                  disabled={!connected || submitting}
                />

                <div className="assessment-note">
                  <span className="assessment-check" aria-hidden="true">✓</span>
                  Severity is assessed automatically by the Alert Service.
                </div>
                <button className="button button-primary submit-button" type="submit" disabled={!connected || submitting}>
                  {submitting ? 'Submitting report...' : 'Submit incident'}
                  {!submitting && <span aria-hidden="true">→</span>}
                </button>
                {!connected && <p className="form-help">Connect to the Gateway before reporting.</p>}
              </form>
            </section>
          </div>

          <section className="panel alert-panel" id="alerts">
            <div className="panel-heading">
              <div>
                <p className="eyebrow">DISTRIBUTION</p>
                <h2>Alert notifications</h2>
              </div>
              <span className="panel-count">{connected ? `${alerts.length} alerts` : 'Connect to view'}</span>
            </div>
            {!connected ? (
              <div className="empty-state compact-empty">
                <strong>Connect to view alerts</strong>
                <p>Alert notifications created by the Alert Service will appear here.</p>
              </div>
            ) : sortedAlerts.length === 0 ? (
              <div className="empty-state compact-empty">
                <strong>No alerts yet</strong>
                <p>Alerts created from reported incidents will appear here.</p>
              </div>
            ) : (
              <div className="alert-list">
                {sortedAlerts.slice(0, 8).map((alert) => (
                  <article className="alert-row" key={alert.id}>
                    <span className="alert-marker" aria-hidden="true">!</span>
                    <div className="alert-main">
                      <div className="alert-title-line">
                        <strong>{alert.message || 'Alert notification'}</strong>
                        <SeverityBadge value={alert.severity} />
                      </div>
                      <p>Incident {alert.incidentId} <span className="subtle-separator">/</span> {formatTime(alert.createdAt)}</p>
                    </div>
                    <StatusBadge value={alert.status} />
                  </article>
                ))}
              </div>
            )}
          </section>

          <footer className="page-footer">
            <span>SignalX Disaster Intelligence</span>
            <span>{lastUpdated ? `Last synchronized ${formatTime(lastUpdated)}` : 'Awaiting Gateway connection'}</span>
          </footer>
        </div>
      </main>
    </div>
  )
}

export default App
