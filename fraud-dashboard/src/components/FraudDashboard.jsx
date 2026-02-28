import React, { useState, useEffect, useRef } from 'react'
import { Client } from '@stomp/stompjs'
import axios from 'axios'

// Use the prebuilt UMD bundle to avoid Vite/CommonJS compatibility issues
// SockJS is loaded via the script tag in index.html

const API = import.meta.env.VITE_API_URL || 'http://localhost:8080'
const ANALYST_ID = 'analyst_1'

// ── Styles ────────────────────────────────────────────────────────────────────

const s = {
  page:    { minHeight: '100vh', padding: '24px', background: '#0f172a' },
  header:  { display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '24px' },
  title:   { fontSize: '22px', fontWeight: '700', color: '#f1f5f9', letterSpacing: '-0.5px' },
  dot:     (connected) => ({
    display: 'inline-block', width: '10px', height: '10px', borderRadius: '50%',
    background: connected ? '#22c55e' : '#ef4444',
    marginRight: '8px', boxShadow: connected ? '0 0 8px #22c55e' : 'none',
  }),
  badge:   { fontSize: '13px', color: '#94a3b8' },
  stats:   { display: 'flex', gap: '16px', marginBottom: '24px' },
  card:    { flex: 1, background: '#1e293b', borderRadius: '12px', padding: '20px', border: '1px solid #334155' },
  cardVal: { fontSize: '32px', fontWeight: '700', color: '#f1f5f9', marginBottom: '4px' },
  cardLbl: { fontSize: '13px', color: '#64748b', textTransform: 'uppercase', letterSpacing: '0.05em' },
  table:   { width: '100%', borderCollapse: 'collapse' },
  th:      { textAlign: 'left', padding: '12px 16px', fontSize: '12px', fontWeight: '600',
             color: '#64748b', textTransform: 'uppercase', letterSpacing: '0.05em',
             borderBottom: '1px solid #334155' },
  tr:      (fresh) => ({
    background: fresh ? 'rgba(239,68,68,0.08)' : 'transparent',
    transition: 'background 1.5s ease',
    borderBottom: '1px solid #1e293b',
  }),
  td:      { padding: '14px 16px', fontSize: '14px', color: '#cbd5e1', verticalAlign: 'middle' },
  risk:    (score) => ({
    display: 'inline-block', padding: '3px 10px', borderRadius: '20px', fontWeight: '600',
    fontSize: '13px',
    background: score > 85 ? 'rgba(239,68,68,0.2)'  : 'rgba(234,179,8,0.2)',
    color:      score > 85 ? '#f87171'               : '#fbbf24',
  }),
  btnApprove: {
    padding: '6px 14px', borderRadius: '8px', border: 'none', cursor: 'pointer',
    background: 'rgba(34,197,94,0.15)', color: '#4ade80', fontWeight: '600', fontSize: '13px',
    marginRight: '8px', transition: 'background 0.2s',
  },
  btnBlock: {
    padding: '6px 14px', borderRadius: '8px', border: 'none', cursor: 'pointer',
    background: 'rgba(239,68,68,0.15)', color: '#f87171', fontWeight: '600', fontSize: '13px',
    transition: 'background 0.2s',
  },
  empty:   { textAlign: 'center', padding: '64px', color: '#475569', fontSize: '15px' },
  tableWrap: { background: '#1e293b', borderRadius: '12px', border: '1px solid #334155', overflow: 'hidden' },
  tableHead: { background: '#0f172a' },
  toastWrap: { position: 'fixed', bottom: '24px', right: '24px', display: 'flex', flexDirection: 'column', gap: '10px', zIndex: 100 },
  toast:   { background: '#1e293b', border: '1px solid #ef4444', borderRadius: '10px',
             padding: '14px 18px', color: '#f1f5f9', fontSize: '14px', minWidth: '280px',
             boxShadow: '0 4px 20px rgba(0,0,0,0.5)' },
  toastTitle: { color: '#f87171', fontWeight: '700', marginBottom: '4px' },
}

// ── Helpers ───────────────────────────────────────────────────────────────────

function fmt(ms) {
  return new Date(ms).toLocaleTimeString()
}

function shortId(id) {
  return id ? id.slice(0, 8) + '…' : '—'
}

// ── Component ─────────────────────────────────────────────────────────────────

