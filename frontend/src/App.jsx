import { useEffect, useRef, useState } from 'react'

const API_BASE = import.meta.env.VITE_API_BASE || ''
const WS_BASE = import.meta.env.VITE_WS_BASE || (location.protocol === 'https:' ? 'wss://' : 'ws://') + location.host

export default function App() {
  const [tab, setTab] = useState('feed')
  const [match, setMatch] = useState(null)
  const [balls, setBalls] = useState([])
  const [chat, setChat] = useState([])
  const [leaderboard, setLeaderboard] = useState([])
  const [summary, setSummary] = useState([])
  const [question, setQuestion] = useState('')
  const [answer, setAnswer] = useState('')
  const [chatText, setChatText] = useState('')
  const [msgStatus, setMsgStatus] = useState('')
  const [predStatus, setPredStatus] = useState('')
  const [bannerError, setBannerError] = useState('')
  const [token, setToken] = useState(localStorage.getItem('kb_token') || '')
  const [user, setUser] = useState(() => {
    try { return JSON.parse(localStorage.getItem('kb_user')) } catch { return null }
  })
  const [email, setEmail] = useState('fan@krikbuzz.live')
  const [password, setPassword] = useState('fan123')
  const lastSeqRef = useRef(parseInt(localStorage.getItem('kb_last_seq') || '0', 10) || 0)

  const loadInitial = async () => {
    try {
      setBannerError('')
      const mRes = await fetch(`${API_BASE}/api/matches`)
      if (!mRes.ok) throw new Error('Unable to load matches')
      const list = await mRes.json()
      const demo = list.find(m => m.id === 'demo') || list[0]
      if (demo) setMatch(demo)
      const lb = await fetch(`${API_BASE}/api/matches/demo/leaderboard`).then(r => r.json())
      setLeaderboard(lb.leaderboard || [])
      const ch = await fetch(`${API_BASE}/api/matches/demo/chat`).then(r => r.json())
      setChat(ch.messages || [])
      const sm = await fetch(`${API_BASE}/api/matches/demo/summary`).then(r => r.json())
      setSummary(sm.highlights || [])
    } catch (err) {
      setBannerError(err.message || 'Network error')
    }
  }

  useEffect(() => {
    loadInitial()
    let ws, closed = false
    const connect = () => {
      ws = new WebSocket(`${WS_BASE}/ws?matchId=demo&since=${lastSeqRef.current}`)
      ws.onmessage = (ev) => {
        const data = JSON.parse(ev.data)
        if (data.type === 'ball') {
          if (data.seq <= lastSeqRef.current) return
          lastSeqRef.current = data.seq
          localStorage.setItem('kb_last_seq', String(data.seq))
          setBalls(prev => [data, ...prev].slice(0, 60))
          if (data.score) setMatch(prev => prev ? { ...prev, ...data.score } : data.score)
        } else if (data.type === 'chat') {
          setChat(prev => [...prev, data])
        }
      }
      ws.onclose = () => { if (!closed) setTimeout(connect, 2000) }
    }
    connect()
    return () => { closed = true; ws?.close() }
  }, [])

  const login = async (e) => {
    e.preventDefault(); setBannerError('')
    const r = await fetch(`${API_BASE}/api/auth/login`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, password })
    })
    const d = await r.json()
    if (r.ok) {
      setToken(d.token); setUser(d.user)
      localStorage.setItem('kb_token', d.token); localStorage.setItem('kb_user', JSON.stringify(d.user))
    } else setBannerError(d.error || 'Login failed')
  }

  const logout = () => {
    setToken(''); setUser(null)
    localStorage.removeItem('kb_token'); localStorage.removeItem('kb_user')
  }

  const sendPrediction = async (bucket) => {
    setPredStatus('')
    if (!token) { setPredStatus('Please log in first.'); return }
    const currentOver = match?.overs ? parseInt(String(match.overs).split('.')[0], 10) : 0
    const r = await fetch(`${API_BASE}/api/matches/demo/predictions`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
      body: JSON.stringify({ innings: match?.innings || 1, over: currentOver + 1, bucket })
    })
    const d = await r.json()
    setPredStatus(r.ok ? `Locked ${bucket} for Over ${currentOver + 1}!` : (d.error || 'Error'))
  }

  const sendChat = async (e) => {
    e.preventDefault(); setMsgStatus('')
    if (!token) { setMsgStatus('Please log in first.'); return }
    const r = await fetch(`${API_BASE}/api/matches/demo/chat`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
      body: JSON.stringify({ text: chatText })
    })
    const d = await r.json()
    if (r.ok) setChatText('')
    else setMsgStatus(d.error || `Blocked (${r.status})`)
  }

  const askMatch = async (e) => {
    e.preventDefault()
    const r = await fetch(`${API_BASE}/api/matches/demo/ask`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ question })
    })
    const d = await r.json()
    setAnswer(d.answer || '')
  }

  return (
    <div className="app">
      <header className="header">
        <h1>Krikbuzz Live</h1>
        <span className="badge" role="status">LIVE</span>
      </header>

      {bannerError && <div className="card error" role="alert">{bannerError}</div>}

      <section className="card" aria-label="Live Scoreboard">
        <div>{match?.title || 'Loading match...'}</div>
        <div className="score">{match ? `${match.runs ?? match.totalRuns ?? 0}/${match.wickets ?? 0}` : '--'}</div>
        <div className="meta">Overs: {match?.overs || '0.0'} • CRR: {match?.runRate ?? 0}</div>
      </section>

      {!user ? (
        <form className="card" onSubmit={login}>
          <div className="meta">Sign in (demo: fan@krikbuzz.live / fan123)</div>
          <div className="row">
            <input value={email} onChange={e => setEmail(e.target.value)} aria-label="Email" />
            <input type="password" value={password} onChange={e => setPassword(e.target.value)} aria-label="Password" />
            <button className="primary" type="submit">Login</button>
          </div>
        </form>
      ) : (
        <div className="card meta" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <span>Signed in as <strong>{user.name}</strong> ({user.role})</span>
          <button type="button" onClick={logout}>Sign out</button>
        </div>
      )}

      <nav className="tabs" role="tablist">
        {['feed', 'predict', 'chat', 'ask', 'summary'].map(t => (
          <button key={t} role="tab" aria-selected={tab === t} className={`tab ${tab === t ? 'active' : ''}`} onClick={() => setTab(t)}>
            {t.toUpperCase()}
          </button>
        ))}
      </nav>

      {tab === 'feed' && (
        <section className="card">
          {balls.length === 0 ? <div className="meta">Waiting for next delivery...</div> : balls.map(b => (
            <div key={b.seq} className={`ball ${b.isWicket ? 'wicket' : (b.runs >= 4 ? 'boundary' : '')}`}>
              <strong>{b.over}.{b.ballInOver}</strong> — {b.commentary}
            </div>
          ))}
        </section>
      )}

      {tab === 'predict' && (
        <section className="card">
          <div>Predict runs for next over:</div>
          <div className="row">
            {['0-5', '6-10', '11+'].map(bk => (
              <button key={bk} className="primary" onClick={() => sendPrediction(bk)}>{bk}</button>
            ))}
          </div>
          {predStatus && <div className="success">{predStatus}</div>}
          <h3 style={{ marginTop: 14 }}>Leaderboard</h3>
          {leaderboard.length === 0 ? <div className="meta">No scored predictions yet.</div> : leaderboard.map((p, i) => (
            <div key={i} className="meta">{i + 1}. {p.name}: {p.points} pts</div>
          ))}
        </section>
      )}

      {tab === 'chat' && (
        <section className="card">
          <div style={{ maxHeight: 240, overflowY: 'auto' }}>
            {chat.length === 0 ? <div className="meta">No messages yet.</div> : chat.map((m, i) => (
              <div key={i} className="meta"><strong>{m.userName}:</strong> {m.text}</div>
            ))}
          </div>
          <form className="row" onSubmit={sendChat}>
            <input value={chatText} onChange={e => setChatText(e.target.value)} placeholder="Say something..." aria-label="Chat message" />
            <button className="primary" type="submit">Send</button>
          </form>
          {msgStatus && <div className="error" role="alert">{msgStatus}</div>}
        </section>
      )}

      {tab === 'ask' && (
        <section className="card">
          <form className="row" onSubmit={askMatch}>
            <input value={question} onChange={e => setQuestion(e.target.value)} placeholder="Who is the top scorer?" aria-label="Ask the match" />
            <button className="primary" type="submit">Ask</button>
          </form>
          {answer && <div style={{ marginTop: 10 }}>{answer}</div>}
        </section>
      )}

      {tab === 'summary' && (
        <section className="card">
          <h3>Innings Highlights</h3>
          {summary.length === 0 ? <div className="meta">No summary available yet.</div> : summary.map((h, i) => (
            <div key={i} className="meta">• {h}</div>
          ))}
        </section>
      )}
    </div>
  )
}
