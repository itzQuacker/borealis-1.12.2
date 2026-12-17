// ==UserScript==
// @name         Borealis Lite
// @namespace    borealis
// @version      1.7.2
// @description  Looks-only mods for Eaglercraft: CPS counter and graph, keystrokes, FPS, clock, session stats, custom crosshair, zoom, brightness, screenshots, music player, toggle sprint / sneak. No combat or gameplay mods.
// @match        https://play.eaglercraftranked.com/*
// @match        https://eaglercraft.com/*
// @match        https://*.eaglercraft.com/*
// @run-at       document-idle
// @grant        none
// ==/UserScript==

/*
 * Borealis Lite: the looks-only part of Borealis, as a mod that runs on top of a web
 * Eaglercraft page. It never touches the game's code or its connection: it draws its own
 * HUD over the game, scales / brightens the game picture, and holds your sprint or sneak
 * key for you (toggle sprint / sneak). Right Shift opens the menu.
 */
(function () {
	'use strict';
	if (window.__borealisLite) return;
	window.__borealisLite = true;

	// ---- settings -----------------------------------------------------------------------------
	const STORE = 'borealisLite.v1';
	const ANIMS = ['Static', 'Gradient', 'Pulse', 'Rainbow'];
	const col = (c1, c2, anim, speed) => ({ c1, c2: c2 || '#22d3ee', anim: anim || 'Static', speed: speed || 5 });
	const DEFAULTS = {
		menuKey: ['ShiftRight'],
		aliases: [], // extra keys for game controls: { from: your key, to: the game's key }
		menuPos: { x: -1, y: -1 }, // -1: the default spot
		record: { bestCps: 0, clickTest: {}, aim: 0 },
		waypoints: [],
		macros: [{ name: 'Home', key: 'KeyG', lines: '/home', delay: 1 }],
		shortcuts: [{ l: 'Auction house', c: '/ah' }, { l: 'Sell', c: '/sell' }, { l: 'Home', c: '/home' }, { l: 'Spawn', c: '/spawn' },
			{ l: 'Kits', c: '/kit' }, { l: 'Shop', c: '/shop' }, { l: 'Balance', c: '/bal' }, { l: 'Teleport accept', c: '/tpaccept' }],
		accent: col('#8b5cf6', '#22d3ee', 'Static'),
		mods: {
			keystrokes: { on: true, x: 0.012, y: 0.62, scale: 1, style: 'Default' },
			cpsgraph: { on: false, x: 0.012, y: 0.43 },
			stats: { on: false, x: 0.82, y: 0.02 },
			screenshot: { on: true, key: 'KeyP' },
			hitboxes: { on: false, key: 'KeyH' },
			waypoints: { on: true, key: 'KeyB', x: 0.80, y: 0.30 },
			shortcuts: { on: true, key: 'KeyK' },
			macros: { on: true },
			cpslimit: { on: false, max: 15 },
			combat: { on: false, secs: 15, x: 0.45, y: 0.12 },
			music: { on: false, x: 0.80, y: 0.84, volume: 0.5 },
			cps: { on: true, x: 0.012, y: 0.55 },
			fps: { on: true, x: 0.012, y: 0.02 },
			clock: { on: false, x: 0.012, y: 0.07 },
			crosshair: { on: false, style: 'Cross', size: 6, gap: 3, thick: 2, outline: true, colour: col('#ffffff') },
			zoom: { on: true, key: 'KeyC', amount: 3, smooth: true },
			brightness: { on: false, value: 1.5 },
			togglesprint: { on: true, gameKey: 'ControlLeft', x: 0.012, y: 0.12 },
			togglesneak: { on: false, gameKey: 'ShiftLeft' },
		},
	};
	function merge(d, s) {
		if (s == null || typeof d !== 'object' || Array.isArray(d)) return s == null ? d : s;
		const o = {};
		for (const k of new Set([...Object.keys(d), ...Object.keys(s)])) o[k] = merge(d[k], s[k]); // keep saved keys too
		return o;
	}
	let cfg;
	try { cfg = merge(DEFAULTS, JSON.parse(localStorage.getItem(STORE) || 'null')); } catch (e) { cfg = merge(DEFAULTS, null); }
	const save = () => { try { localStorage.setItem(STORE, JSON.stringify(cfg)); } catch (e) { /* private window */ } };
	const M = cfg.mods;

	// ---- colours (same idea as Borealis' colour settings) -------------------------------------
	const hex2rgb = h => { const n = parseInt(h.slice(1), 16); return [n >> 16 & 255, n >> 8 & 255, n & 255]; };
	const rgb2hex = (r, g, b) => '#' + [r, g, b].map(v => Math.max(0, Math.min(255, Math.round(v))).toString(16).padStart(2, '0')).join('');
	function hsv2rgb(h, s, v) {
		const i = Math.floor(h * 6), f = h * 6 - i, p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
		const r = [[v, t, p], [q, v, p], [p, v, t], [p, q, v], [t, p, v], [v, p, q]][((i % 6) + 6) % 6];
		return r.map(x => x * 255);
	}
	function rgb2hsv(r, g, b) {
		r /= 255; g /= 255; b /= 255;
		const mx = Math.max(r, g, b), mn = Math.min(r, g, b), d = mx - mn;
		let h = 0;
		if (d) h = mx === r ? ((g - b) / d) % 6 : mx === g ? (b - r) / d + 2 : (r - g) / d + 4;
		h /= 6; if (h < 0) h += 1;
		return [h, mx ? d / mx : 0, mx];
	}
	/** The colour now, as #rrggbb; offset (ms) lets a row of things ripple. */
	function colourNow(c, offset) {
		const period = 6000 / c.speed, ph = ((Date.now() + (offset || 0)) / period) % 1;
		const a = hex2rgb(c.c1);
		if (c.anim === 'Gradient') {
			const b = hex2rgb(c.c2), f = 0.5 - 0.5 * Math.cos(ph * Math.PI * 2);
			return rgb2hex(a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f);
		}
		if (c.anim === 'Pulse') {
			const f = 0.675 + 0.325 * Math.cos(ph * Math.PI * 2);
			return rgb2hex(a[0] * f, a[1] * f, a[2] * f);
		}
		if (c.anim === 'Rainbow') {
			const hsv = rgb2hsv(a[0], a[1], a[2]);
			return rgb2hex(...hsv2rgb((hsv[0] + ph) % 1, Math.max(0.35, hsv[1]), Math.max(0.5, hsv[2])));
		}
		return c.c1;
	}

	// ---- the game canvas ----------------------------------------------------------------------
	let canvas = null;
	function findCanvas() {
		let best = null, area = 0;
		for (const c of document.querySelectorAll('canvas')) {
			if (c.closest('#borealis-lite')) continue;
			const r = c.getBoundingClientRect(), a = r.width * r.height;
			if (a > area) { area = a; best = c; }
		}
		if (best !== canvas) {
			if (canvas) { canvas.style.transform = ''; canvas.style.filter = ''; }
			canvas = best;
		}
	}
	findCanvas();
	setInterval(findCanvas, 2000);
	const playing = () => !!document.pointerLockElement; // in game (not in a menu or chat)

	// ---- styles and overlay -------------------------------------------------------------------
	const css = `
#borealis-lite{position:fixed;inset:0;pointer-events:none;z-index:2147483000;font-family:Inter,"Segoe UI",Roboto,system-ui,sans-serif;color:#e8ebf2;user-select:none}
#borealis-lite .bl-hud{position:absolute;font-size:13px;font-weight:600;text-shadow:0 1px 2px #000a}
#borealis-lite .bl-pill{background:#0b0d12b8;border:1px solid #ffffff14;border-radius:8px;padding:4px 8px;display:inline-block}
#borealis-lite.bl-edit .bl-hud{pointer-events:auto;cursor:move;outline:1px dashed #ffffff88;outline-offset:3px}
#borealis-lite .bl-keys{display:grid;grid-template-columns:repeat(3,38px);gap:3px}
#borealis-lite .bl-key{height:38px;border-radius:7px;background:#0b0d12b8;border:1px solid #ffffff14;display:flex;flex-direction:column;align-items:center;justify-content:center;font-size:13px;transition:background .06s}
#borealis-lite .bl-key small{font-size:9px;opacity:.8;font-weight:500}
#borealis-lite .bl-key.on{background:#ffffffd0;color:#111}
#borealis-lite .bl-wide{grid-column:span 3;height:22px}
#borealis-lite .bl-half{grid-column:span 1}
#borealis-lite .bl-mouse{grid-column:span 3;display:grid;grid-template-columns:1fr 1fr;gap:3px}
#borealis-lite .bl-mouse .bl-key{height:34px}
#borealis-lite .bl-ks-Rounded .bl-key{border-radius:50%}
#borealis-lite .bl-ks-Rounded .bl-wide,#borealis-lite .bl-ks-Rounded .bl-mouse .bl-key{border-radius:14px}
#borealis-lite .bl-ks-Outlined .bl-key{background:transparent;border:2px solid #ffffffaa}
#borealis-lite .bl-card{background:#0b0d12c8;border:1px solid #ffffff14;border-radius:10px;padding:8px 11px;font-size:12px;min-width:150px}
#borealis-lite .bl-card b{display:block;font-size:13px;margin-bottom:4px}
#borealis-lite .bl-card div{display:flex;justify-content:space-between;gap:14px;font-weight:500}
#borealis-lite .bl-card div span:last-child{font-weight:700}
#borealis-lite .bl-live{pointer-events:auto}
#borealis-lite .bl-music .bl-ctl{display:flex;gap:4px;margin-top:6px;align-items:center}
#borealis-lite .bl-music button{background:#ffffff14;border:0;color:#fff;border-radius:6px;padding:3px 8px;cursor:pointer;font:inherit}
#borealis-lite .bl-panel{left:50%!important;top:50%!important;transform:translate(-50%,-50%)!important;width:440px}
#borealis-lite .bl-panel input[type=text],#borealis-lite .bl-panel input[type=number]{background:#101218;color:#e8ebf2;border:1px solid #2a3042;border-radius:7px;padding:4px 7px;font:inherit;font-size:12px;min-width:0}
#borealis-lite .bl-form{display:grid;grid-template-columns:1.6fr .8fr .8fr .8fr 1fr auto;gap:5px;margin-bottom:10px}
#borealis-lite .bl-wp{display:flex;align-items:center;gap:6px;background:#1b2030;border-radius:9px;padding:7px 9px;margin-bottom:5px;font-size:12px}
#borealis-lite .bl-wp .bl-wpn{flex:1;min-width:0}
#borealis-lite .bl-wp .bl-wpn b{display:block;font-size:13px}
#borealis-lite .bl-wp .bl-wpn span{color:#8b93a7}
#borealis-lite .bl-wp .bl-btn{padding:2px 7px}
#borealis-lite .bl-wp .bl-btn.on{background:var(--bl-accent);border-color:transparent}
#borealis-lite .bl-sc{display:grid;grid-template-columns:1fr 1fr auto;gap:5px;margin-bottom:5px}
#borealis-lite .bl-quick{position:absolute;left:50%;top:50%;transform:translate(-50%,-50%);background:#0b0d12e8;border:1px solid #ffffff22;border-radius:12px;padding:10px 12px;font-size:13px;min-width:230px}
#borealis-lite .bl-quick div{display:flex;gap:10px;padding:3px 0}
#borealis-lite .bl-quick kbd{display:inline-block;min-width:20px;text-align:center;border-radius:5px;background:var(--bl-accent);color:#fff;font:inherit;font-weight:700}
#borealis-lite .bl-toast{position:absolute;left:50%;top:14%;transform:translateX(-50%);background:#0b0d12e0;border:1px solid #ffffff22;border-radius:10px;padding:8px 14px;font-size:13px;font-weight:600;transition:opacity .3s}
#borealis-lite #bl-cross{position:absolute;left:50%;top:50%;transform:translate(-50%,-50%)}
#borealis-lite .bl-menu{position:absolute;left:24px;top:50%;transform:translateY(-50%);width:360px;max-height:86vh;overflow:auto;pointer-events:auto;background:#12151ef2;border:1px solid #262c3d;border-radius:14px;box-shadow:0 20px 60px #0008;padding:14px}
#borealis-lite .bl-menu.bl-moving{cursor:grabbing;user-select:none}
#borealis-lite .bl-menu h1,#borealis-lite .bl-menu .bl-sub{cursor:grab}
#borealis-lite .bl-menu h1{margin:0;font-size:20px;font-weight:700}
#borealis-lite .bl-menu .bl-sub{font-size:12px;color:#8b93a7;margin:2px 0 12px}
#borealis-lite .bl-mod{background:#1b2030;border-radius:10px;margin-bottom:6px;overflow:hidden}
#borealis-lite .bl-row{display:flex;align-items:center;gap:8px;padding:9px 10px;font-size:13px}
#borealis-lite .bl-row .bl-name{flex:1;font-weight:600}
#borealis-lite .bl-row .bl-desc{display:block;font-weight:400;font-size:11px;color:#8b93a7}
#borealis-lite .bl-more{cursor:pointer;color:#8b93a7;font-size:16px;padding:0 4px}
#borealis-lite .bl-set{padding:2px 10px 10px;display:none}
#borealis-lite .bl-mod.open .bl-set{display:block}
#borealis-lite .bl-set .bl-row{padding:5px 0;font-size:12px}
#borealis-lite .bl-set .bl-row>span:first-child{flex:1;color:#c8cdda}
#borealis-lite .bl-sw{width:34px;height:18px;border-radius:9px;background:#2a3042;position:relative;cursor:pointer;flex:none}
#borealis-lite .bl-sw::after{content:"";position:absolute;left:2px;top:2px;width:14px;height:14px;border-radius:7px;background:#fff;transition:left .12s}
#borealis-lite .bl-sw.on{background:var(--bl-accent)}
#borealis-lite .bl-sw.on::after{left:18px}
#borealis-lite input[type=range]{width:120px;accent-color:var(--bl-accent)}
#borealis-lite select,#borealis-lite .bl-btn{background:#101218;color:#e8ebf2;border:1px solid #2a3042;border-radius:7px;padding:3px 8px;font:inherit;font-size:12px;cursor:pointer}
#borealis-lite .bl-swatch{width:30px;height:18px;border-radius:6px;border:1px solid #ffffff55;cursor:pointer}
#borealis-lite .bl-foot{display:flex;flex-wrap:wrap;gap:6px;margin-top:8px}
#borealis-lite .bl-foot .bl-btn{white-space:nowrap}
#borealis-lite .bl-picker{position:absolute;pointer-events:auto;width:250px;background:#12151ef8;border:1px solid #262c3d;border-radius:12px;padding:12px;box-shadow:0 20px 60px #0009;font-size:12px}
#borealis-lite .bl-wheel{width:150px;height:150px;border-radius:50%;position:relative;cursor:crosshair;background:radial-gradient(circle closest-side,#fff,#fff0),conic-gradient(from 90deg,red,#ff0,lime,cyan,blue,#f0f,red)}
#borealis-lite .bl-wheel .bl-dark{position:absolute;inset:0;border-radius:50%;background:#000;pointer-events:none}
#borealis-lite .bl-knob{position:absolute;width:12px;height:12px;border-radius:6px;border:2px solid #fff;box-shadow:0 0 0 1px #000;transform:translate(-50%,-50%);pointer-events:none}
#borealis-lite .bl-chips{display:flex;flex-wrap:wrap;gap:4px;margin:8px 0}
#borealis-lite .bl-chip{padding:3px 9px;border-radius:9px;background:#101218;border:1px solid #2a3042;cursor:pointer}
#borealis-lite .bl-chip.on{background:var(--bl-accent);border-color:transparent;color:#fff}
`;
	const style = document.createElement('style');
	style.textContent = css;
	document.head.appendChild(style);
	const root = document.createElement('div');
	root.id = 'borealis-lite';
	document.body.appendChild(root);
	for (const t of ['keydown', 'keyup', 'keypress']) root.addEventListener(t, ev => { if (ev.target.closest('input,select,textarea')) ev.stopPropagation(); });
	const el = (tag, cls, html) => { const e = document.createElement(tag); if (cls) e.className = cls; if (html != null) e.innerHTML = html; return e; };

	// ---- HUD elements -------------------------------------------------------------------------
	const hud = {};
	function hudEl(id, inner) {
		const e = el('div', 'bl-hud', inner);
		e.dataset.mod = id;
		root.appendChild(e);
		hud[id] = e;
		return e;
	}
	hudEl('fps', '<span class="bl-pill" id="bl-fps">0 FPS</span>');
	hudEl('clock', '<span class="bl-pill" id="bl-clock"></span>');
	hudEl('cps', '<span class="bl-pill" id="bl-cps">0 | 0 CPS</span>');
	hudEl('cpsgraph', '<div class="bl-card"><b>CPS <span id="bl-best" style="float:right;font-weight:500;color:#8b93a7"></span></b><canvas id="bl-graph" width="320" height="80" style="width:160px;height:40px;display:block"></canvas></div>');
	hudEl('stats', '<div class="bl-card"><b>Session</b><div><span>Time</span><span id="bl-st-time">0m</span></div><div><span>Clicks</span><span id="bl-st-clicks">0</span></div><div><span>Best CPS today</span><span id="bl-st-best">0</span></div><div><span>Best CPS ever</span><span id="bl-st-ever">0</span></div></div>');
	hudEl('music', '<div class="bl-card bl-music bl-live"><b id="bl-mu-title">No music</b><div class="bl-ctl"><button id="bl-mu-add">+ Add</button><button id="bl-mu-prev">&#9198;</button><button id="bl-mu-play">&#9654;</button><button id="bl-mu-next">&#9197;</button><input id="bl-mu-vol" type="range" min="0" max="1" step="0.05" style="width:60px"></div></div>');
	hudEl('combat', '<span class="bl-pill" id="bl-combat"></span>');
	hudEl('waypoints', '<div class="bl-card" id="bl-wphud"></div>');
	hudEl('togglesprint', '<span class="bl-pill" id="bl-sprint"></span>');
	hudEl('keystrokes', `<div class="bl-keys">
		<div></div><div class="bl-key" data-k="KeyW">W</div><div></div>
		<div class="bl-key" data-k="KeyA">A</div><div class="bl-key" data-k="KeyS">S</div><div class="bl-key" data-k="KeyD">D</div>
		<div class="bl-mouse"><div class="bl-key" data-k="M0">LMB<small id="bl-lcps">0 CPS</small></div><div class="bl-key" data-k="M2">RMB<small id="bl-rcps">0 CPS</small></div></div>
		<div class="bl-key bl-wide" data-k="Space">&#9644;&#9644;&#9644;</div></div>`);
	hud.keystrokes.querySelectorAll('.bl-key').forEach((k, i) => { k.dataset.i = i; });
	const cross = el('canvas');
	cross.id = 'bl-cross';
	root.appendChild(cross);

	function placeHud() {
		for (const id of Object.keys(hud)) {
			const m = M[id];
			hud[id].style.display = m.on ? '' : 'none';
			hud[id].style.left = (m.x * 100) + '%';
			hud[id].style.top = (m.y * 100) + '%';
		}
		hud.keystrokes.style.transform = `scale(${M.keystrokes.scale})`;
		hud.keystrokes.style.transformOrigin = 'top left';
		cross.style.display = M.crosshair.on ? '' : 'none';
	}

	// drag HUD elements while the menu is open
	let dragging = null;
	root.addEventListener('mousedown', e => {
		const h = e.target.closest('.bl-hud');
		if (!h || !root.classList.contains('bl-edit')) return;
		const r = h.getBoundingClientRect();
		dragging = { id: h.dataset.mod, dx: e.clientX - r.left, dy: e.clientY - r.top };
		e.preventDefault();
	});
	window.addEventListener('mousemove', e => {
		if (!dragging) return;
		const m = M[dragging.id];
		m.x = Math.max(0, Math.min(0.98, (e.clientX - dragging.dx) / innerWidth));
		m.y = Math.max(0, Math.min(0.98, (e.clientY - dragging.dy) / innerHeight));
		placeHud();
	});
	window.addEventListener('mouseup', () => { if (dragging) { dragging = null; save(); } });

	// ---- input tracking (your real key presses and clicks only) -------------------------------
	const down = new Set();
	const clicks = { 0: [], 2: [] };
	window.addEventListener('mousedown', e => {
		if (!e.isTrusted) return;
		down.add('M' + e.button);
		if (clicks[e.button]) { clicks[e.button].push(performance.now()); totalClicks++; }
	}, true);
	window.addEventListener('mouseup', e => { if (e.isTrusted) down.delete('M' + e.button); }, true);

	// CPS limiter: clicks over your cap (this second) never reach the game, so click-limit rules don't kick you
	const passed = [];
	let blockClick = false;
	function limiter(e) {
		if (!e.isTrusted || e.button !== 0 || !M.cpslimit.on || !playing()) return;
		if (e.type === 'pointerdown') {
			const now = performance.now();
			while (passed.length && now - passed[0] > 1000) passed.shift();
			blockClick = passed.length >= M.cpslimit.max;
			if (!blockClick) passed.push(now);
		}
		if (blockClick) { e.stopImmediatePropagation(); e.preventDefault(); }
		if (e.type === 'mouseup') blockClick = false;
	}
	for (const t of ['pointerdown', 'mousedown', 'pointerup', 'mouseup']) window.addEventListener(t, limiter, true);

	// combat timer: starts (again) every time you swing while playing
	let combatUntil = 0;
	window.addEventListener('mousedown', e => { if (e.isTrusted && e.button === 0 && playing() && M.combat.on) combatUntil = Date.now() + M.combat.secs * 1000; }, true);
	window.addEventListener('blur', () => down.clear());
	const cpsOf = b => { const now = performance.now(), a = clicks[b]; while (a.length && now - a[0] > 1000) a.shift(); return a.length; };

	// ---- toggle sprint / sneak: hold the game's key for you -----------------------------------
	const KEYINFO = {
		ControlLeft: { key: 'Control', kc: 17, loc: 1 }, ControlRight: { key: 'Control', kc: 17, loc: 2 },
		ShiftLeft: { key: 'Shift', kc: 16, loc: 1 }, ShiftRight: { key: 'Shift', kc: 16, loc: 2 },
		AltLeft: { key: 'Alt', kc: 18, loc: 1 }, KeyR: { key: 'r', kc: 82, loc: 0 }, KeyF: { key: 'f', kc: 70, loc: 0 },
		KeyQ: { key: 'q', kc: 81, loc: 0 }, F3: { key: 'F3', kc: 114, loc: 0 }, KeyB: { key: 'b', kc: 66, loc: 0 }, KeyT: { key: 't', kc: 84, loc: 0 }, Enter: { key: 'Enter', kc: 13, loc: 0 }, KeyZ: { key: 'z', kc: 90, loc: 0 }, KeyX: { key: 'x', kc: 88, loc: 0 },
	};
	const SPECIAL = { Space: [' ', 32], Enter: ['Enter', 13], Tab: ['Tab', 9], Backspace: ['Backspace', 8], Escape: ['Escape', 27], CapsLock: ['CapsLock', 20],
		ArrowLeft: ['ArrowLeft', 37], ArrowUp: ['ArrowUp', 38], ArrowRight: ['ArrowRight', 39], ArrowDown: ['ArrowDown', 40],
		Backquote: ['`', 192], Minus: ['-', 189], Equal: ['=', 187], BracketLeft: ['[', 219], BracketRight: [']', 221], Backslash: ['\\', 220],
		Semicolon: [';', 186], Quote: ["'", 222], Comma: [',', 188], Period: ['.', 190], Slash: ['/', 191] };
	/** Key name and key code the game expects for a key. */
	function codeInfo(code) {
		if (KEYINFO[code]) return KEYINFO[code];
		let m = /^Key([A-Z])$/.exec(code);
		if (m) return { key: m[1].toLowerCase(), kc: m[1].charCodeAt(0), loc: 0 };
		m = /^Digit([0-9])$/.exec(code);
		if (m) return { key: m[1], kc: m[1].charCodeAt(0), loc: 0 };
		m = /^F([0-9]{1,2})$/.exec(code);
		if (m) return { key: code, kc: 111 + +m[1], loc: 0 };
		if (SPECIAL[code]) return { key: SPECIAL[code][0], kc: SPECIAL[code][1], loc: 0 };
		if (/Right$/.test(code) && /^(Alt|Control|Shift)/.test(code)) return { key: code.replace(/Right$/, ''), kc: { Alt: 18, Control: 17, Shift: 16 }[code.replace(/Right$/, '')], loc: 2 };
		return { key: code, kc: 0, loc: 0 };
	}
	/** A game control from the extra-keys list: a key, or Mouse0 / Mouse1 / Mouse2 for the mouse buttons. */
	/** Where the game listens for keys: newer clients use a hidden text box that has focus, older ones the page. */
	function keyTarget() {
		const a = document.activeElement;
		if (a && a !== document.body && a !== document.documentElement && a.isConnected && !a.closest('#borealis-lite')) return a;
		return canvas || document.body;
	}
		function pressGame(type, code) {
		const m = /^Mouse([0-2])$/.exec(code);
		if (!m) { synth(type, code); return; }
		const button = +m[1];
		const r = (canvas || document.body).getBoundingClientRect();
		const opts = { button, buttons: type === 'mousedown' ? [1, 4, 2][button] : 0, bubbles: true, cancelable: true, clientX: r.left + r.width / 2, clientY: r.top + r.height / 2 };
		(canvas || document.body).dispatchEvent(new MouseEvent(type === 'keydown' ? 'mousedown' : 'mouseup', opts));
	}
	function synth(type, code) {
		const i = codeInfo(code);
		const ev = new KeyboardEvent(type, { key: i.key, code, location: i.loc, bubbles: true, cancelable: true });
		Object.defineProperty(ev, 'keyCode', { get: () => i.kc });
		Object.defineProperty(ev, 'which', { get: () => i.kc });
		keyTarget().dispatchEvent(ev);
	}
	const toggled = { togglesprint: false, togglesneak: false };
	const held = { togglesprint: false, togglesneak: false };
	function holdKeys() {
		for (const id of ['togglesprint', 'togglesneak']) {
			const want = M[id].on && toggled[id] && playing() && !menuOpen;
			const code = M[id].gameKey;
			if (want) synth('keydown', code); // repeated like a held key
			else if (held[id]) synth('keyup', code);
			held[id] = want;
		}
	}
	setInterval(holdKeys, 150);
	document.addEventListener('pointerlockchange', () => { holdKeys(); if (playing()) setTimeout(f3b, 300); });

	// ---- keys ---------------------------------------------------------------------------------
	let menuOpen = false, zooming = false, bindTarget = null;
	const swallowUp = new Set(); // keys we used: their release stays away from the game
	const aliasHeld = new Map(); // your key -> the game key we're holding for it
	const releaseAliases = () => { for (const to of aliasHeld.values()) pressGame('keyup', to); aliasHeld.clear(); };
	document.addEventListener('pointerlockchange', () => { if (!playing()) releaseAliases(); });
	window.addEventListener('blur', releaseAliases);
	window.addEventListener('keydown', e => {
		if (!e.isTrusted) return;
		if (e.target && e.target.closest && e.target.closest('#borealis-lite input,#borealis-lite select,#borealis-lite textarea')) {
			if (e.code === 'Escape') { closePanel(); toggleMenu(false); }
			return; // typing in one of our boxes
		}
		if (quickOpen) { // K held: number keys send a command, and none of it reaches the game
			e.preventDefault(); e.stopPropagation();
			const n = /^Digit([1-9])$/.exec(e.code);
			swallowUp.add(e.code);
			if (n && !e.repeat) { const sc = cfg.shortcuts[n[1] - 1]; quick(false); if (sc) typeChat(sc.c); }
			return;
		}
		if (bindTarget) { // picking a key in the menu
			bindTarget(e.code);
			bindTarget = null;
			e.preventDefault(); e.stopPropagation();
			return;
		}
		down.add(e.code);
		if (isKey(cfg.menuKey, e.code) && !e.repeat) {
			toggleMenu();
			return;
		}
		if (playing() && !menuOpen) { // extra keys for game controls
			const al = cfg.aliases.find(a => a.from === e.code && a.to);
			if (al) {
				e.preventDefault(); e.stopPropagation();
				if (!e.repeat) {
					if (al.to === 'Mouse0' || al.to === 'Mouse2') { // counts as your click: CPS counter and limiter
						const b = al.to === 'Mouse0' ? 0 : 2, now = performance.now();
						clicks[b].push(now); totalClicks++;
						if (b === 0) {
							if (M.combat.on) combatUntil = Date.now() + M.combat.secs * 1000;
							if (M.cpslimit.on) {
								while (passed.length && now - passed[0] > 1000) passed.shift();
								if (passed.length >= M.cpslimit.max) { swallowUp.add(e.code); return; }
								passed.push(now);
							}
						}
					}
					pressGame('keydown', al.to); aliasHeld.set(e.code, al.to);
				}
				return;
			}
		}
		if (panel && e.code === 'Escape') { closePanel(); e.stopPropagation(); return; }
		if (menuOpen && e.code === 'Escape') {
			toggleMenu(false);
			e.stopPropagation();
			return;
		}
		if (!playing() || e.repeat) return;
		for (const id of ['togglesprint', 'togglesneak']) {
			if (M[id].on && e.code === M[id].gameKey) toggled[id] = !toggled[id];
		}
		if (M.zoom.on && isKey(M.zoom.key, e.code)) zooming = true;
		if (M.screenshot.on && isKey(M.screenshot.key, e.code)) shotPending = true;
		if (M.macros.on && !e.repeat) {
			const m = cfg.macros.find(x => isKey(x.key, e.code));
			if (m) { e.preventDefault(); e.stopPropagation(); swallowUp.add(e.code); runMacro(m); return; }
		}
		if (M.shortcuts.on && isKey(M.shortcuts.key, e.code)) { quick(true); e.preventDefault(); e.stopPropagation(); return; }
		if (M.waypoints.on && isKey(M.waypoints.key, e.code)) { e.preventDefault(); e.stopPropagation(); swallowUp.add(e.code); openWaypoints(); return; }
		if (isKey(M.hitboxes.key, e.code)) { M.hitboxes.on = !M.hitboxes.on; f3b(); save(); toast('Hitboxes ' + (M.hitboxes.on ? 'on' : 'off')); }
	}, true);
	window.addEventListener('keyup', e => {
		if (!e.isTrusted) return;
		if (swallowUp.has(e.code)) { swallowUp.delete(e.code); e.stopPropagation(); return; }
		if (aliasHeld.has(e.code)) { pressGame('keyup', aliasHeld.get(e.code)); aliasHeld.delete(e.code); e.stopPropagation(); return; }
		if (quickOpen || isKey(M.shortcuts.key, e.code) && M.shortcuts.on) {
			if (isKey(M.shortcuts.key, e.code)) quick(false);
			e.stopPropagation();
		}
		down.delete(e.code);
		if (isKey(M.zoom.key, e.code)) zooming = false;
	}, true);

	// ---- every frame --------------------------------------------------------------------------
	let frames = 0, fps = 0, lastFps = performance.now(), zoomNow = 1;
	let bestToday = 0, lastSample = 0, totalClicks = 0, shotPending = false, saveTimer = 0;
	const graph = [];
	const saveSoon = () => { clearTimeout(saveTimer); saveTimer = setTimeout(save, 1000); };
	const started = Date.now();
	function frame() {
		frames++;
		const now = performance.now();
		if (now - lastFps >= 500) { fps = Math.round(frames * 1000 / (now - lastFps)); frames = 0; lastFps = now; }
		const accent = colourNow(cfg.accent);
		root.style.setProperty('--bl-accent', accent);
		if (M.fps.on) root.querySelector('#bl-fps').textContent = fps + ' FPS';
		if (M.clock.on) {
			const s = Math.floor((Date.now() - started) / 1000);
			root.querySelector('#bl-clock').textContent = new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }) + '  ·  ' + Math.floor(s / 60) + 'm ' + String(s % 60).padStart(2, '0') + 's';
		}
		const l = cpsOf(0), r = cpsOf(2);
		if (l > bestToday) bestToday = l;
		if (l > cfg.record.bestCps) { cfg.record.bestCps = l; saveSoon(); }
		if (now - lastSample >= 100) { lastSample = now; graph.push([l, r]); if (graph.length > 60) graph.shift(); }
		if (M.cpsgraph.on) drawGraph(accent);
		if (M.stats.on) {
			const s2 = Math.floor((Date.now() - started) / 1000);
			root.querySelector('#bl-st-time').textContent = Math.floor(s2 / 3600) ? Math.floor(s2 / 3600) + 'h ' + Math.floor(s2 / 60) % 60 + 'm' : Math.floor(s2 / 60) + 'm ' + (s2 % 60) + 's';
			root.querySelector('#bl-st-clicks').textContent = totalClicks;
			root.querySelector('#bl-st-best').textContent = bestToday;
			root.querySelector('#bl-st-ever').textContent = cfg.record.bestCps;
		}
		if (M.cps.on) root.querySelector('#bl-cps').textContent = l + ' | ' + r + ' CPS';
		if (M.keystrokes.on) {
			hud.keystrokes.firstElementChild.className = 'bl-keys bl-ks-' + M.keystrokes.style;
			root.querySelector('#bl-lcps').textContent = l + ' CPS';
			root.querySelector('#bl-rcps').textContent = r + ' CPS';
			for (const k of hud.keystrokes.querySelectorAll('.bl-key')) {
				const on = down.has(k.dataset.k);
				k.classList.toggle('on', on);
				const ks = M.keystrokes.style;
				const hit = ks === 'Rainbow' ? colourNow({ c1: '#ff4d4d', anim: 'Rainbow', speed: 4 }, k.dataset.i * 180) : accent;
				k.style.background = on ? hit : '';
				k.style.borderColor = ks === 'Outlined' ? (on ? hit : '#ffffffaa') : '';
				k.style.color = on ? '#fff' : '';
			}
		}
		const sp = root.querySelector('#bl-sprint');
		const bits = [];
		if (M.togglesprint.on && toggled.togglesprint) bits.push('Sprinting (Toggled)');
		if (M.togglesneak.on && toggled.togglesneak) bits.push('Sneaking (Toggled)');
		sp.textContent = bits.join('  ·  ');
		sp.style.display = bits.length ? '' : 'none';
		for (const p of root.querySelectorAll('.bl-pill')) p.style.borderColor = accent + '66';
		if (M.combat.on) {
			const left = Math.ceil((combatUntil - Date.now()) / 1000), cb = root.querySelector('#bl-combat');
			cb.style.display = left > 0 ? '' : 'none';
			if (left > 0) { cb.textContent = '\u2694 In combat  ' + left + 's'; cb.style.background = left <= 3 ? '#16a34ad0' : '#b91c1cd0'; }
		} else hud.combat.style.display = 'none';
		if (M.waypoints.on) {
			const pins = cfg.waypoints.filter(w => w.pin);
			hud.waypoints.style.display = pins.length ? '' : 'none';
			const html = '<b>Waypoints</b>' + pins.map(w => `<div><span style="color:${w.c}">&#9679; ${esc(w.name)}</span><span>${w.x} ${w.y} ${w.z}</span></div>`).join('');
			const box = root.querySelector('#bl-wphud');
			if (box.innerHTML !== html) box.innerHTML = html;
		}
		// zoom and brightness work on the game picture itself
		if (canvas) {
			const target = M.zoom.on && zooming && playing() ? M.zoom.amount : 1;
			zoomNow += (target - zoomNow) * (M.zoom.smooth ? 0.25 : 1);
			if (Math.abs(zoomNow - target) < 0.01) zoomNow = target;
			canvas.style.transformOrigin = '50% 50%';
			canvas.style.transform = zoomNow !== 1 ? `scale(${zoomNow.toFixed(3)})` : '';
			canvas.style.filter = M.brightness.on ? `brightness(${M.brightness.value})` : '';
		}
		if (M.crosshair.on) drawCross();
		if (shotPending) takeShot();
		requestAnimationFrame(frame);
	}

	function drawCross() {
		const c = M.crosshair, s = c.size, g = c.gap, t = c.thick, pad = 3;
		const half = Math.ceil(s + g + t + pad), dpr = window.devicePixelRatio || 1;
		const w = half * 2;
		if (cross.width !== w * dpr) { cross.width = cross.height = w * dpr; cross.style.width = cross.style.height = w + 'px'; }
		const x = cross.getContext('2d');
		x.setTransform(dpr, 0, 0, dpr, 0, 0);
		x.clearRect(0, 0, w, w);
		const colour = colourNow(c.colour);
		const shapes = [];
		if (c.style === 'Cross' || c.style === 'Cross + dot') {
			shapes.push([half - t / 2, half - g - s, t, s], [half - t / 2, half + g, t, s], [half - g - s, half - t / 2, s, t], [half + g, half - t / 2, s, t]);
		}
		if (c.style === 'Dot' || c.style === 'Cross + dot') shapes.push([half - t / 2, half - t / 2, t, t]);
		if (c.style === 'T') shapes.push([half - t / 2, half + g, t, s], [half - g - s, half - t / 2, s, t], [half + g, half - t / 2, s, t]);
		if (c.style === 'Square') { const q = g + s / 2; shapes.push([half - q, half - q, q * 2, t], [half - q, half + q - t, q * 2, t], [half - q, half - q, t, q * 2], [half + q - t, half - q, t, q * 2]); }
		if (c.outline) { x.fillStyle = '#000'; for (const r of shapes) x.fillRect(r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2); }
		x.fillStyle = colour;
		for (const r of shapes) x.fillRect(r[0], r[1], r[2], r[3]);
		if (c.style === 'X' || c.style === 'Chevron') {
			const segs = c.style === 'X' ? [[-1, -1], [1, -1], [-1, 1], [1, 1]] : [[-1, 1], [1, 1]];
			x.lineCap = 'square';
			for (const pass of c.outline ? [0, 1] : [1]) {
				x.lineWidth = t + (pass ? 0 : 2); x.strokeStyle = pass ? colour : '#000';
				x.beginPath();
				for (const [dx, dy] of segs) { const a = g * 0.75, b = (g + s) * 0.75; x.moveTo(half + dx * a, half + dy * a); x.lineTo(half + dx * b, half + dy * b); }
				x.stroke();
			}
		}
		if (c.style === 'Circle') {
			x.lineWidth = t + (c.outline ? 2 : 0);
			if (c.outline) { x.strokeStyle = '#000'; x.beginPath(); x.arc(half, half, g + s / 2, 0, Math.PI * 2); x.stroke(); }
			x.lineWidth = t; x.strokeStyle = colour; x.beginPath(); x.arc(half, half, g + s / 2, 0, Math.PI * 2); x.stroke();
		}
	}

	// ---- chat commands, waypoints ------------------------------------------------------------
	const esc = t => String(t).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);
	function charKey(ch) {
		const up = ch.toUpperCase();
		if (/[a-z]/i.test(ch)) return { code: 'Key' + up, kc: up.charCodeAt(0) };
		if (/[0-9]/.test(ch)) return { code: 'Digit' + ch, kc: ch.charCodeAt(0) };
		const map = { ' ': ['Space', 32], '/': ['Slash', 191], '-': ['Minus', 189], '.': ['Period', 190], ',': ['Comma', 188], '_': ['Minus', 189], ':': ['Semicolon', 186] };
		const m = map[ch];
		return m ? { code: m[0], kc: m[1] } : { code: '', kc: 0 };
	}
	function synthChar(ch) {
		const k = charKey(ch);
		for (const type of ['keydown', 'keyup']) {
			const ev = new KeyboardEvent(type, { key: ch, code: k.code, bubbles: true, cancelable: true, shiftKey: ch !== ch.toLowerCase() || '_:'.includes(ch) });
			Object.defineProperty(ev, 'keyCode', { get: () => k.kc });
			Object.defineProperty(ev, 'which', { get: () => k.kc });
			keyTarget().dispatchEvent(ev);
		}
	}
	async function copy(text) {
		try { await navigator.clipboard.writeText(text); return true; } catch (e) { return false; }
	}
	/** Open the game's chat, type the text and press Enter. Outside the game it copies the text instead. */
	function typeChat(text, done) {
		if (!playing()) {
			copy(text).then(ok => toast(ok ? 'Copied "' + text + '" - paste it in chat' : 'Click into the game first'));
			return false;
		}
		synth('keydown', 'KeyT'); synth('keyup', 'KeyT');
		let i = 0;
		const next = () => {
			if (i < text.length) { synthChar(text[i++]); setTimeout(next, 12); return; }
			synth('keydown', 'Enter'); synth('keyup', 'Enter');
			toast('Sent ' + text);
			if (done) done();
		};
		setTimeout(next, 250);
		return true;
	}

	/** A macro: up to 5 chat lines / commands, one after another. Never clicks or moves for you. */
	let macroBusy = false, macroLast = 0;
	function runMacro(m) {
		const lines = String(m.lines || '').split('\n').map(x => x.trim()).filter(Boolean).slice(0, 5);
		if (!lines.length || macroBusy || Date.now() - macroLast < 1000) return;
		macroBusy = true;
		macroLast = Date.now();
		let i = 0;
		const step = () => {
			const last = i === lines.length - 1;
			const sent = typeChat(lines[i++], () => { if (last) macroBusy = false; else setTimeout(step, Math.max(0.5, +m.delay || 1) * 1000); });
			if (!sent) macroBusy = false;
		};
		step();
	}

	function openAliases() {
		const p = openPanel('Extra game keys', 'Give any game control more keys, hits included: while you hold your key, the game feels its own key or mouse button held. One press is one press.');
		const GAME = [['Mouse0', 'Attack / hit'], ['Mouse2', 'Use / place'], ['Mouse1', 'Pick block'], ['Space', 'Jump'], ['ShiftLeft', 'Sneak'], ['ControlLeft', 'Sprint'], ['KeyW', 'Forward'], ['KeyA', 'Left'], ['KeyS', 'Back'], ['KeyD', 'Right'],
			['KeyE', 'Inventory'], ['KeyQ', 'Drop'], ['KeyF', 'Swap hands'], ['KeyT', 'Chat'], ['Slash', 'Command'], ['Tab', 'Player list'], ['F5', 'Camera view'], ['F2', 'Screenshot (game)'],
			['Digit1', 'Hotbar 1'], ['Digit2', 'Hotbar 2'], ['Digit3', 'Hotbar 3'], ['Digit4', 'Hotbar 4'], ['Digit5', 'Hotbar 5'], ['Digit6', 'Hotbar 6'], ['Digit7', 'Hotbar 7'], ['Digit8', 'Hotbar 8'], ['Digit9', 'Hotbar 9']];
		cfg.aliases.forEach((a, idx) => {
			const row = el('div', 'bl-wp');
			const from = el('button', 'bl-btn', 'Your key: ' + (a.from ? keyLabel(a.from) : 'press to set'));
			from.onclick = () => { from.textContent = 'Press a key...'; bindTarget = code => { a.from = code; save(); openAliases(); }; };
			const arrow = el('span', '', '&#8594;');
			const to = el('select');
			for (const [code, name] of GAME) to.appendChild(new Option(name + ' (' + keyLabel(code) + ')', code, false, code === a.to));
			if (a.to && !GAME.some(g => g[0] === a.to)) to.appendChild(new Option(keyLabel(a.to), a.to, false, true));
			to.onchange = () => { a.to = to.value; save(); };
			to.style.flex = '1';
			const del = el('button', 'bl-btn', '&#10005;');
			del.onclick = () => { cfg.aliases.splice(idx, 1); save(); openAliases(); };
			row.append(from, arrow, to, del);
			p.appendChild(row);
		});
		if (!cfg.aliases.length) p.appendChild(el('div', 'bl-sub', 'None yet. For example, make X jump too, or R sneak too.'));
		const foot = el('div', 'bl-foot');
		const add = el('button', 'bl-btn', '+ Add');
		add.onclick = () => { cfg.aliases.push({ from: '', to: 'Space' }); save(); openAliases(); };
		const done = el('button', 'bl-btn', 'Done');
		done.onclick = closePanel;
		foot.append(add, done);
		p.appendChild(foot);
	}

	function openMacros() {
		const p = openPanel('Macros', 'A key sends chat messages or commands (up to 5 lines, one per line). They never click or move for you.');
		cfg.macros.forEach((m, idx) => {
			const box = el('div', 'bl-mod');
			box.style.padding = '8px 10px';
			const top = el('div', 'bl-row');
			top.style.padding = '0 0 6px';
			const name = el('input'); name.type = 'text'; name.value = m.name; name.placeholder = 'Name'; name.style.flex = '1';
			name.oninput = () => { m.name = name.value; save(); };
			const key = keyList(m, 'key');
			const delay = el('input'); delay.type = 'number'; delay.min = 0.5; delay.max = 10; delay.step = 0.5; delay.value = m.delay; delay.title = 'Seconds between lines'; delay.style.width = '54px';
			delay.oninput = () => { m.delay = parseFloat(delay.value) || 1; save(); };
			const del = el('button', 'bl-btn', '&#10005;');
			del.onclick = () => { cfg.macros.splice(idx, 1); save(); openMacros(); };
			top.append(name, key, delay, el('span', '', 's'), del);
			const lines = el('textarea');
			lines.value = m.lines; lines.rows = 2; lines.placeholder = '/home\ngg';
			lines.style.cssText = 'width:100%;box-sizing:border-box;background:#101218;color:#e8ebf2;border:1px solid #2a3042;border-radius:7px;padding:5px 7px;font:inherit;font-size:12px;resize:vertical';
			lines.oninput = () => { m.lines = lines.value; save(); };
			box.append(top, lines);
			p.appendChild(box);
		});
		const foot = el('div', 'bl-foot');
		const add = el('button', 'bl-btn', '+ Add macro');
		add.onclick = () => { if (cfg.macros.length < 20) { cfg.macros.push({ name: 'Macro ' + (cfg.macros.length + 1), key: '', lines: '', delay: 1 }); save(); openMacros(); } };
		const done = el('button', 'bl-btn', 'Done');
		done.onclick = closePanel;
		foot.append(add, done);
		p.appendChild(foot);
	}

	let quickOpen = false, quickEl = null;
	function quick(on) {
		quickOpen = on;
		if (quickEl) { quickEl.remove(); quickEl = null; }
		if (!on) return;
		quickEl = el('div', 'bl-quick', '<b style="display:block;margin-bottom:4px">Press a number</b>' +
			cfg.shortcuts.slice(0, 9).map((s2, i) => `<div><kbd>${i + 1}</kbd><span>${esc(s2.l)}</span><span style="margin-left:auto;color:#8b93a7">${esc(s2.c)}</span></div>`).join('') +
			(cfg.shortcuts.length ? '' : '<div>No shortcuts yet (Right Shift > Edit shortcuts)</div>'));
		root.appendChild(quickEl);
	}

	let panel = null;
	function closePanel() { if (panel) { panel.remove(); panel = null; } }
	function openPanel(title, sub) {
		closePanel();
		if (document.pointerLockElement) document.exitPointerLock();
		panel = el('div', 'bl-menu bl-panel');
		panel.appendChild(el('h1', '', title));
		panel.appendChild(el('div', 'bl-sub', sub));
		root.appendChild(panel);
		return panel;
	}

	const WP_COLOURS = ['#8b5cf6', '#22d3ee', '#22c55e', '#facc15', '#f97316', '#ef4444', '#ec4899', '#ffffff'];
	function openWaypoints() {
		const p = openPanel('Waypoints', 'Save places with their coordinates (F3 shows yours). Pin one to keep it on screen.');
		const form = el('div', 'bl-form');
		const name = el('input'); name.type = 'text'; name.placeholder = 'Name';
		const xs = ['X', 'Y', 'Z'].map(a => { const i = el('input'); i.type = 'number'; i.placeholder = a; return i; });
		const dim = el('select');
		for (const d of ['Overworld', 'Nether', 'End']) dim.appendChild(new Option(d, d));
		const add = el('button', 'bl-btn', 'Add');
		add.onclick = () => {
			const v = xs.map(i => Math.round(parseFloat(i.value)));
			if (v.some(isNaN)) { toast('Type the X, Y and Z'); return; }
			cfg.waypoints.push({ name: name.value.trim() || 'Waypoint ' + (cfg.waypoints.length + 1), x: v[0], y: v[1], z: v[2], dim: dim.value, pin: true, c: WP_COLOURS[cfg.waypoints.length % WP_COLOURS.length] });
			save(); openWaypoints();
		};
		form.append(name, ...xs, dim, add);
		p.appendChild(form);
		if (!cfg.waypoints.length) p.appendChild(el('div', 'bl-sub', 'No waypoints yet.'));
		cfg.waypoints.forEach((w, idx) => {
			const other = w.dim === 'Nether' ? `Overworld ${w.x * 8} ${w.z * 8}` : w.dim === 'Overworld' ? `Nether ${Math.round(w.x / 8)} ${Math.round(w.z / 8)}` : 'The End';
			const row = el('div', 'bl-wp', `<span style="color:${w.c};font-size:16px">&#9679;</span><span class="bl-wpn"><b>${esc(w.name)}</b><span>${w.x} ${w.y} ${w.z} · ${w.dim} · ${other}</span></span>`);
			const pin = el('button', 'bl-btn' + (w.pin ? ' on' : ''), 'Pin');
			pin.onclick = () => { w.pin = !w.pin; save(); openWaypoints(); };
			const cp = el('button', 'bl-btn', 'Copy');
			cp.onclick = () => copy(`${w.name}: ${w.x} ${w.y} ${w.z} (${w.dim})`).then(ok => toast(ok ? 'Copied - paste it in chat' : 'Could not copy'));
			const del = el('button', 'bl-btn', '&#10005;');
			del.onclick = () => { cfg.waypoints.splice(idx, 1); save(); openWaypoints(); };
			row.append(pin, cp, del);
			p.appendChild(row);
		});
		const close = el('button', 'bl-btn', 'Done');
		close.style.marginTop = '8px';
		close.onclick = closePanel;
		p.appendChild(close);
		name.focus();
	}

	function openShortcuts() {
		const p = openPanel('Command shortcuts', 'Hold K in game and press 1-9 to send one. First 9 are used.');
		cfg.shortcuts.forEach((sc, idx) => {
			const row = el('div', 'bl-sc');
			const l = el('input'); l.type = 'text'; l.value = sc.l; l.placeholder = 'Label';
			const c = el('input'); c.type = 'text'; c.value = sc.c; c.placeholder = '/command';
			l.oninput = () => { sc.l = l.value; save(); };
			c.oninput = () => { sc.c = c.value; save(); };
			const del = el('button', 'bl-btn', '&#10005;');
			del.onclick = () => { cfg.shortcuts.splice(idx, 1); save(); openShortcuts(); };
			row.append(l, c, del);
			p.appendChild(row);
		});
		const foot = el('div', 'bl-foot');
		const add = el('button', 'bl-btn', '+ Add');
		add.onclick = () => { cfg.shortcuts.push({ l: 'New', c: '/' }); save(); openShortcuts(); };
		const done = el('button', 'bl-btn', 'Done');
		done.onclick = closePanel;
		foot.append(add, done);
		p.appendChild(foot);
	}

	// ---- practice: click test and aim trainer -------------------------------------------------
	function arena(p, h) {
		const a = el('div', 'bl-arena');
		a.style.cssText = `position:relative;height:${h}px;border-radius:10px;background:#0b0d12;border:1px solid #262c3d;overflow:hidden;cursor:crosshair;margin:6px 0 8px`;
		p.appendChild(a);
		return a;
	}

	function openClickTest() {
		const p = openPanel('Click test', 'Click the box as fast as you can.');
		let secs = 10;
		const chips = el('div', 'bl-chips');
		const draw = () => {
			chips.innerHTML = '';
			for (const t of [5, 10, 30]) {
				const c = el('span', 'bl-chip' + (secs === t ? ' on' : ''), t + ' s' + (cfg.record.clickTest[t] ? ' (best ' + cfg.record.clickTest[t] + ')' : ''));
				c.onclick = () => { if (!running) { secs = t; draw(); } };
				chips.appendChild(c);
			}
		};
		draw();
		p.appendChild(chips);
		const a = arena(p, 170);
		const label = el('div', '', 'Click here to start');
		label.style.cssText = 'position:absolute;inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center;font-size:20px;font-weight:700;text-align:center;pointer-events:none';
		a.appendChild(label);
		let running = false, start = 0, count = 0, timer = 0;
		a.onmousedown = e => {
			e.preventDefault();
			if (!running) {
				if (Date.now() - start < secs * 1000 + 800) return; // a moment after a run before the next
				running = true; start = Date.now(); count = 0;
				timer = setInterval(() => {
					const t = (Date.now() - start) / 1000;
					if (t >= secs) {
						clearInterval(timer); running = false;
						const cps = Math.round(count / secs * 10) / 10;
						const best = cfg.record.clickTest[secs] || 0;
						if (cps > best) { cfg.record.clickTest[secs] = cps; save(); }
						label.innerHTML = `${cps} CPS<br><span style="font-size:13px;font-weight:500;color:#8b93a7">${count} clicks in ${secs} s${cps > best ? ' - new best!' : ''}<br>click to go again</span>`;
						draw();
						return;
					}
					label.innerHTML = `${(count / Math.max(0.2, t)).toFixed(1)} CPS<br><span style="font-size:13px;font-weight:500;color:#8b93a7">${(secs - t).toFixed(1)} s left</span>`;
				}, 50);
			}
			count++;
			a.style.background = '#151a26';
			setTimeout(() => { a.style.background = '#0b0d12'; }, 40);
		};
		const done = el('button', 'bl-btn', 'Done');
		done.onclick = () => { clearInterval(timer); closePanel(); };
		p.appendChild(done);
	}

	function openAimTrainer() {
		const p = openPanel('Aim trainer', 'Click the targets before they shrink away. 30 seconds.');
		const stats = el('div', 'bl-sub', 'Best score: ' + (cfg.record.aim || 0));
		p.appendChild(stats);
		const a = arena(p, 280);
		const start = el('button', 'bl-btn', 'Start');
		start.style.cssText += ';position:absolute;left:50%;top:50%;transform:translate(-50%,-50%);font-size:15px;padding:8px 18px';
		a.appendChild(start);
		let hits = 0, shots = 0, times = [], timer = 0, spawn = 0, end = 0;
		const target = () => {
			const t = el('div');
			const size = 46, born = performance.now();
			t.style.cssText = `position:absolute;width:${size}px;height:${size}px;border-radius:50%;left:${10 + Math.random() * (a.clientWidth - size - 20)}px;top:${10 + Math.random() * (a.clientHeight - size - 20)}px;background:radial-gradient(circle,#fff 0 18%,var(--bl-accent) 19% 45%,#fff 46% 58%,var(--bl-accent) 59%);transition:transform 1.6s linear;transform:scale(1)`;
			a.appendChild(t);
			requestAnimationFrame(() => { t.style.transform = 'scale(0.15)'; });
			const gone = setTimeout(() => t.remove(), 1600);
			t.onmousedown = e => { e.stopPropagation(); hits++; shots++; times.push(performance.now() - born); clearTimeout(gone); t.remove(); };
		};
		a.onmousedown = () => { if (end) shots++; };
		start.onclick = e => {
			e.stopPropagation();
			start.remove(); hits = 0; shots = 0; times = []; end = Date.now() + 30000;
			spawn = setInterval(target, 650); target();
			timer = setInterval(() => {
				const left = Math.ceil((end - Date.now()) / 1000);
				const acc = shots ? Math.round(hits / shots * 100) : 100;
				stats.textContent = `Hits ${hits}  ·  Accuracy ${acc}%  ·  ${left} s left`;
				if (left <= 0) {
					clearInterval(timer); clearInterval(spawn); end = 0;
					for (const t of a.querySelectorAll('div')) t.remove();
					const avg = times.length ? Math.round(times.reduce((x, y) => x + y, 0) / times.length) : 0;
					const score = Math.round(hits * acc / 100);
					const best = cfg.record.aim || 0;
					if (score > best) { cfg.record.aim = score; save(); }
					stats.textContent = `Score ${score}${score > best ? ' - new best!' : ''}  ·  Hits ${hits}  ·  Accuracy ${acc}%  ·  Avg reaction ${avg} ms`;
					a.appendChild(start); start.textContent = 'Again';
				}
			}, 100);
		};
		const done = el('button', 'bl-btn', 'Done');
		done.onclick = () => { clearInterval(timer); clearInterval(spawn); closePanel(); };
		p.appendChild(done);
	}

	// ---- CPS graph, screenshots, music --------------------------------------------------------
	function drawGraph(accent) {
		const g = root.querySelector('#bl-graph'), x = g.getContext('2d');
		x.clearRect(0, 0, 320, 80);
		const max = Math.max(8, ...graph.map(v => Math.max(v[0], v[1])));
		for (const [idx, colour] of [[1, '#ffffff77'], [0, accent]]) {
			x.strokeStyle = colour; x.lineWidth = 3; x.beginPath();
			graph.forEach((v, i) => { const px = i * (320 / 59), py = 76 - v[idx] / max * 70; i ? x.lineTo(px, py) : x.moveTo(px, py); });
			x.stroke();
		}
		root.querySelector('#bl-best').textContent = 'best ' + cfg.record.bestCps;
	}

	/** Press F3+B in the game for you (the game's own hitbox display; it flips on / off each time). */
	let hbShown = false, hbPending = false; // what we've told the game; the game starts with them off
	function f3b() {
		if (M.hitboxes.on === hbShown) return;
		if (!playing()) { hbPending = true; return; } // the game only takes F3+B while you're playing
		hbPending = false;
		hbShown = M.hitboxes.on;
		synth('keydown', 'F3');
		setTimeout(() => synth('keydown', 'KeyB'), 30);
		setTimeout(() => synth('keyup', 'KeyB'), 70);
		setTimeout(() => synth('keyup', 'F3'), 110);
	}

	let toastTimer = 0;
	function toast(msg) {
		let t = root.querySelector('.bl-toast');
		if (!t) { t = el('div', 'bl-toast'); root.appendChild(t); }
		t.textContent = msg; t.style.opacity = '1';
		clearTimeout(toastTimer);
		toastTimer = setTimeout(() => { t.style.opacity = '0'; }, 2200);
	}

	/** Runs in our frame callback, right after the game drew this frame, so the picture is still there. */
	function takeShot() {
		shotPending = false;
		if (!canvas) return;
		try {
			const small = document.createElement('canvas');
			small.width = 32; small.height = 18;
			small.getContext('2d').drawImage(canvas, 0, 0, 32, 18);
			const px = small.getContext('2d').getImageData(0, 0, 32, 18).data;
			let sum = 0;
			for (let i = 0; i < px.length; i += 4) sum += px[i] + px[i + 1] + px[i + 2] + px[i + 3];
			if (sum === 0) { toast('This game page doesn\'t allow screenshots'); return; }
			const a = document.createElement('a');
			const d = new Date(), pad = n => String(n).padStart(2, '0');
			a.download = `borealis-${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}_${pad(d.getHours())}.${pad(d.getMinutes())}.${pad(d.getSeconds())}.png`;
			a.href = canvas.toDataURL('image/png');
			a.click();
			toast('Screenshot saved to Downloads');
		} catch (e) {
			toast('Couldn\'t take a screenshot here');
		}
	}

	const audio = new Audio();
	let songs = [], songAt = 0;
	const songPicker = el('input');
	songPicker.type = 'file'; songPicker.accept = 'audio/*'; songPicker.multiple = true; songPicker.style.display = 'none';
	root.appendChild(songPicker);
	function playSong(i) {
		if (!songs.length) return;
		songAt = (i + songs.length) % songs.length;
		audio.src = songs[songAt].url;
		audio.play().catch(() => {});
		root.querySelector('#bl-mu-title').textContent = songs[songAt].name;
	}
	function musicUi() {
		root.querySelector('#bl-mu-play').innerHTML = audio.paused ? '&#9654;' : '&#10074;&#10074;';
		audio.volume = M.music.volume;
		root.querySelector('#bl-mu-vol').value = M.music.volume;
	}
	songPicker.onchange = () => {
		for (const f of songPicker.files) songs.push({ name: f.name.replace(/\.[^.]+$/, ''), url: URL.createObjectURL(f) });
		if (audio.paused) playSong(songs.length - songPicker.files.length);
		songPicker.value = '';
	};
	root.querySelector('#bl-mu-add').onclick = () => songPicker.click();
	root.querySelector('#bl-mu-prev').onclick = () => playSong(songAt - 1);
	root.querySelector('#bl-mu-next').onclick = () => playSong(songAt + 1);
	root.querySelector('#bl-mu-play').onclick = () => { if (!songs.length) songPicker.click(); else if (audio.paused) audio.play().catch(() => {}); else audio.pause(); };
	root.querySelector('#bl-mu-vol').oninput = e => { M.music.volume = parseFloat(e.target.value); save(); };
	audio.onended = () => playSong(songAt + 1);
	audio.onplay = audio.onpause = musicUi;
	setInterval(() => { if (!M.music.on && !audio.paused) audio.pause(); musicUi(); }, 500);

	// ---- menu ---------------------------------------------------------------------------------
	const MODS = [
		['keystrokes', 'Keystrokes', 'WASD, mouse buttons and space, with CPS', [['style', 'Style', 'select', ['Default', 'Rounded', 'Outlined', 'Rainbow']], ['scale', 'Size', 'range', 0.6, 1.6, 0.05]]],
		['cpsgraph', 'CPS graph', 'Your clicks per second over the last 6 seconds, and your best', []],
		['stats', 'Session stats', 'Play time, clicks, best CPS today and ever', []],
		['macros', 'Macros', 'Your own keys that send chat messages or commands (Right Shift > Macros)', []],
		['cpslimit', 'CPS limiter', 'Caps your clicks so servers with a click limit never kick you', [['max', 'Most clicks per second', 'range', 8, 20, 1]]],
		['combat', 'Combat timer', 'Counts down after you swing, so you know when it is safe to log out', [['secs', 'Seconds', 'range', 5, 60, 1]]],
		['waypoints', 'Waypoints', 'Save places (B opens the list); pinned ones show on screen', [['key', 'Key', 'key']]],
		['shortcuts', 'Command shortcuts', 'Hold K and press 1-9 to send /ah, /sell, /home...', [['key', 'Key', 'key']]],
		['hitboxes', 'Hitboxes', "The game's own hitboxes (F3+B) - switch or key, no F3 needed", [['key', 'Key', 'key']]],
		['screenshot', 'Screenshot key', 'Saves a picture of the game', [['key', 'Key', 'key']]],
		['music', 'Music player', 'Play your own songs while you play', [['volume', 'Volume', 'range', 0, 1, 0.05]]],
		['cps', 'CPS counter', 'Left and right clicks per second', []],
		['fps', 'FPS', 'Frames per second', []],
		['clock', 'Clock', 'Time and how long you have played', []],
		['crosshair', 'Crosshair', 'Your own crosshair on top of the game', [['style', 'Style', 'select', ['Cross', 'Dot', 'Cross + dot', 'Circle', 'T', 'X', 'Square', 'Chevron']], ['size', 'Length', 'range', 2, 14, 1], ['gap', 'Gap', 'range', 0, 10, 1], ['thick', 'Thickness', 'range', 1, 5, 1], ['outline', 'Outline', 'check'], ['colour', 'Colour', 'colour']]],
		['zoom', 'Zoom', 'Hold a key to zoom in', [['key', 'Key', 'key'], ['amount', 'Zoom', 'range', 1.5, 6, 0.25], ['smooth', 'Smooth', 'check']]],
		['brightness', 'Brightness', 'Brighter picture (like FullBright)', [['value', 'Brightness', 'range', 1.1, 2.5, 0.05]]],
		['togglesprint', 'Toggle sprint', 'Tap your sprint key once to keep sprinting', [['gameKey', 'Game sprint key', 'gamekey']]],
		['togglesneak', 'Toggle sneak', 'Tap your sneak key once to keep sneaking', [['gameKey', 'Game sneak key', 'gamekey']]],
	];
	const menu = el('div', 'bl-menu');
	/** Put the menu where you left it (kept on screen). */
	function placeMenu() {
		const p = cfg.menuPos;
		if (p.x < 0) { menu.style.left = ''; menu.style.top = ''; menu.style.transform = ''; return; }
		const r = menu.getBoundingClientRect();
		menu.style.transform = 'none';
		menu.style.left = Math.max(0, Math.min(innerWidth - Math.min(r.width || 360, innerWidth), p.x * innerWidth)) + 'px';
		menu.style.top = Math.max(0, Math.min(innerHeight - 40, p.y * innerHeight)) + 'px';
	}
	// hold anywhere on the menu that isn't a control and drag it
	menu.addEventListener('mousedown', e => {
		if (e.button !== 0 || e.target.closest('input,select,button,.bl-sw,.bl-more,.bl-swatch,.bl-chip')) return;
		const r = menu.getBoundingClientRect(), dx = e.clientX - r.left, dy = e.clientY - r.top;
		menu.classList.add('bl-moving');
		const mv = ev => {
			cfg.menuPos = { x: (ev.clientX - dx) / innerWidth, y: (ev.clientY - dy) / innerHeight };
			placeMenu();
		};
		const up = () => { menu.classList.remove('bl-moving'); window.removeEventListener('mousemove', mv); window.removeEventListener('mouseup', up); save(); };
		window.addEventListener('mousemove', mv);
		window.addEventListener('mouseup', up);
		e.preventDefault();
	});
	window.addEventListener('resize', () => { if (menuOpen) placeMenu(); });
	menu.style.display = 'none';
	root.appendChild(menu);
	let picker = null;

	const keyListOf = v => Array.isArray(v) ? v : (v ? [v] : []);
	/** Does this key (or any of these keys) match? Lite keys can be one key or a list. */
	const isKey = (v, code) => !!code && keyListOf(v).includes(code);
	/** Key chips with x to remove and + to add another key. */
	function keyList(obj, key, onChange) {
		const box = el('span');
		box.style.cssText = 'display:inline-flex;flex-wrap:wrap;gap:4px;justify-content:flex-end';
		const draw = () => {
			box.innerHTML = '';
			const list = keyListOf(obj[key]);
			list.forEach(code => {
				const chip = el('button', 'bl-btn', esc(keyLabel(code)) + ' <span style="opacity:.6">&#10005;</span>');
				chip.title = 'Remove this key';
				chip.onclick = () => { obj[key] = list.filter(c => c !== code); save(); draw(); if (onChange) onChange(); };
				box.appendChild(chip);
			});
			const add = el('button', 'bl-btn', list.length ? '+' : '+ Add key');
			add.title = 'Add another key';
			add.onclick = () => { add.textContent = 'Press a key...'; bindTarget = code => { if (!list.includes(code)) obj[key] = list.concat(code); save(); draw(); if (onChange) onChange(); }; };
			box.appendChild(add);
		};
		draw();
		return box;
	}

	function keyLabel(code) {
		if (/^Mouse[0-2]$/.test(code)) return ['Left click', 'Middle click', 'Right click'][+code[5]];
		return (code || 'None').replace(/^Key/, '').replace(/^Digit/, '').replace(/Left$/, ' (L)').replace(/Right$/, ' (R)');
	}

	function buildMenu() {
		menu.innerHTML = '';
		menu.appendChild(el('h1', '', 'Borealis <span style="color:var(--bl-accent)">Lite</span>'));
		menu.appendChild(el('div', 'bl-sub', 'Looks-only mods. Hold and drag this menu or the HUD to move them.'));
		for (const [id, name, desc, settings] of MODS) {
			const m = M[id];
			const box = el('div', 'bl-mod');
			const row = el('div', 'bl-row', `<span class="bl-name">${name}<span class="bl-desc">${desc}</span></span>`);
			if (settings.length) {
				const more = el('span', 'bl-more', '&#8943;');
				more.onclick = () => box.classList.toggle('open');
				row.appendChild(more);
			}
			const sw = el('div', 'bl-sw' + (m.on ? ' on' : ''));
			sw.onclick = () => { m.on = !m.on; sw.classList.toggle('on', m.on); if (!m.on && toggled[id] !== undefined) toggled[id] = false; if (id === 'hitboxes') f3b(); placeHud(); save(); };
			row.appendChild(sw);
			box.appendChild(row);
			const set = el('div', 'bl-set');
			for (const s of settings) set.appendChild(settingRow(m, s));
			box.appendChild(set);
			menu.appendChild(box);
		}
		const acc = el('div', 'bl-mod');
		acc.appendChild(settingRow(cfg, ['accent', 'HUD accent colour', 'colour'], true));
		menu.appendChild(acc);
		const tools = el('div', 'bl-foot');
		const wpBtn = el('button', 'bl-btn', 'Waypoints');
		wpBtn.onclick = () => openWaypoints();
		const scBtn = el('button', 'bl-btn', 'Edit shortcuts');
		scBtn.onclick = () => openShortcuts();
		const ctBtn = el('button', 'bl-btn', 'Click test');
		ctBtn.onclick = () => openClickTest();
		const mcBtn = el('button', 'bl-btn', 'Macros');
		mcBtn.onclick = () => openMacros();
		const atBtn = el('button', 'bl-btn', 'Aim trainer');
		atBtn.onclick = () => openAimTrainer();
		const akBtn = el('button', 'bl-btn', 'Extra game keys');
		akBtn.onclick = () => openAliases();
		tools.append(wpBtn, scBtn, mcBtn, akBtn, ctBtn, atBtn);
		menu.appendChild(tools);
		const foot = el('div', 'bl-foot');
		const keyBtn = el('span', '', '<span style="font-size:12px;color:#c8cdda">Menu keys</span>');
		keyBtn.style.cssText = 'display:inline-flex;align-items:center;gap:6px';
		keyBtn.appendChild(keyList(cfg, 'menuKey', () => { if (!keyListOf(cfg.menuKey).length) { cfg.menuKey = ['ShiftRight']; save(); buildMenu(); } }));
		const reset = el('button', 'bl-btn', 'Reset positions');
		reset.onclick = () => { for (const id of Object.keys(hud)) { M[id].x = DEFAULTS.mods[id].x; M[id].y = DEFAULTS.mods[id].y; } cfg.menuPos = { x: -1, y: -1 }; placeMenu(); placeHud(); save(); };
		foot.append(keyBtn, reset);
		menu.appendChild(foot);
	}

	function settingRow(obj, [key, label, type, a, b, step], padded) {
		const row = el('div', 'bl-row', `<span>${label}</span>`);
		if (padded) row.style.padding = '9px 10px';
		if (type === 'range') {
			const r = el('input');
			Object.assign(r, { type: 'range', min: a, max: b, step, value: obj[key] });
			const v = el('span', '', String(obj[key]));
			v.style.cssText = 'width:34px;text-align:right;color:#8b93a7';
			r.oninput = () => { obj[key] = parseFloat(r.value); v.textContent = r.value; placeHud(); save(); };
			row.append(r, v);
		} else if (type === 'check') {
			const sw = el('div', 'bl-sw' + (obj[key] ? ' on' : ''));
			sw.onclick = () => { obj[key] = !obj[key]; sw.classList.toggle('on', obj[key]); save(); };
			row.appendChild(sw);
		} else if (type === 'select') {
			const sel = el('select');
			for (const o of a) sel.appendChild(new Option(o, o, false, o === obj[key]));
			sel.onchange = () => { obj[key] = sel.value; save(); };
			row.appendChild(sel);
		} else if (type === 'key') {
			row.appendChild(keyList(obj, key));
		} else if (type === 'gamekey') {
			const btn = el('button', 'bl-btn', keyLabel(obj[key]));
			btn.onclick = () => { btn.textContent = 'Press a key...'; bindTarget = code => { obj[key] = code; save(); btn.textContent = keyLabel(code); }; };
			row.appendChild(btn);
		} else if (type === 'colour') {
			const sw = el('div', 'bl-swatch');
			let shown = false; // keeps animating while the swatch is in the menu
			const tick = () => {
				if (sw.isConnected) shown = true; else if (shown) return;
				sw.style.background = obj[key].anim === 'Gradient' ? `linear-gradient(90deg,${obj[key].c1},${obj[key].c2})` : colourNow(obj[key]);
				requestAnimationFrame(tick);
			};
			requestAnimationFrame(tick);
			sw.onclick = () => openPicker(obj[key], sw);
			row.appendChild(sw);
		}
		return row;
	}

	/** Colour wheel popup: hue around, white in the middle, brightness slider, animation, speed. */
	function openPicker(c, anchor) {
		if (picker) picker.remove();
		picker = el('div', 'bl-picker');
		let second = false;
		const draw = () => {
			const cur = second ? c.c2 : c.c1, hsv = rgb2hsv(...hex2rgb(cur));
			picker.innerHTML = '';
			const chips = el('div', 'bl-chips');
			for (const a of ANIMS) {
				const ch = el('span', 'bl-chip' + (c.anim === a ? ' on' : ''), a);
				ch.onclick = () => { c.anim = a; if (a !== 'Gradient') second = false; save(); draw(); };
				chips.appendChild(ch);
			}
			picker.appendChild(chips);
			if (c.anim === 'Gradient') {
				const which = el('div', 'bl-chips');
				for (const [lab, s] of [['Colour 1', false], ['Colour 2', true]]) {
					const ch = el('span', 'bl-chip' + (second === s ? ' on' : ''), lab + ` <span style="display:inline-block;width:10px;height:10px;border-radius:3px;background:${s ? c.c2 : c.c1}"></span>`);
					ch.onclick = () => { second = s; draw(); };
					which.appendChild(ch);
				}
				picker.appendChild(which);
			}
			const wrap = el('div');
			wrap.style.cssText = 'display:flex;gap:12px;align-items:center';
			const wheel = el('div', 'bl-wheel');
			const dark = el('div', 'bl-dark');
			dark.style.opacity = String(1 - hsv[2]);
			const knob = el('div', 'bl-knob');
			const ang = hsv[0] * Math.PI * 2, rad = hsv[1] * 75;
			knob.style.left = (75 + Math.cos(ang) * rad) + 'px';
			knob.style.top = (75 + Math.sin(ang) * rad) + 'px';
			knob.style.background = cur;
			wheel.append(dark, knob);
			const setFrom = e => {
				const r = wheel.getBoundingClientRect(), dx = e.clientX - r.left - 75, dy = e.clientY - r.top - 75;
				let h = Math.atan2(dy, dx) / (Math.PI * 2); if (h < 0) h += 1;
				const s = Math.min(1, Math.hypot(dx, dy) / 75);
				const hex = rgb2hex(...hsv2rgb(h, s, hsv[2] < 0.05 ? 1 : hsv[2]));
				if (second) c.c2 = hex; else c.c1 = hex;
				save(); draw();
			};
			wheel.onmousedown = e => {
				setFrom(e);
				const mv = ev => setFrom(ev), up = () => { window.removeEventListener('mousemove', mv); window.removeEventListener('mouseup', up); };
				window.addEventListener('mousemove', mv);
				window.addEventListener('mouseup', up);
			};
			const bright = el('input');
			Object.assign(bright, { type: 'range', min: 0, max: 1, step: 0.01, value: hsv[2] });
			bright.style.cssText = 'writing-mode:vertical-lr;direction:rtl;width:18px;height:150px';
			bright.oninput = () => { const hex = rgb2hex(...hsv2rgb(hsv[0], hsv[1], parseFloat(bright.value))); if (second) c.c2 = hex; else c.c1 = hex; save(); draw(); };
			wrap.append(wheel, bright);
			picker.appendChild(wrap);
			if (c.anim !== 'Static') {
				const sp = el('div', 'bl-row', '<span>Speed</span>');
				sp.style.padding = '8px 0 0';
				const r = el('input');
				Object.assign(r, { type: 'range', min: 1, max: 10, step: 1, value: c.speed });
				r.oninput = () => { c.speed = parseFloat(r.value); save(); };
				sp.appendChild(r);
				picker.appendChild(sp);
			}
			const done = el('button', 'bl-btn', 'Done');
			done.style.marginTop = '10px';
			done.onclick = () => { picker.remove(); picker = null; };
			picker.appendChild(done);
		};
		draw();
		const r = anchor.getBoundingClientRect();
		picker.style.left = Math.min(innerWidth - 270, r.right + 12) + 'px';
		picker.style.top = Math.max(10, Math.min(innerHeight - 330, r.top - 60)) + 'px';
		root.appendChild(picker);
	}

	function toggleMenu(force) {
		menuOpen = force === undefined ? !menuOpen : force;
		if (menuOpen) {
			buildMenu();
			if (document.pointerLockElement) document.exitPointerLock();
		} else if (picker) {
			picker.remove();
			picker = null;
		}
		menu.style.display = menuOpen ? '' : 'none';
		if (menuOpen) placeMenu();
		root.classList.toggle('bl-edit', menuOpen);
		holdKeys();
		save();
	}

	placeHud();
	requestAnimationFrame(frame);
	console.log('[Borealis Lite] loaded - press Right Shift for the menu');
})();