export default function FraudDashboard() {
  const [queue, setQueue]           = useState([])           // CHALLENGE transactions
  const [freshIds, setFreshIds]     = useState(new Set())    // IDs that just arrived (highlight)
  const [connected, setConnected]   = useState(false)
  const [toasts, setToasts]         = useState([])           // alert toasts
  const [loading, setLoading]       = useState(true)
  const stompRef = useRef(null)

  // ── 1. Fetch existing queue on mount ───────────────────────────────────────
  useEffect(() => {
    axios.get(`${API}/api/analyst/queue`)
      .then(res => setQueue(res.data))
      .catch(() => {})
      .finally(() => setLoading(false))
  }, [])

  // ── 2. Connect WebSocket ───────────────────────────────────────────────────
  useEffect(() => {
    const client = new Client({
      // window.SockJS is injected by the CDN script tag in index.html
      webSocketFactory: () => new window.SockJS(`${API}/ws-fraud-alert`),

      onConnect: () => {
        setConnected(true)

        client.subscribe('/topic/suspicious-transactions', (msg) => {
          const txn = JSON.parse(msg.body)

          // Add to top of queue (already persisted by backend)
          setQueue(prev => {
            if (prev.some(t => t.transactionId === txn.transactionId)) return prev
            return [txn, ...prev]
          })

          // Flash row highlight
          setFreshIds(prev => new Set([...prev, txn.transactionId]))
          setTimeout(() => {
            setFreshIds(prev => { const s = new Set(prev); s.delete(txn.transactionId); return s })
          }, 3000)

          // Toast notification
          const id = Date.now()
          setToasts(prev => [...prev, { id, txn }])
          setTimeout(() => setToasts(prev => prev.filter(t => t.id !== id)), 5000)
        })
      },

      onDisconnect: () => setConnected(false),
      onStompError: ()  => setConnected(false),
      reconnectDelay: 5000,
    })

    client.activate()
    stompRef.current = client
    return () => client.deactivate()
  }, [])

  // ── 3. Analyst decision ────────────────────────────────────────────────────
  async function handleDecision(transactionId, decision) {
    try {
      await axios.post(`${API}/api/analyst/decision`, {
        transactionId,
        decision,
        analystId: ANALYST_ID,
      })
      setQueue(prev => prev.filter(t => t.transactionId !== transactionId))
    } catch (err) {
      alert(`Failed to submit decision: ${err?.response?.data?.detail || err.message}`)
    }
  }

  // ── Derived stats ──────────────────────────────────────────────────────────
  const highest = queue.length ? Math.max(...queue.map(t => t.mlRiskScore)) : 0

  // ── Render ─────────────────────────────────────────────────────────────────
  return (
    <div style={s.page}>

      {/* Header */}
      <div style={s.header}>
        <div>
          <div style={s.title}>
            Fraud Command Center
          </div>
          <div style={s.badge}>
            <span style={s.dot(connected)} />
            {connected ? 'Live feed connected' : 'Connecting…'}
          </div>
        </div>
        <div style={{ fontSize: '13px', color: '#475569' }}>
          Analyst: {ANALYST_ID}
        </div>
      </div>

      {/* Stats */}
      <div style={s.stats}>
        <div style={s.card}>
          <div style={{ ...s.cardVal, color: queue.length > 0 ? '#f87171' : '#4ade80' }}>
            {queue.length}
          </div>
          <div style={s.cardLbl}>Pending Review</div>
        </div>
        <div style={s.card}>
          <div style={s.cardVal}>{highest > 0 ? highest.toFixed(1) : '—'}</div>
          <div style={s.cardLbl}>Highest Risk Score</div>
        </div>
        <div style={s.card}>
          <div style={{ ...s.cardVal, color: '#22c55e' }}>
            {connected ? 'Active' : 'Offline'}
          </div>
          <div style={s.cardLbl}>WebSocket Status</div>
        </div>
      </div>

      {/* Queue table */}
      <div style={s.tableWrap}>
        <table style={s.table}>
          <thead style={s.tableHead}>
            <tr>
              {['Transaction ID', 'User ID', 'Amount', 'Risk Score', 'Merchant', 'Time', 'Actions'].map(h => (
                <th key={h} style={s.th}>{h}</th>
              ))}
            </tr>
          </thead>
          <tbody>
            {loading ? (
              <tr><td colSpan={7} style={s.empty}>Loading queue…</td></tr>
            ) : queue.length === 0 ? (
              <tr><td colSpan={7} style={s.empty}>
                No suspicious transactions pending review.
              </td></tr>
            ) : (
              queue.map(txn => (
                <tr key={txn.transactionId} style={s.tr(freshIds.has(txn.transactionId))}>
                  <td style={{ ...s.td, fontFamily: 'monospace', fontSize: '13px' }}>
                    {shortId(txn.transactionId)}
                  </td>
                  <td style={s.td}>{txn.userId}</td>
                  <td style={{ ...s.td, fontWeight: '600' }}>
                    ${txn.amount?.toFixed(2)}
                  </td>
                  <td style={s.td}>
                    <span style={s.risk(txn.mlRiskScore)}>
                      {txn.mlRiskScore?.toFixed(1)}
                    </span>
                  </td>
                  <td style={{ ...s.td, color: '#64748b' }}>
                    {txn.merchantId || '—'}
                  </td>
                  <td style={{ ...s.td, color: '#64748b', fontSize: '13px' }}>
                    {txn.createdAt ? fmt(txn.createdAt) : '—'}
                  </td>
                  <td style={s.td}>
                    <button style={s.btnApprove}
                      onClick={() => handleDecision(txn.transactionId, 'MANUAL_APPROVED')}>
                      Approve
                    </button>
                    <button style={s.btnBlock}
                      onClick={() => handleDecision(txn.transactionId, 'CONFIRMED_FRAUD')}>
                      Confirm Fraud
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {/* Toast notifications for live alerts */}
      <div style={s.toastWrap}>
        {toasts.map(({ id, txn }) => (
          <div key={id} style={s.toast}>
            <div style={s.toastTitle}>⚠ Suspicious Transaction</div>
            <div>User: <strong>{txn.userId}</strong></div>
            <div>Amount: <strong>${txn.amount?.toFixed(2)}</strong> &nbsp;|&nbsp; Risk: <strong>{txn.mlRiskScore?.toFixed(1)}</strong></div>
          </div>
        ))}
      </div>

    </div>
  )
}
