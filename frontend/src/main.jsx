// import { useEffect, useState } from 'react';
// import { createRoot } from 'react-dom/client';
// import WinBack from './WinBack';

// async function api(path, token, body) {
//   const res = await fetch('/api' + path, {
//     method: body === undefined ? 'GET' : 'POST',
//     headers: { 'Content-Type': 'application/json', ...(token && { Authorization: 'Bearer ' + token }) },
//     body: body && JSON.stringify(body),
//   });
//   if (!res.ok) throw new Error(`Request failed (${res.status})`);
//   const text = await res.text();
//   return text && JSON.parse(text);
// }

// function Login({ onLogin }) {
//   const [c, setC] = useState({ email: '', password: '' });
//   const [error, setError] = useState('');
//   const go = async register => {
//     try {
//       if (register) await api('/auth/register', null, c);
//       onLogin(await api('/auth/login', null, c));
//     } catch (e) { setError(e.message); }
//   };
//   return <>
//     <input placeholder="email" onChange={e => setC({ ...c, email: e.target.value })} />
//     <input placeholder="password (8+)" type="password" onChange={e => setC({ ...c, password: e.target.value })} />
//     <button onClick={() => go(false)}>Log in</button>
//     <button onClick={() => go(true)}>Register</button>
//     <p>{error}</p>
//   </>;
// }

// function Dashboard({ token, role, logout }) {
//   const admin = role === 'ADMIN';
//   const [data, setData] = useState({ m: {}, jobs: [], workers: [] });
//   const [form, setForm] = useState({ type: 'email', payload: '{}', priority: 0, runAt: '' });
//   const [error, setError] = useState('');
//   const load = async () => {
//     try {
//       const [m, jobs, workers] = await Promise.all([
//         api('/metrics', token), api(admin ? '/admin/jobs' : '/jobs', token),
//         admin ? api('/admin/workers', token) : []]);
//       setData({ m, jobs, workers });
//     } catch (e) { setError(e.message); }
//   };
//   useEffect(() => { load(); const t = setInterval(load, 3000); return () => clearInterval(t); }, []);
//   const act = async (path, body) => {
//     try { await api(path, token, body); setError(''); load(); } catch (e) { setError(e.message); }
//   };
//   const submit = () => {
//     try {
//       act('/jobs', { ...form, payload: JSON.parse(form.payload), priority: +form.priority,
//         runAt: form.runAt ? new Date(form.runAt).toISOString() : null });
//     } catch { setError('Data must be valid JSON'); }
//   };
//   const field = k => ({ value: form[k], onChange: e => setForm({ ...form, [k]: e.target.value }) });
//   const { m, jobs, workers } = data;
//   return <>
//     <button onClick={logout}>Log out</button>
//     {admin && <WinBack api={api} token={token} />}
//     <h2>Jobs</h2>
//     <p>Queue: {m.queue_size} · Success: {m.success_rate == null ? '-' : (m.success_rate * 100).toFixed(1) + '%'} · Avg: {m.avg_ms == null ? '-' : Math.round(m.avg_ms) + ' ms'}</p>
//     <select {...field('type')}><option>email</option><option>sleep</option><option>fail</option></select>
//     <input {...field('payload')} />
//     <input type="number" min="0" max="10" {...field('priority')} />
//     <input type="datetime-local" {...field('runAt')} />
//     <button onClick={submit}>Submit</button>
//     <p>{error}</p>
//     <table><thead><tr><th>ID</th><th>Type</th><th>Status</th><th>Attempts</th><th></th></tr></thead>
//       <tbody>{jobs.map(j => <tr key={j.id}><td>{j.id}</td><td>{j.type}</td><td>{j.status}</td><td>{j.attempts}</td><td>
//         {!admin && ['PENDING', 'FAILED'].includes(j.status) && <button onClick={() => act(`/jobs/${j.id}/cancel`, null)}>Cancel</button>}
//         {admin && j.status === 'DEAD' && <button onClick={() => act(`/admin/jobs/${j.id}/rerun`, null)}>Rerun</button>}
//       </td></tr>)}</tbody></table>
//     {admin && <ul>{workers.map(w => <li key={w.id}>{w.id}: {w.alive ? 'alive' : 'gone'}</li>)}</ul>}
//   </>;
// }

// function App() {
//   const [session, setSession] = useState(null);
//   return <main style={{ fontFamily: 'system-ui', maxWidth: 800, margin: 'auto' }}>
//     <h1>Customer Win-Back Agent</h1>
//     {session ? <Dashboard {...session} logout={() => setSession(null)} /> : <Login onLogin={setSession} />}
//   </main>;
// }
// createRoot(document.getElementById('root')).render(<App />);



import { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import WinBack from './WinBack';
import './styles.css';

async function api(path, token, body) {
  const res = await fetch('/api' + path, {
    method: body === undefined ? 'GET' : 'POST',
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: 'Bearer ' + token }) },
    body: body && JSON.stringify(body),
  });
  if (!res.ok) throw new Error(`Request failed (${res.status})`);
  const text = await res.text();
  return text && JSON.parse(text);
}

function Login({ onLogin }) {
  const [c, setC] = useState({ email: '', password: '' });
  const [error, setError] = useState('');
  const go = async register => {
    try {
      if (register) await api('/auth/register', null, c);
      onLogin(await api('/auth/login', null, c));
    } catch (e) { setError(e.message); }
  };
  return <div className="panel login">
    <h2>Log in</h2>
    <input placeholder="email" onChange={e => setC({ ...c, email: e.target.value })} />
    <input placeholder="password (8+)" type="password" onChange={e => setC({ ...c, password: e.target.value })} />
    <button className="primary" onClick={() => go(false)}>Log in</button>
    <button onClick={() => go(true)}>Register</button>
    <p className="error">{error}</p>
  </div>;
}

function Dashboard({ token, role, logout }) {
  const admin = role === 'ADMIN';
  const [data, setData] = useState({ m: {}, jobs: [], workers: [] });
  const [form, setForm] = useState({ type: 'email', payload: '{}', priority: 0, runAt: '' });
  const [error, setError] = useState('');
  const load = async () => {
    try {
      const [m, jobs, workers] = await Promise.all([
        api('/metrics', token), api(admin ? '/admin/jobs' : '/jobs', token),
        admin ? api('/admin/workers', token) : []]);
      setData({ m, jobs, workers });
    } catch (e) { setError(e.message); }
  };
  useEffect(() => { load(); const t = setInterval(load, 3000); return () => clearInterval(t); }, []);
  const act = async (path, body) => {
    try { await api(path, token, body); setError(''); load(); } catch (e) { setError(e.message); }
  };
  const submit = () => {
    try {
      act('/jobs', { ...form, payload: JSON.parse(form.payload), priority: +form.priority,
        runAt: form.runAt ? new Date(form.runAt).toISOString() : null });
    } catch { setError('Data must be valid JSON'); }
  };
  const field = k => ({ value: form[k], onChange: e => setForm({ ...form, [k]: e.target.value }) });
  const { m, jobs, workers } = data;
  return <>
    <div className="bar"><span className="mute">{admin ? `${workers.filter(w => w.alive).length} worker(s) online` : ''}</span><button onClick={logout}>Log out</button></div>
    {admin && <WinBack api={api} token={token} />}
    <details className="panel" open={!admin}>
    <summary>Job queue details</summary>
    <p>Queue: {m.queue_size} · Success: {m.success_rate == null ? '-' : (m.success_rate * 100).toFixed(1) + '%'} · Avg: {m.avg_ms == null ? '-' : Math.round(m.avg_ms) + ' ms'}</p>
    <div className="row"><select {...field('type')}><option>email</option><option>sleep</option><option>fail</option></select>
    <input {...field('payload')} />
    <input type="number" min="0" max="10" {...field('priority')} />
    <input type="datetime-local" {...field('runAt')} />
    <button onClick={submit}>Submit job</button></div>
    <p className="error">{error}</p>
    <div className="scroll"><table><thead><tr><th>ID</th><th>Type</th><th>Status</th><th>Attempts</th><th></th></tr></thead>
      <tbody>{jobs.map(j => <tr key={j.id}><td>{j.id}</td><td>{j.type}</td><td>{j.status}</td><td>{j.attempts}</td><td>
        {!admin && ['PENDING', 'FAILED'].includes(j.status) && <button onClick={() => act(`/jobs/${j.id}/cancel`, null)}>Cancel</button>}
        {admin && j.status === 'DEAD' && <button onClick={() => act(`/admin/jobs/${j.id}/rerun`, null)}>Rerun</button>}
      </td></tr>)}</tbody></table></div>
    </details>
  </>;
}

function App() {
  const [session, setSession] = useState(null);
  return <main>
    <header><div><h1>Customer Win-Back Agent</h1><p>AI drafts the message. You decide what gets sent.</p></div></header>
    {session ? <Dashboard {...session} logout={() => setSession(null)} /> : <Login onLogin={setSession} />}
  </main>;
}
createRoot(document.getElementById('root')).render(<App />);
