import {
  Chart as ChartJS,
  CategoryScale,
  LinearScale,
  BarElement,
  LineElement,
  PointElement,
  ArcElement,
  Tooltip,
  Legend,
  Filler,
} from 'chart.js';
import { Bar, Line, Doughnut } from 'react-chartjs-2';

ChartJS.register(
  CategoryScale,
  LinearScale,
  BarElement,
  LineElement,
  PointElement,
  ArcElement,
  Tooltip,
  Legend,
  Filler,
);

const SEVERITY_COLORS = {
  CRITICAL: '#dc2626',
  HIGH: '#ea580c',
  MEDIUM: '#d97706',
  LOW: '#16a34a',
  NONE: '#94a3b8',
};

const EFFECTIVENESS_COLORS = {
  IMPROVED: '#16a34a',
  NO_CHANGE: '#64748b',
  DECLINED: '#dc2626',
  PENDING_REEVALUATION: '#0284c7',
  UNKNOWN: '#94a3b8',
};

const chartOptions = {
  responsive: true,
  maintainAspectRatio: false,
  plugins: { legend: { display: false } },
};

export function AtRiskBySeverityChart({ byLevel }) {
  const levels = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'];
  const labels = levels.filter((l) => (byLevel?.[l] ?? 0) > 0);
  const displayLabels = labels.length ? labels : levels;
  const values = displayLabels.map((l) => byLevel?.[l] ?? 0);
  const colors = displayLabels.map((l) => SEVERITY_COLORS[l] || '#64748b');

  return (
    <div className="chart-wrap">
      <Bar
        data={{
          labels: displayLabels,
          datasets: [{
            label: 'Employees',
            data: values,
            backgroundColor: colors,
            borderRadius: 6,
          }],
        }}
        options={{
          ...chartOptions,
          scales: {
            y: { beginAtZero: true, ticks: { stepSize: 1 } },
          },
        }}
      />
    </div>
  );
}

export function RiskEvaluationTrendChart({ trend }) {
  const points = trend?.length ? trend : [];
  const labels = points.map((p) => {
    const d = p.date || '';
    return d.length >= 10 ? d.slice(5) : d;
  });
  const values = points.map((p) => p.evaluations ?? 0);
  const hasData = values.some((v) => v > 0);

  return (
    <div className="chart-wrap">
      {hasData ? (
        <Line
          data={{
            labels,
            datasets: [{
              label: 'Rule hits (7 days)',
              data: values,
              borderColor: '#0284c7',
              backgroundColor: 'rgba(2, 132, 199, 0.12)',
              fill: true,
              tension: 0.35,
              pointRadius: 3,
            }],
          }}
          options={{
            ...chartOptions,
            scales: {
              y: { beginAtZero: true, ticks: { stepSize: 1 } },
            },
          }}
        />
      ) : (
        <p className="chart-empty">Run risk evaluation to populate the trend.</p>
      )}
    </div>
  );
}

export function InterventionEffectivenessChart({ breakdown, rate }) {
  const entries = Object.entries(breakdown || {}).filter(([, v]) => v > 0);
  const labels = entries.length ? entries.map(([k]) => k.replace(/_/g, ' ')) : ['No outcomes yet'];
  const values = entries.length ? entries.map(([, v]) => v) : [1];
  const colors = entries.length
    ? entries.map(([k]) => EFFECTIVENESS_COLORS[k] || '#64748b')
    : ['#e2e8f0'];

  return (
    <div className="chart-wrap">
      <Doughnut
        data={{
          labels,
          datasets: [{
            data: values,
            backgroundColor: colors,
            borderWidth: 0,
          }],
        }}
        options={{
          ...chartOptions,
          plugins: {
            legend: { display: true, position: 'bottom' },
            tooltip: {
              callbacks: {
                label: (ctx) => {
                  const total = values.reduce((a, b) => a + b, 0);
                  const pct = total ? Math.round((ctx.raw / total) * 100) : 0;
                  return `${ctx.label}: ${ctx.raw} (${pct}%)`;
                },
              },
            },
          },
        }}
      />
      {rate != null && (
        <p className="chart-caption">{rate}% marked improved (org-wide)</p>
      )}
    </div>
  );
}
