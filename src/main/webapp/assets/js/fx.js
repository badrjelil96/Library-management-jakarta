(function () {
    'use strict';
    var reduce = window.matchMedia && matchMedia('(prefers-reduced-motion: reduce)').matches;
    var touch = window.matchMedia && matchMedia('(hover: none)').matches;
    var $ = function (s, r) { return (r || document).querySelector(s); };
    var root = document.documentElement;
    var rnd = function (a, b) { return a + Math.random() * (b - a); };

    /* ---------- particle canvas: confetti, hearts, book rain ---------- */
    var cv, cx, parts = [], raf = 0;
    function size() {
        if (!cv) return;
        var d = window.devicePixelRatio || 1;
        cv.width = innerWidth * d; cv.height = innerHeight * d; cx.setTransform(d, 0, 0, d, 0, 0);
    }
    function ensure() {
        if (cv) return;
        cv = document.createElement('canvas');
        cv.style.cssText = 'position:fixed;inset:0;width:100%;height:100%;pointer-events:none;z-index:200';
        document.body.appendChild(cv); cx = cv.getContext('2d'); size();
    }
    addEventListener('resize', size);
    function loop() {
        cx.clearRect(0, 0, innerWidth, innerHeight);
        parts = parts.filter(function (p) { return p.life > 0 && p.y < innerHeight + 40; });
        parts.forEach(function (p) {
            p.vy += p.g; p.x += p.vx; p.y += p.vy; p.vx *= 0.99; p.rot += p.vr; p.life--;
            cx.save(); cx.globalAlpha = Math.min(1, p.life / 30);
            cx.translate(p.x, p.y); cx.rotate(p.rot);
            if (p.ch) { cx.font = p.s + 'px serif'; cx.textAlign = 'center'; cx.textBaseline = 'middle'; cx.fillText(p.ch, 0, 0); }
            else { cx.fillStyle = p.c; cx.fillRect(-p.s / 2, -p.s / 3, p.s, p.s * 0.6); }
            cx.restore();
        });
        if (parts.length) raf = requestAnimationFrame(loop);
        else { raf = 0; cx.clearRect(0, 0, innerWidth, innerHeight); }
    }
    var COLORS = ['#5b4bff', '#8a5bff', '#ec4899', '#f59e0b', '#10b981', '#0ea5e9'];
    function emit(n, x, y, o) {
        if (reduce) return; ensure(); o = o || {};
        for (var i = 0; i < n; i++) {
            var a = rnd(0, Math.PI * 2), sp = rnd(2, o.speed || 9);
            parts.push({
                x: x, y: y, vx: Math.cos(a) * sp, vy: Math.sin(a) * sp - (o.up || 4), g: o.g || 0.25,
                rot: rnd(0, 6), vr: rnd(-0.25, 0.25), s: o.ch ? rnd(14, 26) : rnd(6, 12),
                c: o.colors ? o.colors[(Math.random() * o.colors.length) | 0] : '#fff',
                ch: o.ch ? o.ch[(Math.random() * o.ch.length) | 0] : null, life: rnd(70, 130)
            });
        }
        if (!raf) raf = requestAnimationFrame(loop);
    }
    window.confetti = function (x, y) { emit(150, x == null ? innerWidth / 2 : x, y == null ? innerHeight / 3 : y, { colors: COLORS }); };
    window.burstHearts = function (x, y) { emit(18, x, y, { ch: ['♥', '💖', '💗'], speed: 6, up: 3, g: 0.18 }); };
    function rain() {
        if (reduce) return; ensure();
        var n = 0, t = setInterval(function () {
            for (var i = 0; i < 4; i++) parts.push({ x: rnd(0, innerWidth), y: -20, vx: rnd(-0.5, 0.5), vy: rnd(1, 3), g: 0.02,
                rot: 0, vr: rnd(-0.05, 0.05), s: rnd(20, 34), ch: '📚', c: '#fff', life: 420 });
            if (!raf) raf = requestAnimationFrame(loop);
            if (++n > 40) clearInterval(t);
        }, 120);
    }

    /* ---------- spotlight + 3D tilt ---------- */
    if (!reduce && !touch) {
        var tilted = null, pend = false, last;
        var clear = function () { if (tilted) { tilted.style.transform = ''; tilted.style.transition = ''; tilted = null; } };
        var move = function (e) {
            var el = e.target; if (!el.closest) return;
            var c = el.closest('.card,.book');
            if (c) { var r0 = c.getBoundingClientRect(); c.style.setProperty('--mx', (e.clientX - r0.left) + 'px'); c.style.setProperty('--my', (e.clientY - r0.top) + 'px'); }
            var t = el.closest('.book:not(.sk),.glass,.grid>.card');
            if (t !== tilted) clear();
            if (!t) return;
            var r = t.getBoundingClientRect(), px = (e.clientX - r.left) / r.width, py = (e.clientY - r.top) / r.height;
            t.style.setProperty('--gx', (px * 100) + '%'); t.style.setProperty('--gy', (py * 100) + '%');
            t.style.transition = 'transform .08s';
            t.style.transform = 'perspective(800px) rotateX(' + ((0.5 - py) * 10).toFixed(2) + 'deg) rotateY(' + ((px - 0.5) * 12).toFixed(2) + 'deg) translateY(-4px) scale(1.02)';
            tilted = t;
        };
        document.addEventListener('mousemove', function (e) {
            last = e; if (pend) return; pend = true;
            requestAnimationFrame(function () { pend = false; move(last); });
        }, { passive: true });
        document.addEventListener('mouseout', function (e) { if (!e.relatedTarget) clear(); });
        addEventListener('blur', clear);
    }

    /* ---------- click effects ---------- */
    document.addEventListener('click', function (e) {
        if (!reduce) {
            var b = e.target.closest('.btn,.ibtn,.sbtn,.pill');
            if (b) {
                var r = b.getBoundingClientRect(), d = Math.max(r.width, r.height), s = document.createElement('span');
                s.className = 'ripple';
                s.style.cssText = 'width:' + d + 'px;height:' + d + 'px;left:' + (e.clientX - r.left - d / 2) + 'px;top:' + (e.clientY - r.top - d / 2) + 'px';
                b.appendChild(s); setTimeout(function () { s.remove(); }, 650);
            }
        }
        var hb = e.target.closest('.heart');
        if (hb) setTimeout(function () {
            if (hb.classList.contains('on')) { var q = hb.getBoundingClientRect(); window.burstHearts(q.left + q.width / 2, q.top + q.height / 2); }
        }, 0);
        var mf = e.target.closest('#mfav');
        if (mf) setTimeout(function () {
            if (mf.textContent.charAt(0) === '♥') { var q2 = mf.getBoundingClientRect(); window.burstHearts(q2.left + q2.width / 2, q2.top); }
        }, 0);
        if (e.target.closest('#surprise')) { window.__surprise = true; setTimeout(function () { window.__surprise = false; }, 4000); }
    });
    var modal = $('#modal');
    if (modal) new MutationObserver(function () {
        if (!modal.hidden && window.__surprise) { window.__surprise = false; window.confetti(innerWidth / 2, innerHeight / 3); }
    }).observe(modal, { attributes: true, attributeFilter: ['hidden'] });

    /* ---------- page leave transition (inside the app shell only) ---------- */
    if (!reduce && $('.main')) {
        document.addEventListener('click', function (e) {
            if (e.defaultPrevented || e.button || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
            var a = e.target.closest('a[href]');
            if (!a || a.target || a.hasAttribute('download')) return;
            var u; try { u = new URL(a.href, location.href); } catch (x) { return; }
            if (u.origin !== location.origin) return;
            if (u.pathname === location.pathname && (u.hash || u.search === location.search)) return;
            if (/\/admin\/export/.test(u.pathname)) return;
            e.preventDefault(); document.body.classList.add('leave');
            setTimeout(function () { location.href = a.href; }, 170);
        });
        addEventListener('pageshow', function () { document.body.classList.remove('leave'); });
    }

    /* ---------- scroll progress + back to top ---------- */
    if ($('.main')) {
        var sp = document.createElement('div'); sp.id = 'sp'; document.body.appendChild(sp);
        var tt = document.createElement('button'); tt.id = 'totop'; tt.type = 'button'; tt.textContent = '↑';
        tt.setAttribute('aria-label', 'Back to top'); document.body.appendChild(tt);
        tt.onclick = function () { window.scrollTo({ top: 0, behavior: reduce ? 'auto' : 'smooth' }); };
        var sc = function () {
            var h = root.scrollHeight - innerHeight;
            sp.style.transform = 'scaleX(' + (h > 0 ? scrollY / h : 0) + ')';
            tt.classList.toggle('on', scrollY > 600);
        };
        addEventListener('scroll', sc, { passive: true }); sc();
    }

    /* ---------- theme switch with a circular reveal ---------- */
    var tb = $('#theme');
    if (tb && document.startViewTransition && !reduce) {
        tb.onclick = function (e) {
            var x = e.clientX, y = e.clientY;
            var rad = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y));
            var next = root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
            var t = document.startViewTransition(function () {
                root.setAttribute('data-theme', next);
                try { localStorage.setItem('theme', next); } catch (er) {}
            });
            t.ready.then(function () {
                root.animate({ clipPath: ['circle(0px at ' + x + 'px ' + y + 'px)', 'circle(' + rad + 'px at ' + x + 'px ' + y + 'px)'] },
                    { duration: 600, easing: 'ease-in-out', pseudoElement: '::view-transition-new(root)' });
            }).catch(function () {});
        };
    }

    /* ---------- typewriter ---------- */
    var tw = $('#tw');
    if (tw && tw.dataset.type) {
        var L = tw.dataset.type.split('|'), li = 0, ci = 0, del = false;
        if (reduce) tw.textContent = L[0];
        else (function step() {
            var s = L[li], d;
            tw.textContent = s.slice(0, Math.max(ci, 0));
            if (!del) { ci++; d = 55; if (ci > s.length) { del = true; d = 1400; } }
            else { ci--; d = 28; if (ci < 0) { del = false; li = (li + 1) % L.length; ci = 0; d = 300; } }
            setTimeout(step, d);
        })();
    }

    /* ---------- floating books behind the login / register cards ---------- */
    var au = $('.auth');
    if (au && !reduce) {
        var bc = document.createElement('canvas');
        bc.style.cssText = 'position:absolute;inset:0;width:100%;height:100%;z-index:0;pointer-events:none';
        au.insertBefore(bc, au.firstChild);
        var bx = bc.getContext('2d'), W = 0, H = 0, mx = 0, my = 0, items = [], EM = ['📖', '📚', '✨', '🔖', '📕', '📗', '📘'];
        var fit = function () {
            var d = window.devicePixelRatio || 1; W = au.clientWidth; H = au.clientHeight;
            bc.width = W * d; bc.height = H * d; bx.setTransform(d, 0, 0, d, 0, 0);
        };
        fit(); addEventListener('resize', fit);
        for (var i = 0; i < 26; i++) items.push({ x: rnd(0, W), y: rnd(0, H), vx: rnd(-0.25, 0.25), vy: rnd(-0.5, -0.12),
            s: rnd(16, 38), z: rnd(0.3, 1.3), r: rnd(0, 6), vr: rnd(-0.008, 0.008), ch: EM[i % EM.length] });
        addEventListener('mousemove', function (e) { mx = e.clientX - W / 2; my = e.clientY - H / 2; }, { passive: true });
        (function draw() {
            bx.clearRect(0, 0, W, H);
            items.forEach(function (p) {
                p.x += p.vx; p.y += p.vy; p.r += p.vr;
                if (p.y < -50) { p.y = H + 50; p.x = rnd(0, W); }
                if (p.x < -50) p.x = W + 50; if (p.x > W + 50) p.x = -50;
                bx.save(); bx.globalAlpha = 0.16 + p.z * 0.3;
                bx.translate(p.x + mx * p.z * 0.03, p.y + my * p.z * 0.03); bx.rotate(p.r);
                bx.font = (p.s * p.z) + 'px serif'; bx.textAlign = 'center'; bx.textBaseline = 'middle';
                bx.fillText(p.ch, 0, 0); bx.restore();
            });
            requestAnimationFrame(draw);
        })();
    }

    /* ---------- welcome confetti (once per session) + secret rain ---------- */
    if ($('.hero')) {
        var seen = false; try { seen = sessionStorage.getItem('welcomed'); } catch (er) {}
        if (!seen) { setTimeout(function () { window.confetti(innerWidth / 2, innerHeight / 4); }, 700); try { sessionStorage.setItem('welcomed', '1'); } catch (er) {} }
    }
    var K = ['ArrowUp', 'ArrowUp', 'ArrowDown', 'ArrowDown', 'ArrowLeft', 'ArrowRight', 'ArrowLeft', 'ArrowRight', 'b', 'a'], ki = 0;
    document.addEventListener('keydown', function (e) {
        var k = e.key.length === 1 ? e.key.toLowerCase() : e.key;
        ki = k === K[ki] ? ki + 1 : (k === K[0] ? 1 : 0);
        if (ki === K.length) { ki = 0; rain(); if (window.toast) window.toast('📚 You found the secret shelf!'); }
    });
})();