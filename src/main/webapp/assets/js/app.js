(function () {
    var $ = function (s, r) { return (r || document).querySelector(s); };
    var $$ = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };
    var root = document.documentElement;
    function h(s) {
        return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
            return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
        });
    }
    window.UL = { $: $, $$: $$, h: h };

    window.toast = function (m) {
        var t = $('#toast'); if (!t) return;
        t.textContent = m; t.classList.add('on');
        clearTimeout(t._t); t._t = setTimeout(function () { t.classList.remove('on'); }, 2200);
    };
    window.countUp = function (e, to) {
        var from = +e.textContent || 0, s = performance.now();
        (function step(n) {
            var p = Math.min((n - s) / 700, 1);
            e.textContent = Math.round(from + (to - from) * p);
            if (p < 1) requestAnimationFrame(step);
        })(s);
    };

    var tb = $('#theme');
    if (tb) tb.onclick = function () {
        var n = root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
        root.setAttribute('data-theme', n);
        try { localStorage.setItem('theme', n); } catch (e) {}
    };
    var m = $('#menu'); if (m) m.onclick = function () { $('#side').classList.toggle('open'); };
    var cb = $('#collapse');
    if (cb) cb.onclick = function () {
        root.classList.toggle('collapsed');
        try { localStorage.setItem('side', root.classList.contains('collapsed') ? '1' : '0'); } catch (e) {}
    };

    var ck = $('#clock');
    if (ck) {
        var tick = function () {
            var d = new Date();
            ck.textContent = d.toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'short' }) +
                ' · ' + d.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
        };
        tick(); setInterval(tick, 20000);
    }

    $$('[data-count]').forEach(function (e) { window.countUp(e, +e.dataset.count); });
    $$('[data-eye]').forEach(function (b) {
        b.onclick = function () { var i = document.getElementById(b.dataset.eye); i.type = i.type === 'password' ? 'text' : 'password'; };
    });
    var np = $('#np'), mt = $('#meter');
    if (np && mt) np.oninput = function () {
        var v = np.value, s = 0;
        if (v.length >= 8) s++;
        if (/[A-Z]/.test(v) && /[a-z]/.test(v)) s++;
        if (/\d/.test(v)) s++;
        if (/[^A-Za-z0-9]/.test(v)) s++;
        mt.style.width = (s * 25) + '%';
        mt.style.background = ['#ef4444', '#ef4444', '#f59e0b', '#10b981', '#10b981'][s];
    };

    /* ---------- command palette (Ctrl/⌘ + K) ---------- */
    var pal = $('#palette'), pq = $('#palq'), pr = $('#palres'), sel = 0, items = [], timer;
    if (pal) {
        var render = function () {
            pr.innerHTML = items.map(function (it, i) {
                return '<a class="pi' + (i === sel ? ' on' : '') + '" href="' + h(it.u) + '"><span>' + it.i + '</span><div><b>' +
                    h(it.t) + '</b>' + (it.s ? '<small>' + h(it.s) + '</small>' : '') + '</div></a>';
            }).join('') || '<div class="muted" style="padding:18px">No results</div>';
        };
        var update = function () {
            var q = pq.value.trim(), ql = q.toLowerCase();
            items = (window.NAV || []).filter(function (n) { return !ql || n.t.toLowerCase().indexOf(ql) > -1; });
            sel = 0; render(); clearTimeout(timer);
            if (q.length >= 2) timer = setTimeout(function () {
                fetch(window.CTX + '/api/suggest?q=' + encodeURIComponent(q), { credentials: 'same-origin' })
                    .then(function (r) { return r.json(); })
                    .then(function (d) {
                        if (pq.value.trim() !== q) return;
                        items = items.concat(d.items.map(function (b) {
                            return { i: '📖', t: b.title, s: b.author, u: window.CTX + '/catalog?q=' + encodeURIComponent(b.title) };
                        }));
                        render();
                    }).catch(function () {});
            }, 160);
        };
        var open = function () { pal.hidden = false; pq.value = ''; update(); pq.focus(); };
        var close = function () { pal.hidden = true; };
        pq.oninput = update;
        pal.onclick = function (e) { if (e.target === pal) close(); };
        var pb = $('#pal'); if (pb) pb.onclick = open;
        document.addEventListener('keydown', function (e) {
            if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') { e.preventDefault(); pal.hidden ? open() : close(); return; }
            if (pal.hidden) return;
            if (e.key === 'Escape') close();
            else if (e.key === 'ArrowDown') { e.preventDefault(); sel = Math.min(sel + 1, items.length - 1); render(); }
            else if (e.key === 'ArrowUp') { e.preventDefault(); sel = Math.max(sel - 1, 0); render(); }
            else if (e.key === 'Enter' && items[sel]) { e.preventDefault(); location.href = items[sel].u; }
        });
    }
})();