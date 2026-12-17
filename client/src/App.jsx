import { useState, useEffect, useRef, useCallback } from 'react';

const API = import.meta.env.VITE_API || 'http://localhost:8081/api';
// [ms between ticks, actions per tick] for slider values 1..10
const SPEEDS = [[1000,1],[600,1],[350,1],[200,1],[100,1],[50,1],[25,1],[20,3],[20,8],[20,25]];
const MAX_CHECKS = 3; // how many times the player may press Check per game
const copy = g => g.map(r => [...r]);
const fmt = s => `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`;

export default function App() {
  const [difficulty, setDifficulty] = useState('medium');
  const [name, setName] = useState('');
  const [puzzle, setPuzzle] = useState(null);      // original puzzle (0 = empty)
  const [solution, setSolution] = useState(null);  // used for instant wrong-move check
  const [board, setBoard] = useState(null);        // what the player has typed
  const [sel, setSel] = useState(null);            // selected cell [r, c]
  const [seconds, setSeconds] = useState(0);
  const [running, setRunning] = useState(false);
  const [submitWrong, setSubmitWrong] = useState([]); // cells flagged by Submit
  const [message, setMessage] = useState('');
  const [checksLeft, setChecksLeft] = useState(MAX_CHECKS);
  const [won, setWon] = useState(false);
  const [scores, setScores] = useState([]);
  const [lbFilter, setLbFilter] = useState('medium');
  // solver visualizer
  const [viz, setViz] = useState(null);            // {board, flash:[r,c,kind]} while animating
  const [speed, setSpeed] = useState(3); // 1 = slowest, 10 = fastest
  const speedRef = useRef(3);
  speedRef.current = speed;
  const [vizInfo, setVizInfo] = useState(null);
  const timer = useRef(null);

  const loadScores = useCallback(async f => {
    try { setScores(await (await fetch(`${API}/scores?difficulty=${f}`)).json()); }
    catch { setScores([]); }
  }, []);

  const newGame = useCallback(async d => {
    stopViz();
    setMessage('Generating puzzle…'); setWon(false); setSubmitWrong([]); setChecksLeft(MAX_CHECKS); setVizInfo(null);
    try {
      const data = await (await fetch(`${API}/generate?difficulty=${d}`)).json();
      setPuzzle(data.puzzle); setSolution(data.solution); setBoard(copy(data.puzzle));
      setSeconds(0); setRunning(false); setSel(null); setMessage('');
    } catch { setMessage('Cannot reach the server. Is the Spring Boot backend running on port 8080?'); }
  }, []);

  useEffect(() => { newGame(difficulty); }, [difficulty, newGame]);
  useEffect(() => { loadScores(lbFilter); }, [lbFilter, loadScores]);
  useEffect(() => {
    if (!running) return;
    const t = setInterval(() => setSeconds(s => s + 1), 1000);
    return () => clearInterval(t);
  }, [running]);

  function enter(v) {
    if (!sel || won || viz) return;
    const [r, c] = sel;
    if (puzzle[r][c]) return; // pre-filled cells are locked
    const b = copy(board); b[r][c] = v; setBoard(b);
    setSubmitWrong(w => w.filter(x => !(x.row === r && x.col === c)));
    if (v && !running) setRunning(true); // timer starts on first move
  }

  useEffect(() => {
    const onKey = e => {
      if (e.target.tagName === 'INPUT') return;
      if (e.key >= '1' && e.key <= '9') enter(Number(e.key));
      else if (e.key === 'Backspace' || e.key === 'Delete' || e.key === '0') enter(0);
      else if (sel && e.key.startsWith('Arrow')) {
        e.preventDefault();
        const d = { ArrowUp: [-1, 0], ArrowDown: [1, 0], ArrowLeft: [0, -1], ArrowRight: [0, 1] }[e.key];
        setSel(([r, c]) => [Math.min(8, Math.max(0, r + d[0])), Math.min(8, Math.max(0, c + d[1]))]);
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  });

  async function verify() {
    return (await fetch(`${API}/verify`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ puzzle, board }),
    })).json();
  }

  // Check: limited uses, marks ALL wrong entries in red
  async function check() {
    if (checksLeft <= 0) return;
    const res = await verify();
    setChecksLeft(n => n - 1);
    setSubmitWrong(res.wrongCells);
    if (res.wrongCells.length) setMessage(`${res.wrongCells.length} wrong cell(s) marked in red.`);
    else if (res.empty) setMessage(`No wrong entries so far. ${res.empty} cell(s) are still empty.`);
    else setMessage('No wrong entries. Press Submit to finish.');
  }

  // Submit: finishes the game. Wrong boards are rejected without showing the wrong cells.
  async function submit() {
    const res = await verify();
    if (!res.correct) {
      setMessage(res.empty ? `Fill all cells first (${res.empty} empty).` : 'Some entries are wrong. Fix them and submit again.');
      return;
    }
    setSubmitWrong([]); setRunning(false); setWon(true); setMessage('');
    if (name.trim()) {
      await fetch(`${API}/scores`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ playerName: name.trim(), timeSeconds: Math.max(1, seconds), difficulty }),
      });
      setLbFilter(difficulty); loadScores(difficulty);
    }
  }

  // ---------- solver visualizer ----------
  function stopViz() { clearTimeout(timer.current); timer.current = null; setViz(null); }

  async function watchSolver() {
    if (viz) return stopViz();
    setRunning(false);
    const data = await (await fetch(`${API}/solve`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ puzzle }),
    })).json();
    let i = 0, g = copy(puzzle), p = 0, b = 0;
    setVizInfo({ placements: 0, backtracks: 0, total: data });
    const tick = () => {
      if (i >= data.steps.length) {
        timer.current = null;
        setViz({ board: data.solution, flash: null, done: true });
        setVizInfo({ placements: data.placements, backtracks: data.backtracks, total: data });
        return;
      }

      // Slider 1-7: one action per tick, slow to fast. 8-10: several actions per tick.
      const [delay, batch] = SPEEDS[speedRef.current - 1];
      let flash = null;
      for (let k = 0; k < batch && i < data.steps.length; k++, i++) {
        const [r, c, v, placed] = data.steps[i];
        g[r][c] = v; placed ? p++ : b++;
        flash = [r, c, placed ? 'place' : 'back'];
      }
      setViz({ board: copy(g), flash });
      setVizInfo({ placements: p, backtracks: b, total: data });
      timer.current = setTimeout(tick, delay);
    };
    timer.current = setTimeout(tick, SPEEDS[speedRef.current - 1][0]);
  }

  if (!board) return <div className="page"><p className="msg">{message || 'Loading…'}</p></div>;
  const shown = viz ? viz.board : board;
  const wrongSubmit = (r, c) => submitWrong.some(w => w.row === r && w.col === c);

  return (
    <div className="page">
      <header>
        <h1>Sudoku Sprint</h1>
        <p>Race the clock. Then watch backtracking solve it.</p>
      </header>

      <div className="layout">
        <section className="play">
          <div className="bar">
            <select value={difficulty} onChange={e => setDifficulty(e.target.value)}>
              <option value="easy">Easy</option><option value="medium">Medium</option><option value="hard">Hard</option>
            </select>
            <input placeholder="Your name" maxLength={20} value={name} onChange={e => setName(e.target.value)} />
            <span className="clock">{fmt(seconds)}</span>
          </div>

          <div className="board">
            {shown.map((row, r) => row.map((v, c) => {
              const f = viz && viz.flash && viz.flash[0] === r && viz.flash[1] === c ? viz.flash[2] : '';
              const cls = ['cell',
                puzzle[r][c] ? 'given' : '',
                sel && sel[0] === r && sel[1] === c && !viz ? 'sel' : '',
                wrongSubmit(r, c) ? 'wrong' : '',
                f === 'place' ? 'v-place' : '', f === 'back' ? 'v-back' : '',
                c % 3 === 2 && c < 8 ? 'bR' : '', r % 3 === 2 && r < 8 ? 'bB' : '',
              ].join(' ');
              return <div key={`${r}-${c}`} className={cls} onClick={() => setSel([r, c])}>{v || ''}</div>;
            }))}
          </div>

          <div className="pad">
            {[1, 2, 3, 4, 5, 6, 7, 8, 9].map(n => <button key={n} onClick={() => enter(n)}>{n}</button>)}
            <button onClick={() => enter(0)}>Erase</button>
          </div>

          <div className="actions">
            <button onClick={check} disabled={!!viz || won || checksLeft <= 0}>Check ({checksLeft} left)</button>
            <button className="primary" onClick={submit} disabled={!!viz || won}>Submit</button>
            <button onClick={() => newGame(difficulty)}>New game</button>
            <button onClick={watchSolver}>{viz && !viz.done ? 'Stop solver' : 'Watch solver'}</button>
          </div>

          {viz && !viz.done && (
            <label className="speed">Animation speed: {speed === 1 ? 'Very slow' : speed <= 3 ? 'Slow' : speed <= 6 ? 'Medium' : speed <= 8 ? 'Fast' : 'Very fast'}
              <input type="range" min="1" max="10" value={speed}
                onChange={e => setSpeed(Number(e.target.value))} />
              <small>1 = one action per second, 7 = 40 actions per second, 8-10 = batches for long puzzles</small>
            </label>
          )}
          {vizInfo && (
            <p className="info">Solver: <b>{vizInfo.placements}</b> placements, <b className="red">{vizInfo.backtracks}</b> backtracks
              {viz && viz.done && vizInfo.total.capped ? ' (animation shows the first 4000 steps; counts are for the animated part)' : ''}.
              Green = number placed, red = backtrack.</p>
          )}
          {message && <p className="msg">{message}</p>}
          {won && <p className="win">Solved in {fmt(seconds)}.{name.trim() ? ' Score saved.' : ' Enter a name before submitting to save your time.'}</p>}
        </section>

        <aside className="lb">
          <h2>Fastest times</h2>
          <div className="tabs">
            {['easy', 'medium', 'hard'].map(d =>
              <button key={d} className={lbFilter === d ? 'on' : ''} onClick={() => setLbFilter(d)}>{d}</button>)}
          </div>
          {scores.length === 0 ? <p className="empty">No scores yet. Solve a puzzle to be first.</p> :
            <ol>{scores.map(s => <li key={s.id}><span>{s.playerName}</span><b>{fmt(s.timeSeconds)}</b></li>)}</ol>}
        </aside>
      </div>
    </div>
  );
}