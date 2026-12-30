// Runs before every page of a service. It adapts the page to a TV and never reads what is typed or shown:
// the only thing it tells the app is whether a game is streaming (true/false).
(() => {
  if (window.__cc) return;
  const top = window === window.top;
  const light = navigator.userAgent.includes('SmartTV');
  const xbox = location.hostname === 'play.xbox.com';

  // 1. Room (not for Xbox, whose TV page is made for the size the stick gives): pages are laid out on 1280 x 720 points, the space their TV and desktop designs expect.
  //    The stick would give them 960 x 540, where titles overlap and buttons fall off the edge.
  const WIDTH = 'width=1280';
  const fit = (meta) => { if (meta.name === 'viewport' && meta.content !== WIDTH) meta.content = WIDTH; };
  if (top && !xbox) {
    const setUp = () => {
      const metas = document.querySelectorAll('meta[name=viewport]');
      if (metas.length) metas.forEach(fit);
      else if (document.head) {
        const meta = document.createElement('meta');
        meta.name = 'viewport';
        meta.content = WIDTH;
        document.head.prepend(meta);
      }
    };
    new MutationObserver((list, self) => {
      if (document.head) setUp();
      if (document.readyState !== 'loading') {
        self.disconnect();
        new MutationObserver(setUp).observe(document.head, { childList: true, subtree: true, attributes: true, attributeFilter: ['content'] });
      }
    }).observe(document, { childList: true, subtree: true });
  }

  // 2. Focus: what the arrows are on is always clearly outlined (Xbox already does it).
  if (!xbox) try {
    const sheet = new CSSStyleSheet();
    sheet.replaceSync(':focus-visible{outline:3px solid #FFD34E!important;outline-offset:2px!important}');
    document.adoptedStyleSheets = [...document.adoptedStyleSheets, sheet];
  } catch (e) { /* very old engine: the page's own focus style stays */ }

  // 3. Is a game streaming? A live video fed by a connection, large on the screen.
  let streaming = false;
  const isGame = (v) => {
    const live = v.srcObject && v.srcObject.getVideoTracks && v.srcObject.getVideoTracks().some((t) => t.readyState === 'live');
    return !!live && !v.paused && v.readyState >= 2 && v.getBoundingClientRect().width > innerWidth / 2;
  };
  const check = () => {
    const now = !!document.querySelector('#game-stream video') || [...document.querySelectorAll('video')].some(isGame);
    if (now === streaming) return;
    streaming = now;
    if (now && steady) applySound();
    try { ConClaude.postMessage(now ? 'stream:1' : 'stream:0'); } catch (e) { /* not inside the app */ }
  };
  ['playing', 'pause', 'ended', 'emptied', 'resize'].forEach((n) => document.addEventListener(n, () => setTimeout(check, 50), true));
  setInterval(check, 1500);

  // 4. Xbox: the bar with logo and icons leaves an empty strip above it and lies over the first titles.
  //    It moves up into the strip, and the page starts below it.
  if (xbox && top) {
    const tidy = () => {
      if (streaming || scrollY > 4) return;
      const shell = document.querySelector('.z-shell-top');
      const nav = shell && shell.querySelector('nav');
      const page = shell && shell.nextElementSibling;
      if (!nav || !page) return;
      const shown = (e) => { const r = e.getBoundingClientRect(); return r.width > 20 && r.height > 8 && r.bottom > 0 && r.top < innerHeight; };
      const parts = [...nav.querySelectorAll('button,a')].filter(shown).map((e) => e.getBoundingClientRect());
      if (!parts.length) return;
      const moved = parseFloat(nav.dataset.ccUp || 0);
      const up = Math.max(0, Math.min(...parts.map((r) => r.top)) + moved - 16);
      if (Math.abs(up - moved) > 1) { nav.style.translate = `0 ${-up}px`; nav.dataset.ccUp = up; }
      const bar = Math.max(...parts.map((r) => r.bottom)) + moved - up + 14;
      let first = Infinity;
      const texts = document.createTreeWalker(page, NodeFilter.SHOW_TEXT);
      for (let n = 0, t; n < 15 && (t = texts.nextNode());) {
        const e = t.parentElement;
        if (!t.data.trim() || shell.contains(e) || !shown(e) || getComputedStyle(e).visibility === 'hidden') continue;
        n++;
        first = Math.min(first, e.getBoundingClientRect().top);
      }
      const added = parseFloat(page.dataset.ccDown || 0);
      const down = Math.max(0, Math.min(200, bar - (first - added)));
      if (first < Infinity && Math.abs(down - added) > 1) { page.style.marginTop = `${down}px`; page.dataset.ccDown = down; }
    };
    setInterval(tidy, 700);
  }

  // 5. The game's connection, only to read its figures when the menu is open and to steady the sound on request.
  const lines = new Set();
  let steady = false;
  const proto = window.RTCPeerConnection && RTCPeerConnection.prototype;
  if (proto) {
    // A lighter picture stream for Xbox: 6 Mbit/s is plenty for 720p and leaves the processor time for the sound.
    // The same limit, set the same way, is an option of the open-source players XC Neo and Better xCloud.
    const LIMIT = 'b=AS:6000';
    const cap = (sdp) => {
      let video = false;
      return sdp.split('\r\n').flatMap((line) => {
        if (line.startsWith('m=')) video = line.startsWith('m=video');
        if (video && line.startsWith('b=AS:')) return [];
        return video && line.startsWith('c=') ? [line, LIMIT] : [line];
      }).join('\r\n');
    };
    const local = proto.setLocalDescription;
    proto.setLocalDescription = function (...args) {
      const d = args[0];
      if (xbox && light && d && d.type === 'offer' && d.sdp) args[0] = { type: d.type, sdp: cap(d.sdp) };
      return local.apply(this, args);
    };
    const original = proto.setRemoteDescription;
    proto.setRemoteDescription = function (...args) { lines.add(this); return original.apply(this, args); };
  }
  const applySound = () => {
    for (const line of lines) for (const r of line.getReceivers()) {
      if (!r.track || r.track.kind !== 'audio') continue;
      try { if ('jitterBufferTarget' in r) r.jitterBufferTarget = steady ? 150 : null; else r.playoutDelayHint = steady ? 0.15 : null; } catch (e) { /* not on this engine */ }
    }
  };

  window.__cc = {
    sound(on) { steady = on; applySound(); },
    async stats() {
      const out = [];
      for (const line of lines) {
        if (line.connectionState !== 'connected') { if (line.connectionState === 'closed') lines.delete(line); continue; }
        for (const s of (await line.getStats()).values()) {
          if (s.type !== 'inbound-rtp') continue;
          if (s.kind === 'video' && s.framesDecoded) {
            out.push(`Video ${s.frameWidth}x${s.frameHeight}, ${Math.round(s.framesPerSecond || 0)} fps, ${Math.round(1000 * s.totalDecodeTime / s.framesDecoded)} ms, persi ${s.framesDropped || 0}, ${s.decoderImplementation || '?'}`);
          }
          if (s.kind === 'audio' && s.totalSamplesReceived) {
            out.push(`Audio ricostruito ${(100 * (s.concealedSamples || 0) / s.totalSamplesReceived).toFixed(1)}%, persi ${s.packetsLost || 0}`);
          }
        }
      }
      try { ConClaude.postMessage('stats:' + out.join('\n')); } catch (e) { /* not inside the app */ }
    },
    // Back: closes the window open on the page, if any. Returns false when there is none.
    back() {
      const open = [...document.querySelectorAll('[role=dialog],[aria-modal=true],dialog[open]')]
        .some((d) => { const r = d.getBoundingClientRect(); return r.width > 0 && r.height > 0; });
      if (!open) return false;
      const target = document.activeElement || document.body;
      for (const type of ['keydown', 'keyup']) {
        target.dispatchEvent(new KeyboardEvent(type, { key: 'Escape', code: 'Escape', keyCode: 27, which: 27, bubbles: true, cancelable: true }));
      }
      return true;
    },
  };
})();
