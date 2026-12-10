(function () {
    var U = window.UL, $ = U.$, h = U.h, CTX = window.CTX;
    var dot = $('#livedot'), upd = $('#upd'), last = Date.now();
    var quotes = [
        'A reader lives a thousand lives before he dies.',
        'Today a reader, tomorrow a leader.',
        'Books are a uniquely portable magic.',
        'The more you read, the more places you’ll go.',
        'Knowledge is the only treasure that grows when shared.',
        'Reading is to the mind what exercise is to the body.'
    ], qi = 0, qe = $('#quote');
    if (qe) { qe.textContent = '“' + quotes[0] + '”';
        setInterval(function () { qe.style.opacity = 0; setTimeout(function () { qi = (qi + 1) % quotes.length; qe.textContent = '“' + quotes[qi] + '”'; qe.style.opacity = 1; }, 400); }, 12000); }

    function num(id, v) { var e = document.getElementById(id); if (e && +e.textContent !== v) window.countUp(e, v); }
    function bars(list) {
        var max = 1; list.forEach(function (c) { max = Math.max(max, c.n); });
        return list.map(function (c) {
            return '<div class="hbar"><span>' + h(c.name) + '</span><div class="bar" style="margin:0"><i style="width:' + (c.n * 100 / max) + '%"></i></div><b>' + c.n + '</b></div>';
        }).join('');
    }
    function link(t) { return CTX + '/catalog?q=' + encodeURIComponent(t); }
    var sig = '';
    function paint(d) {
        num('s-users', d.users); num('s-titles', d.titles); num('s-copies', d.copies); num('s-borrowed', d.borrowed);
        var g = $('#gauge'); if (g) g.style.setProperty('--p', d.pct);
        $('#pct').textContent = d.pct + '%';
        var s = JSON.stringify([d.cats, d.hot, d.fresh]);
        if (s === sig) return;
        sig = s;
        $('#cats').innerHTML = bars(d.cats);
        $('#hot').innerHTML = d.hot.length ? d.hot.map(function (b, i) {
            return '<div class="rowi"><span class="rank">' + (i + 1) + '</span><div style="flex:1"><a href="' + link(b.title) + '"><b>' + h(b.title) + '</b></a><div class="muted">' + h(b.author) + '</div></div><span class="tag">' + b.out + ' out</span></div>';
        }).join('') : '<p class="muted">No active loans yet.</p>';
        $('#fresh').innerHTML = d.fresh.map(function (b) {
            var hue = 0; for (var i = 0; i < b.title.length; i++) hue = (hue * 31 + b.title.charCodeAt(i)) % 360;
            return '<div class="rowi"><span class="dot" style="--h:' + hue + '"></span><div style="flex:1"><a href="' + link(b.title) + '"><b>' + h(b.title) + '</b></a><div class="muted">' + h(b.author) + '</div></div><span class="tag">' + h(b.cat) + '</span></div>';
        }).join('');
    }
    function paint(d) {
        num('s-users', d.users); num('s-titles', d.titles); num('s-copies', d.copies); num('s-borrowed', d.borrowed);
        var g = $('#gauge'); if (g) g.style.setProperty('--p', d.pct);
        $('#pct').textContent = d.pct + '%';
        $('#cats').innerHTML = bars(d.cats);
        $('#hot').innerHTML = d.hot.length ? d.hot.map(function (b, i) {
            return '<div class="rowi"><span class="rank">' + (i + 1) + '</span><div style="flex:1"><a href="' + link(b.title) + '"><b>' + h(b.title) + '</b></a><div class="muted">' + h(b.author) + '</div></div><span class="tag">' + b.out + ' out</span></div>';
        }).join('') : '<p class="muted">No active loans yet.</p>';
        $('#fresh').innerHTML = d.fresh.map(function (b) {
            var hue = 0; for (var i = 0; i < b.title.length; i++) hue = (hue * 31 + b.title.charCodeAt(i)) % 360;
            return '<div class="rowi"><span class="dot" style="--h:' + hue + '"></span><div style="flex:1"><a href="' + link(b.title) + '"><b>' + h(b.title) + '</b></a><div class="muted">' + h(b.author) + '</div></div><span class="tag">' + h(b.cat) + '</span></div>';
        }).join('');
    }
    function tick() {
        if (document.hidden) return;
        fetch(CTX + '/api/stats', { credentials: 'same-origin', headers: { Accept: 'application/json' } })
            .then(function (r) { if (r.redirected || !r.ok) throw 0; return r.json(); })
            .then(function (d) { paint(d); last = Date.now(); dot.classList.add('on'); })
            .catch(function () { dot.classList.remove('on'); });
    }
    setInterval(function () {
        var s = Math.round((Date.now() - last) / 1000);
        upd.textContent = s < 3 ? 'just now' : s + 's ago';
    }, 1000);
    document.addEventListener('visibilitychange', function () { if (!document.hidden) tick(); });
    tick(); setInterval(tick, 8000);
})();