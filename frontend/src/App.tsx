
import { useCallback, useEffect, useMemo, useState } from 'react'
import './App.css'

type JobStatus =
  | 'SCHEDULED'
  | 'QUEUED'
  | 'RUNNING'
  | 'RETRY_WAIT'
  | 'SUCCEEDED'
  | 'FAILED'
  | 'CANCELLED'

type Job = {
  id: string
  jobType: string
  payload: Record<string, unknown>
  priority: string
  status: JobStatus
  scheduledAt: string
  maxAttempts: number
  attemptCount: number
  createdAt: string
}

type JobPage = {
  content: Job[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
}

type Worker = {
  id: string
  workerName: string
  online: boolean
  lastHeartbeat: string
  startedAt: string
}

type JobEvent = {
  eventId: number
  jobId: string
  eventType: string
  workerId: string | null
  workerName: string | null
  attemptNumber: number | null
  details: string
  occurredAt: string
}

const API_BASE = '/api'

const STATUS_ORDER: JobStatus[] = [
  'SCHEDULED',
  'QUEUED',
  'RUNNING',
  'RETRY_WAIT',
  'SUCCEEDED',
  'FAILED',
  'CANCELLED',
]

const EVENT_LABELS: Record<string, string> = {
  JOB_SUBMITTED: 'Job submitted',
  JOB_QUEUED: 'Added to queue',
  MESSAGE_PUBLISHED: 'Message published',
  JOB_CLAIMED: 'Worker claimed job',
  JOB_RECOVERED: 'Job recovered',
  JOB_SUCCEEDED: 'Job completed',
  JOB_RETRY_SCHEDULED: 'Retry scheduled',
  JOB_FAILED: 'Job failed',
}

async function getJson<T>(path: string): Promise<T> {
  const response = await fetch(`${API_BASE}${path}`)

  if (!response.ok) {
    throw new Error(
      `API request failed: ${response.status} ${response.statusText}`,
    )
  }

  return response.json() as Promise<T>
}

function formatTime(value: string | null | undefined) {
  if (!value) return '—'

  const date = new Date(value)

  if (Number.isNaN(date.getTime())) return '—'

  return new Intl.DateTimeFormat(undefined, {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  }).format(date)
}

function formatDate(value: string | null | undefined) {
  if (!value) return '—'

  const date = new Date(value)

  if (Number.isNaN(date.getTime())) return '—'

  return new Intl.DateTimeFormat(undefined, {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date)
}

function shortId(value: string) {
  return value ? value.slice(0, 8) : '—'
}

function getJobName(job: Job): string {
  const payload = job.payload ?? {}

  let name: unknown

  switch (job.jobType) {
    case 'REPORT_GENERATION':
      name = payload.reportName
      break
    case 'FILE_PROCESSING':
      name = payload.fileName
      break
    case 'WEBHOOK_DELIVERY':
      name = payload.name
      break
    default:
      name = payload.name
  }

  return typeof name === 'string' && name.trim()
    ? name.trim()
    : job.jobType.replaceAll('_', ' ')
}

function StatusBadge({ status }: { status: string }) {
  return (
    <span className={`status-badge status-${status.toLowerCase()}`}>
      <span className="status-dot" />
      {status.replaceAll('_', ' ')}
    </span>
  )
}

function getLatestWorkers(workers: Worker[]) {
  const latest = new Map<string, Worker>()

  for (const worker of workers) {
    const current = latest.get(worker.workerName)

    if (
      !current ||
      new Date(worker.startedAt).getTime() >
        new Date(current.startedAt).getTime()
    ) {
      latest.set(worker.workerName, worker)
    }
  }

  return Array.from(latest.values()).sort((a, b) =>
    a.workerName.localeCompare(b.workerName),
  )
}

function App() {
  const [summary, setSummary] = useState<Record<string, number>>({})
  const [jobs, setJobs] = useState<Job[]>([])
  const [totalJobs, setTotalJobs] = useState(0)
  const [workers, setWorkers] = useState<Worker[]>([])
  const [events, setEvents] = useState<JobEvent[]>([])
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  const refreshData = useCallback(async () => {
    try {
      const [summaryData, jobsData, workerData, eventData] =
        await Promise.all([
          getJson<{ counts: Record<string, number> }>('/jobs/summary'),
          getJson<JobPage>('/jobs?page=0&size=20'),
          getJson<Worker[]>('/workers'),
          getJson<JobEvent[]>('/events?limit=20'),
        ])

      setSummary(summaryData.counts ?? {})
      setJobs(jobsData.content ?? [])
      setTotalJobs(jobsData.totalElements ?? 0)
      setWorkers(getLatestWorkers(workerData ?? []))
      setEvents(eventData ?? [])
      setLastUpdated(new Date())
      setError('')
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'Unable to load dashboard data',
      )
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    const initialFetch = window.setTimeout(() => {
      void refreshData()
    }, 0)

    const interval = window.setInterval(() => {
      void refreshData()
    }, 2000)

    return () => {
      window.clearTimeout(initialFetch)
      window.clearInterval(interval)
    }
  }, [refreshData])

  const onlineWorkers = workers.filter((worker) => worker.online).length
  const offlineWorkers = workers.length - onlineWorkers

  const runningJobs = summary.RUNNING ?? 0
  const queuedJobs = summary.QUEUED ?? 0
  const succeededJobs = summary.SUCCEEDED ?? 0
  const failedJobs = summary.FAILED ?? 0

  const latestClaimByJob = useMemo(() => {
    const map = new Map<string, JobEvent>()

    for (const event of events) {
      if (
        event.eventType === 'JOB_CLAIMED' &&
        !map.has(event.jobId)
      ) {
        map.set(event.jobId, event)
      }
    }

    return map
  }, [events])

  const visibleStatuses = STATUS_ORDER.filter(
    (status) => (summary[status] ?? 0) > 0,
  )

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark">JS</div>
          <div>
            <div className="brand-name">JobScheduler</div>
            <div className="brand-caption">CONTROL PLANE</div>
          </div>
        </div>

        <div className="nav-section-label">WORKSPACE</div>
        <nav className="navigation">
          <a className="nav-item active" href="#overview">
            <span className="nav-icon">▦</span>
            Overview
          </a>
          <a className="nav-item" href="#workers">
            <span className="nav-icon">◉</span>
            Workers
          </a>
          <a className="nav-item" href="#jobs">
            <span className="nav-icon">▤</span>
            Jobs
          </a>
          <a className="nav-item" href="#events">
            <span className="nav-icon">◷</span>
            Event timeline
          </a>
        </nav>

        <div className="sidebar-bottom">
          <div className="environment-label">ENVIRONMENT</div>
          <div className="environment-value">
            <span className="environment-dot" />
            LOCAL DEVELOPMENT
          </div>
          <div className="sidebar-version">Distributed Job Scheduling</div>
        </div>
      </aside>

      <main className="main-content">
        <header className="topbar">
          <div className="breadcrumb">
            Workspace <span>/</span> Overview
          </div>

          <div className="topbar-right">
            <div className="connection-indicator">
              <span className={`connection-dot ${error ? 'offline' : ''}`} />
              {error ? 'API unavailable' : 'API connected'}
            </div>
            <div className="topbar-divider" />
            <div className="last-updated">
              Updated {lastUpdated ? formatTime(lastUpdated.toISOString()) : '—'}
            </div>
            <button
              className="refresh-button"
              type="button"
              onClick={() => void refreshData()}
              title="Refresh dashboard"
            >
              ↻
            </button>
          </div>
        </header>

        <div className="page-content">
          <section className="page-heading" id="overview">
            <div>
              <div className="eyebrow">SYSTEM OVERVIEW</div>
              <h1>Dashboard</h1>
              <p className="page-description">
                Monitor job execution, worker availability, and system activity.
              </p>
            </div>
            <div className="live-indicator">
              <span className="live-dot" />
              LIVE MONITORING
            </div>
          </section>

          {error && (
            <div className="error-banner">
              <span>!</span>
              <div>
                <strong>Unable to refresh dashboard data</strong>
                <p>{error}. Retrying automatically.</p>
              </div>
            </div>
          )}

          {loading && (
            <div className="loading-banner">Connecting to control plane…</div>
          )}

          <section className="metrics-grid">
            <MetricCard
              label="TOTAL JOBS"
              value={totalJobs}
              detail="All recorded jobs"
              accent="neutral"
              symbol="▤"
            />
            <MetricCard
              label="RUNNING"
              value={runningJobs}
              detail="Currently executing"
              accent="blue"
              symbol="▶"
            />
            <MetricCard
              label="QUEUED"
              value={queuedJobs}
              detail="Waiting for workers"
              accent="amber"
              symbol="◷"
            />
            <MetricCard
              label="SUCCEEDED"
              value={succeededJobs}
              detail="Completed successfully"
              accent="green"
              symbol="✓"
            />
            <MetricCard
              label="FAILED"
              value={failedJobs}
              detail="Execution failures"
              accent="red"
              symbol="!"
            />
          </section>

          <section className="overview-grid">
            <div className="panel status-panel">
              <PanelHeading
                title="Job status distribution"
                subtitle="Current state of recorded jobs"
              />
              {visibleStatuses.length === 0 ? (
                <EmptyState text="No jobs recorded yet." />
              ) : (
                <div className="status-distribution">
                  {visibleStatuses.map((status) => {
                    const count = summary[status] ?? 0
                    const percentage =
                      totalJobs > 0 ? (count / totalJobs) * 100 : 0

                    return (
                      <div className="distribution-row" key={status}>
                        <div className="distribution-label">
                          <StatusBadge status={status} />
                          <span className="distribution-count">{count}</span>
                        </div>
                        <div className="distribution-track">
                          <div
                            className={`distribution-fill fill-${status.toLowerCase()}`}
                            style={{ width: `${percentage}%` }}
                          />
                        </div>
                      </div>
                    )
                  })}
                </div>
              )}
            </div>

            <div className="panel worker-summary-panel">
              <PanelHeading
                title="Worker fleet"
                subtitle="Latest registration per worker"
                action={
                  <a className="text-link" href="#workers">
                    View fleet →
                  </a>
                }
              />
              <div className="worker-summary">
                <div className="worker-total">
                  <span className="worker-total-value">{workers.length}</span>
                  <span className="worker-total-label">Registered workers</span>
                </div>
                <div className="worker-health">
                  <div className="health-item">
                    <span className="health-dot online" />
                    <span>Online</span>
                    <strong>{onlineWorkers}</strong>
                  </div>
                  <div className="health-item">
                    <span className="health-dot offline" />
                    <span>Offline</span>
                    <strong>{offlineWorkers}</strong>
                  </div>
                </div>
              </div>
              <div className="worker-summary-footer">
                <span>Heartbeat-based availability</span>
                <span>{onlineWorkers}/{workers.length} active</span>
              </div>
            </div>
          </section>

          <section className="panel workers-panel" id="workers">
            <PanelHeading
              title="Worker fleet"
              subtitle="Registered worker processes and their latest heartbeat"
              action={<span className="panel-count">{workers.length} workers</span>}
            />

            {workers.length === 0 ? (
              <EmptyState text="No workers have registered yet." />
            ) : (
              <div className="worker-grid">
                {workers.map((worker) => (
                  <div className="worker-card" key={worker.id}>
                    <div className="worker-card-top">
                      <div className="worker-avatar">W</div>
                      <StatusBadge status={worker.online ? 'ONLINE' : 'OFFLINE'} />
                    </div>
                    <div className="worker-name">{worker.workerName}</div>
                    <div className="worker-id">ID: {shortId(worker.id)}</div>
                    <div className="worker-meta">
                      <span>Last heartbeat</span>
                      <strong>{formatTime(worker.lastHeartbeat)}</strong>
                    </div>
                    <div className="worker-meta">
                      <span>Started</span>
                      <strong>{formatDate(worker.startedAt)}</strong>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>

          <section className="panel jobs-panel" id="jobs">
            <PanelHeading
              title="Recent jobs"
              subtitle="Latest jobs submitted to the scheduler"
              action={<span className="panel-count">{jobs.length} shown</span>}
            />

            {jobs.length === 0 ? (
              <EmptyState text="No jobs found." />
            ) : (
              <div className="table-wrap">
                <table className="jobs-table">
                  <thead>
                    <tr>
                      <th>JOB ID</th>
                      <th>JOB</th>
                      <th>JOB TYPE</th>
                      <th>PRIORITY</th>
                      <th>STATUS</th>
                      <th>WORKER</th>
                      <th>ATTEMPTS</th>
                      <th>CREATED</th>
                    </tr>
                  </thead>
                  <tbody>
                    {jobs.map((job) => {
                      const claim = latestClaimByJob.get(job.id)

                      return (
                        <tr key={job.id}>
                          <td>
                            <span className="job-id">{shortId(job.id)}</span>
                          </td>
                          <td className="job-type">
                            <div className="job-name">{getJobName(job)}</div>
                          </td>
                          <td className="job-type-value">
                            {job.jobType}
                          </td>
                          <td>
                            <span className={`priority priority-${job.priority.toLowerCase()}`}>
                              {job.priority}
                            </span>
                          </td>
                          <td><StatusBadge status={job.status} /></td>
                          <td className="worker-assignment">
                            {claim?.workerName ?? '—'}
                          </td>
                          <td className="attempt-count">
                            {job.attemptCount}/{job.maxAttempts}
                          </td>
                          <td className="date-cell">{formatDate(job.createdAt)}</td>
                        </tr>
                      )
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <section className="panel events-panel" id="events">
            <PanelHeading
              title="Event timeline"
              subtitle="Recent scheduler and worker activity"
              action={<span className="panel-count">Latest {events.length}</span>}
            />

            {events.length === 0 ? (
              <EmptyState text="No execution events recorded yet." />
            ) : (
              <div className="event-list">
                {events.map((event) => (
                  <div className="event-row" key={event.eventId}>
                    <div className={`event-marker marker-${event.eventType.toLowerCase()}`} />
                    <div className="event-main">
                      <div className="event-title">
                        {EVENT_LABELS[event.eventType] ?? event.eventType.replaceAll('_', ' ')}
                      </div>
                      <div className="event-description">
                        Job <span className="mono">{shortId(event.jobId)}</span>
                        {event.workerName && (
                          <> · Worker <span className="mono">{event.workerName}</span></>
                        )}
                        {event.attemptNumber && (
                          <> · Attempt {event.attemptNumber}</>
                        )}
                      </div>
                    </div>
                    <div className="event-time">{formatTime(event.occurredAt)}</div>
                  </div>
                ))}
              </div>
            )}
          </section>

          <footer className="page-footer">
            <span>Distributed Job Scheduling Platform</span>
            <span>Control plane · Refresh interval 2 seconds</span>
          </footer>
        </div>
      </main>
    </div>
  )
}

function MetricCard({
  label,
  value,
  detail,
  accent,
  symbol,
}: {
  label: string
  value: number
  detail: string
  accent: string
  symbol: string
}) {
  return (
    <div className={`metric-card metric-${accent}`}>
      <div className="metric-top">
        <span className="metric-label">{label}</span>
        <span className="metric-symbol">{symbol}</span>
      </div>
      <div className="metric-value">{value.toLocaleString()}</div>
      <div className="metric-detail">{detail}</div>
    </div>
  )
}

function PanelHeading({
  title,
  subtitle,
  action,
}: {
  title: string
  subtitle: string
  action?: React.ReactNode
}) {
  return (
    <div className="panel-heading">
      <div>
        <h2>{title}</h2>
        <p>{subtitle}</p>
      </div>
      {action}
    </div>
  )
}

function EmptyState({ text }: { text: string }) {
  return <div className="empty-state">{text}</div>
}

export default App
