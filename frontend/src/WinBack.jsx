// // import { useEffect, useState } from 'react';

// // export default function WinBack({ api, token }) {
// //   const [rows, setRows] = useState([]);
// //   const [note, setNote] = useState('');
// //   const load = () => api('/admin/winback', token).then(setRows).catch(e => setNote(e.message));
// //   useEffect(() => { load(); const t = setInterval(load, 3000); return () => clearInterval(t); }, []);
// //   const post = async path => {
// //     try {
// //       const r = await api('/admin/winback' + path, token, null);
// //       setNote(r ? `Created ${r.created} jobs` : 'Saved');
// //       load();
// //     } catch (e) { setNote(e.message); }
// //   };
// //   return <section>
// //     <h2>Customer win-back</h2>
// //     <button onClick={() => post('/run')}>Start win-back run</button> <span>{note}</span>
// //     {rows.map(r => <article key={r.job_id} style={{ border: '1px solid #ccc', padding: 8, margin: '8px 0' }}>
// //       <b>{r.name}</b> · job {r.job_id} · {r.status}
// //       {r.subject && <><p><b>{r.subject}</b></p><p style={{ whiteSpace: 'pre-wrap' }}>{r.body}</p></>}
// //       <p><small>Why: {r.reason}<br />Steps: {r.steps || 'none'}</small></p>
// //       {r.status === 'PENDING_APPROVAL' && <>
// //         <button onClick={() => post(`/${r.job_id}/approve`)}>Approve</button>{' '}
// //         <button onClick={() => post(`/${r.job_id}/reject`)}>Reject</button></>}
// //     </article>)}
// //   </section>;
// // }


// import { useEffect, useState } from 'react';

// const css = `
// body{margin:0;background:#f4f6fb;color:#1c2333}
// main{padding:24px 16px}
// button{background:#3949ab;color:#fff;border:0;border-radius:6px;padding:8px 14px;cursor:pointer}
// button.no{background:#c62828}
// input,select{padding:7px;margin:0 6px 6px 0;border:1px solid #c5cbda;border-radius:6px}
// table{width:100%;background:#fff;border-collapse:collapse;margin-top:8px}
// td,th{padding:8px;border-bottom:1px solid #e4e7f0;text-align:left}
// .card{background:#fff;border:1px solid #e4e7f0;border-radius:10px;padding:16px;margin:12px 0}
// .badge{float:right;font-size:12px;font-weight:600;padding:3px 10px;border-radius:99px;background:#e8eaf0}
// .PENDING_APPROVAL{background:#fff1c2}.SENT{background:#d3f2d9}.REJECTED{background:#fbd5d5}
// .step{display:inline-block;font-size:12px;background:#eef0fb;border-radius:6px;padding:3px 8px;margin:0 6px 6px 0}
// `;

// export default function WinBack({ api, token }) {
//   const [rows, setRows] = useState([]);
//   const [note, setNote] = useState('');
//   const load = () => api('/admin/winback', token).then(setRows).catch(e => setNote(e.message));
//   useEffect(() => { load(); const t = setInterval(load, 3000); return () => clearInterval(t); }, []);
//   const post = async path => {
//     try {
//       const r = await api('/admin/winback' + path, token, null);
//       setNote(r ? `Created ${r.created} jobs` : 'Saved');
//       load();
//     } catch (e) { setNote(e.message); }
//   };
//   return <section>
//     <style>{css}</style>
//     <h2>Customer win-back</h2>
//     <button onClick={() => post('/run')}>Start win-back run</button> <span>{note}</span>
//     {rows.map(r => <article key={r.job_id} className="card">
//       <span className={'badge ' + r.status}>{r.status.replace('_', ' ')}</span>
//       <b>{r.name}</b> <small>job {r.job_id}</small>
//       {r.subject && <><p><b>{r.subject}</b></p><p style={{ whiteSpace: 'pre-wrap' }}>{r.body}</p></>}
//       <p><small>Why: {r.reason}</small></p>
//       <div>{r.steps ? r.steps.split(', ').map((s, i) => <span key={i} className="step">{i + 1}. {s}</span>) : <small>No tools used</small>}</div>
//       {r.status === 'PENDING_APPROVAL' && <p>
//         <button onClick={() => post(`/${r.job_id}/approve`)}>Approve</button>{' '}
//         <button className="no" onClick={() => post(`/${r.job_id}/reject`)}>Reject</button></p>}
//     </article>)}
//   </section>;
// }





import { useEffect, useState } from 'react';

const LABEL = { PENDING_APPROVAL: 'Needs your approval', SENT: 'Sent (simulated)', REJECTED: 'Rejected', SKIPPED: 'Skipped' };
const STEP = { get_profile: 'Read profile', get_activity: 'Checked activity', get_complaints: 'Read complaints', invalid: 'Invalid reply' };

export default function WinBack({ api, token }) {
  const [rows, setRows] = useState([]);
  const [note, setNote] = useState('');
  const load = () => api('/admin/winback', token).then(setRows).catch(e => setNote(e.message));
  useEffect(() => { load(); const t = setInterval(load, 3000); return () => clearInterval(t); }, []);
  const post = async path => {
    try {
      const r = await api('/admin/winback' + path, token, null);
      setNote(r ? `Created ${r.created} jobs` : 'Saved');
      load();
    } catch (e) { setNote(e.message); }
  };
  const count = s => rows.filter(r => r.status === s).length;
  return <section>
    <div className="bar">
      <h2>Customers to win back</h2>
      <div className="row"><span className="mute" role="status">{note}</span>
        <button className="primary" onClick={() => post('/run')}>Start win-back run</button></div>
    </div>
    <div className="counts">{Object.keys(LABEL).map(s => <span key={s}><b>{count(s)}</b>{LABEL[s]}</span>)}</div>
    {!rows.length && <p className="panel mute">No results yet. Start a run, and drafts will appear here as the agent finishes them.</p>}
    {rows.map(r => <article key={r.job_id} className={`panel draft ${r.status}`}>
      <div className="bar"><h2>{r.name}</h2><span className="pill">{LABEL[r.status]}</span></div>
      <ul className="steps">{(r.steps ? r.steps.split(', ') : []).map((s, i) => {
        const [tool, ms] = s.split(' ');
        return <li key={i}>{STEP[tool] || tool} <span className="mute">{ms} ms</span></li>;
      })}</ul>
      {r.subject && <div className="mail"><b>{r.subject}</b>{'\n\n'}{r.body}</div>}
      <p className="mute">Why: {r.reason}</p>
      {r.status === 'PENDING_APPROVAL' && <div className="row">
        <button className="primary" onClick={() => post(`/${r.job_id}/approve`)}>Approve</button>
        <button onClick={() => post(`/${r.job_id}/reject`)}>Reject</button></div>}
    </article>)}
  </section>;
}
