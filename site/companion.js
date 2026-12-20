/* The site's companion: the same animations and rules the app uses (frame order, speeds,
   which pose to rest in), played from the app's own artwork. */
(function () {
  'use strict';
  var BASE = 'characters/';
  var NAMES = { pillo: 'Pillo', wisp: 'Wispy', cloudpup: 'Puff', owl: 'Hoot', star: 'Twinkle', moon: 'Moony' };
  var ORDER = ['pillo', 'wisp', 'cloudpup', 'owl', 'star', 'moon'];
  // key: [milliseconds per frame, loops, first looping frame, breathing period in ms]
  var A = {
    idle: [900, true, 1, 3600], wave: [260, false, 1, 0], yawn: [260, false, 1, 0],
    settle_tv: [500, true, 2, 4200], settle_headphones: [500, true, 3, 4200], winddown: [550, false, 1, 4600],
    asleep: [1000, true, 1, 5000], wake_gentle: [320, false, 1, 0], alarm_wake: [320, false, 1, 0],
    jump_rope: [120, true, 1, 0], tap: [260, false, 1, 0], stop_timer: [260, false, 1, 0]
  };
  var reduce = window.matchMedia && matchMedia('(prefers-reduced-motion: reduce)').matches;
  var manifest = null, listeners = [], current = localStorage.getItem('sw-char') || 'pillo';
  if (!NAMES[current]) current = 'pillo';

  function has(c, a) { return manifest && manifest[c] && manifest[c][a]; }
  // The closest animation a character really has (mirrors the app's fallbacks).
  function pick(c, want) {
    if (has(c, want)) return want;
    var alt = {
      settle_tv: 'settle_headphones', settle_headphones: 'settle_tv', alarm_wake: 'wake_gentle',
      jump_rope: 'wave', yawn: 'wave'
    }[want];
    if (alt && has(c, alt)) return alt;
    if (want === 'wave' && has(c, 'tap')) return 'tap';
    if (want === 'tap' && has(c, 'wave')) return 'wave';
    return has(c, 'idle') ? 'idle' : null;
  }
  function url(c, f) { return BASE + c + '/' + f; }
  function preload(c) {
    if (!manifest || !manifest[c]) return;
    Object.keys(manifest[c]).forEach(function (a) { manifest[c][a].forEach(function (f) { (new Image()).src = url(c, f); }); });
  }

  /* Plays animations into one <img>. */
  function Player(img, getChar) {
    this.img = img; this.getChar = getChar; this.t = 0; this.token = 0; this.anim = null;
    this.box = img.parentNode;
  }
  Player.prototype.play = function (want, done) {
    var self = this, c = this.getChar(), a = pick(c, want);
    clearTimeout(this.t); var tok = ++this.token;
    if (!a) return;
    this.anim = a;
    var files = manifest[c][a], spec = A[a], base = spec[0];
    // frames per original frame, so generated in-betweens share that frame's time
    var groups = {}; files.forEach(function (f) { var n = f.match(/_(\d\d)/)[1]; groups[n] = (groups[n] || 0) + 1; });
    var loopStart = 0;
    for (var k = 0; k < files.length; k++) { if (+files[k].match(/_(\d\d)/)[1] >= spec[2]) { loopStart = k; break; } }
    var i = 0, img = this.img, box = this.box;
    if (box) { box.style.setProperty('--breath', (spec[3] || 3600) + 'ms'); box.classList.toggle('nobreath', !spec[3] || reduce); }
    (function step() {
      if (tok !== self.token) return;
      img.src = url(c, files[i]);
      var n = files[i].match(/_(\d\d)/)[1];
      var wait = base / groups[n];
      i++;
      if (i >= files.length) {
        if (spec[1]) i = loopStart;
        else { self.t = setTimeout(function () { if (tok === self.token && done) done(); }, wait); return; }
      }
      self.t = setTimeout(step, wait);
    })();
  };
  Player.prototype.stop = function () { clearTimeout(this.t); this.token++; };

  function onChar(fn) { listeners.push(fn); }
  function setChar(c) {
    if (!NAMES[c]) return;
    current = c; localStorage.setItem('sw-char', c); preload(c);
    listeners.forEach(function (fn) { fn(c); });
  }

  /* ---------- the hero stage: a real little state machine ---------- */
  function initStage() {
    var root = document.getElementById('stage'); if (!root) return;
    var btn = root.querySelector('.char'), img = btn.querySelector('img'), bubble = root.querySelector('.bubble');
    var read = root.querySelector('.readout'), ring = root.querySelector('.ring'), prog = root.querySelector('.prog');
    var C = 2 * Math.PI * 130;
    var P = new Player(img, function () { return current; });
    var st = { mode: 'idle', start: 0, end: 0, celebrate: false, variant: 0 };
    var tick = null, bt = null, idleT = null, oneShot = false;

    function say(text, ms) {
      bubble.textContent = text; bubble.classList.add('show'); clearTimeout(bt);
      bt = setTimeout(function () { bubble.classList.remove('show'); }, ms || 2200);
    }
    function resting() {
      if (st.mode === 'sleep') return 'asleep';
      if (st.celebrate) return 'jump_rope';
      if (st.mode === 'timer') {
        var total = st.end - st.start, left = st.end - Date.now();
        if (left <= Math.max(3500, total * 0.2)) return 'winddown';
        return st.variant ? 'settle_headphones' : 'settle_tv';
      }
      return 'idle';
    }
    var lastRest = null;
    function rest(force) {
      var r = resting();
      if (!force && r === lastRest && !oneShot) return;
      lastRest = r; oneShot = false; P.play(r);
    }
    function react(anim, text) {
      if (text) say(text);
      oneShot = true; P.play(anim, function () { oneShot = false; lastRest = null; rest(true); });
    }
    function scheduleIdle() {
      clearTimeout(idleT);
      if (reduce) return;
      idleT = setTimeout(function () {
        if (st.mode === 'idle' && !oneShot) react('yawn', 'Sleepy…');
        scheduleIdle();
      }, 14000 + Math.random() * 8000);
    }
    function setRing(frac) { prog.style.strokeDashoffset = (C * (1 - frac)).toFixed(1); }
    function paint() {
      if (st.mode === 'timer') {
        var left = st.end - Date.now();
        if (left <= 0) {
          st.mode = 'sleep'; ring.classList.add('off'); read.textContent = 'Asleep. Tap to wake.';
          say('Goodnight. Tap me when you are up.', 3500); clearInterval(tick); sync(); rest(true); return;
        }
        setRing(left / (st.end - st.start));
        var s = Math.ceil(left / 1000); read.textContent = 'Timer ends in 0:' + (s < 10 ? '0' : '') + s;
        rest(false);
      }
    }
    function startTimer() {
      st.mode = 'timer'; st.celebrate = false; st.variant = 1 - st.variant;
      st.start = Date.now(); st.end = st.start + 24000;
      ring.classList.remove('off'); setRing(1); lastRest = null; rest(true);
      say(st.variant ? 'Headphones on.' : 'Popcorn time.', 1800);
      clearInterval(tick); tick = setInterval(paint, 200); paint();
      sync();
    }
    function stopTimer() {
      if (st.mode !== 'timer') return;
      st.mode = 'idle'; clearInterval(tick); ring.classList.add('off'); read.textContent = 'Timer stopped.';
      react('stop_timer', 'Timer stopped'); sync();
    }
    function wake() {
      st.mode = 'idle'; st.celebrate = true; ring.classList.add('off');
      read.textContent = 'Good morning.'; say('Good morning!', 3500);
      oneShot = true; P.play('wake_gentle', function () {
        oneShot = false; lastRest = null; rest(true);
        setTimeout(function () { st.celebrate = false; lastRest = null; rest(true); read.textContent = ''; }, 4200);
      });
      sync();
    }
    function sync() {
      root.querySelector('[data-act=start]').hidden = st.mode !== 'idle';
      root.querySelector('[data-act=stop]').hidden = st.mode !== 'timer';
      root.querySelector('[data-act=wake]').hidden = st.mode !== 'sleep';
    }

    btn.addEventListener('click', function () {
      scheduleIdle();
      if (st.mode === 'sleep') return wake();
      if (st.mode === 'timer') return say(['Shh, almost asleep.', 'Ooh, cozy.', 'Mm-hm.'][Math.floor(Math.random() * 3)]);
      react('tap', ['Hi!', 'Boop.', 'Hello!', 'Hehe.'][Math.floor(Math.random() * 4)]);
    });
    var greeted = false;
    btn.addEventListener('pointerenter', function (e) {
      if (!greeted && st.mode === 'idle' && !oneShot) { greeted = true; react('wave', 'Hello!'); }
    });
    root.addEventListener('click', function (e) {
      var b = e.target.closest('[data-act]'); if (!b) return;
      scheduleIdle();
      var a = b.getAttribute('data-act');
      if (a === 'start') startTimer(); else if (a === 'stop') stopTimer(); else if (a === 'wake') wake();
      else if (a === 'wave') { if (st.mode === 'idle') react('wave', 'Hi there!'); else say('Busy winding down.'); }
      else if (a === 'yawn') { if (st.mode === 'idle') react('yawn', 'Aaah…'); else say('Not now.'); }
    });
    var chips = root.querySelector('.chips');
    ORDER.forEach(function (id) {
      var c = document.createElement('button'); c.className = 'chip'; c.type = 'button'; c.textContent = NAMES[id]; c.dataset.id = id;
      c.addEventListener('click', function () { setChar(id); react('wave', 'I am ' + NAMES[id] + '.'); });
      chips.appendChild(c);
    });
    function mark() { [].forEach.call(chips.children, function (c) { c.setAttribute('aria-pressed', c.dataset.id === current); }); }
    onChar(function () { lastRest = null; mark(); rest(true); });
    mark(); sync(); setRing(1); ring.classList.add('off');
    rest(true); scheduleIdle();
    // say hello when the page opens
    if (!reduce) setTimeout(function () { if (st.mode === 'idle' && !oneShot) { greeted = true; react('wave', 'Hello! Poke me.'); } }, 900);
    root.dataset.ready = '1';
  }

  /* ---------- small looping stages for the "a night" row ---------- */
  function initMinis() {
    [].forEach.call(document.querySelectorAll('[data-mini]'), function (el) {
      var img = el.querySelector('img'), spec = el.getAttribute('data-mini').split('>');
      var P = new Player(img, function () { return current; }), vis = false, n = 0;
      function run() {
        if (!vis) return;
        var a = spec[n % spec.length]; n++;
        // sequences like "wake_gentle>jump_rope" play each in turn, then repeat
        var s = A[pick(current, a)] || A.idle;
        if (spec.length > 1 || !s[1]) P.play(a, function () { setTimeout(run, 900); });
        else P.play(a);
      }
      if ('IntersectionObserver' in window) {
        new IntersectionObserver(function (es) { vis = es[0].isIntersecting; if (vis) { n = 0; run(); } else P.stop(); }).observe(el);
      } else { vis = true; run(); }
      onChar(function () { P.stop(); n = 0; run(); });
    });
  }

  function initMeet() {
    var host = document.getElementById('meet'); if (!host) return;
    var notes = { pillo: 'a stitched pillow', wisp: 'a wisp of night air', cloudpup: 'a cloud puppy', owl: 'a night owl', star: 'a small star', moon: 'a crescent moon' };
    ORDER.forEach(function (id) {
      var b = document.createElement('button'); b.className = 'pal'; b.type = 'button';
      b.innerHTML = '<img alt="" width="400" height="400" loading="lazy"><b>' + NAMES[id] + '</b><small>' + notes[id] + '</small>';
      var img = b.querySelector('img'); img.src = url(id, manifest[id].idle[0]);
      var P = new Player(img, function () { return id; });
      b.addEventListener('pointerenter', function () { P.play('wave', function () { P.play('idle'); }); });
      b.addEventListener('pointerleave', function () { P.stop(); img.src = url(id, manifest[id].idle[0]); });
      b.addEventListener('click', function () { setChar(id); document.getElementById('top').scrollIntoView({ behavior: reduce ? 'auto' : 'smooth' }); });
      host.appendChild(b);
    });
  }

  fetch(BASE + 'manifest.json').then(function (r) { return r.json(); }).then(function (m) {
    manifest = m; preload(current); initStage(); initMinis(); initMeet();
  });

  /* twinkling stars */
  document.querySelectorAll('.sky').forEach(function (sky) {
    var n = +(sky.dataset.stars || 70);
    for (var i = 0; i < n; i++) {
      var s = document.createElement('i');
      s.style.left = Math.random() * 100 + '%'; s.style.top = Math.random() * 100 + '%';
      s.style.animationDelay = (Math.random() * 4).toFixed(2) + 's'; s.style.animationDuration = (3 + Math.random() * 4).toFixed(1) + 's';
      var z = Math.random() < .15 ? 3 : 2; s.style.width = s.style.height = z + 'px';
      sky.appendChild(s);
    }
  });
})();
