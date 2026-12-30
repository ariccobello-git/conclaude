// Runs before every page of a service. It adapts the page to a TV and never reads what is typed or shown:
// the only thing it tells the app is whether a game is streaming (true/false).
(() => {
  if (window.__cc) return;
  const top = window === window.top;

  // 1. Room: pages are laid out on 1280 x 720 points, the space their TV and desktop designs expect.
  //    The stick would give them 960 x 540, where titles overlap and buttons fall off the edge.
  const WIDTH = 'width=1280';
  const fit = (meta) => { if (meta.name === 'viewport' && meta.content !== WIDTH) meta.content = WIDTH; };
  if (top) {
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

  // 2. Focus: what the arrows are on is always clearly outlined.
  try {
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
    const now = [...document.querySelectorAll('video')].some(isGame);
    if (now === streaming) return;
    streaming = now;
    try { ConClaude.postMessage(now ? 'stream:1' : 'stream:0'); } catch (e) { /* not inside the app */ }
  };
  ['playing', 'pause', 'ended', 'emptied', 'resize'].forEach((n) => document.addEventListener(n, () => setTimeout(check, 50), true));
  setInterval(check, 1500);

  // 4. One way to move: outside a game the app turns gamepad and remote into the same keys, so the page sees
  //    the gamepad connected but at rest and never moves twice. In a game it gets the real one.
  let resting = null;
  const real = navigator.getGamepads && navigator.getGamepads.bind(navigator);
  if (real) {
    const pads = () => {
      if (streaming) {
        const list = real();
        for (const p of list) if (p) return list;
      }
      return resting ? [resting, null, null, null] : [null, null, null, null];
    };
    try { Object.defineProperty(Navigator.prototype, 'getGamepads', { value: pads, configurable: true, writable: true }); } catch (e) { /* keep the original */ }
  }

  // 5. Sound: services ask for the smallest audio reserve, which this processor cannot refill in time and the
  //    sound crackles. A reserve of 80 ms is still in step with the picture.
  for (const name of ['AudioContext', 'webkitAudioContext']) {
    const Original = window[name];
    if (!Original) continue;
    window[name] = new Proxy(Original, {
      construct: (target, args, self) => Reflect.construct(target, [{ ...(args[0] || {}), latencyHint: 0.08 }], self),
    });
  }

  window.__cc = {
    pad(id) {
      if (!id) { resting = null; return; }
      if (resting && resting.id === id) return;
      resting = {
        id, index: 0, connected: true, mapping: 'standard', timestamp: 0, axes: [0, 0, 0, 0],
        buttons: Array.from({ length: 17 }, () => ({ pressed: false, touched: false, value: 0 })),
        vibrationActuator: null, hapticActuators: [],
      };
      const event = new Event('gamepadconnected');
      event.gamepad = resting;
      window.dispatchEvent(event);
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
