(function () {
    var U = window.UL, $ = U.$, $$ = U.$$, h = U.h, CTX = window.CTX;
    var S = { q: '', cat: '', sort: 'title', only: false, page: 0, more: true, busy: false, seq: 0, at: Date.now() };
    var shelf = $('#shelf'), cache = {}, favs = [], cur = null;
    try { favs = JSON.parse(localStorage.getItem('favs') || '[]'); } catch (e) {}
    var params = new URLSearchParams(location.search);
    S.q = params.get('q') || ''; S.cat = params.get('cat') || '';
    $('#q').value = S.q;
    try { if (localStorage.getItem('view') === 'list') { shelf.classList.add('list'); $('#view').textContent = '☰'; } } catch (e) {}

    function saveFavs() { try { localStorage.setItem('favs', JSON.stringify(favs)); } catch (e) {} }
    function isFav(id) { return favs.indexOf(id) > -1; }
    function hash(s) { var x = 0; for (var i = 0; i < s.length; i++) x = (x * 31 + s.charCodeAt(i)) | 0; return Math.abs(x); }
    function fetchJson(u) {
        return fetch(u, { credentials: 'same-origin', headers: { Accept: 'application/json' } }).then(function (r) {
            if (r.redirected) { location.reload(); throw 0; }
            if (!r.ok) throw new Error(r.status);
            return r.json();
        });
    }
    function img(b) {
        return /^\d{10,13}$/.test(b.isbn)
            ? '<img loading="lazy" alt="" src="https://covers.openlibrary.org/b/isbn/' + b.isbn +
            '-M.jpg?default=false" onload="if(this.naturalWidth<20)this.remove();else this.classList.add(\'ok\')" onerror="this.remove()">' : '';
    }
    function stock(b) {
        if (b.avail < 1) return ['no', 'Unavailable'];
        if (b.avail <= 2) return ['low', 'Only ' + b.avail + ' left'];
        return ['yes', b.avail + ' available'];
    }
    function card(b) {
        var st = stock(b);
        return '<article class="book" data-id="' + b.id + '"><button class="heart" type="button" aria-label="Favorite">♡</button>' +
            '<div class="cover" style="--h:' + (hash(b.title) % 360) + '"><span class="ct">' + h(b.title) + '</span><span class="ca">' + h(b.author) + '</span>' + img(b) + '</div>' +
            '<div class="info"><h4>' + h(b.title) + '</h4><div class="muted">' + h(b.author) + '</div>' +
            '<div class="meta"><span class="tag">' + h(b.cat) + '</span><span class="st ' + st[0] + '">' + st[1] + '</span></div></div></article>';
    }
    function skeletons(n) {
        var s = ''; for (var i = 0; i < n; i++) s += '<article class="book sk"><div class="cover"></div><div class="l"></div><div class="l" style="width:60%"></div></article>';
        return s;
    }
    function hearts() {
        $$('.book', shelf).forEach(function (b) {
            var on = isFav(+b.dataset.id), hb = $('.heart', b);
            hb.textContent = on ? '♥' : '♡'; hb.classList.toggle('on', on);
        });
        var f = $('#favn'); if (f) f.textContent = favs.length;
    }
    function pills(cats) {
        var sum = cats.reduce(function (a, c) { return a + c.n; }, 0);
        var html = '<button class="pill' + (!S.cat ? ' on' : '') + '" data-c="">All <small>' + sum + '</small></button>' +
            '<button class="pill' + (S.cat === '__fav' ? ' on' : '') + '" data-c="__fav">♥ Favorites <small id="favn">' + favs.length + '</small></button>';
        cats.forEach(function (c) {
            html += '<button class="pill' + (S.cat === c.name ? ' on' : '') + '" data-c="' + h(c.name) + '">' + h(c.name) + ' <small>' + c.n + '</small></button>';
        });
        $('#pills').innerHTML = html;
    }
    function url(page, size) {
        var u = CTX + '/api/books?q=' + encodeURIComponent(S.q) + '&sort=' + S.sort + '&only=' + (S.only ? 1 : 0) +
            '&page=' + page + '&size=' + (size || 24);
        return S.cat === '__fav' ? u + '&ids=' + favs.join(',') : u + '&cat=' + encodeURIComponent(S.cat);
    }
    function sync() {
        var p = new URLSearchParams();
        if (S.q) p.set('q', S.q); if (S.cat) p.set('cat', S.cat);
        history.replaceState(null, '', location.pathname + (p.toString() ? '?' + p : ''));
    }
    function fill() {
        var s = $('#sentinel').getBoundingClientRect();
        if (S.more && !S.busy && s.top < window.innerHeight + 400) load(false);
    }
    function load(reset) {
        if (!reset && (S.busy || !S.more)) return;
        var seq = ++S.seq; S.busy = true; S.at = Date.now();
        if (reset) { S.page = 0; S.more = true; shelf.innerHTML = skeletons(8); $('#empty').hidden = true; $('#end').textContent = ''; }
        fetchJson(url(S.page)).then(function (d) {
            if (seq !== S.seq) return;
            if (reset) shelf.innerHTML = '';
            d.items.forEach(function (b) { cache[b.id] = b; shelf.insertAdjacentHTML('beforeend', card(b)); });
            S.more = d.hasMore; S.page++;
            pills(d.cats); hearts();
            $('#count').textContent = d.total + (d.total === 1 ? ' book' : ' books') +
                (S.q ? ' for “' + S.q + '”' : '') + (S.cat && S.cat !== '__fav' ? ' in ' + S.cat : '') + (S.cat === '__fav' ? ' in your favorites' : '');
            $('#empty').hidden = d.total > 0;
            $('#end').textContent = (!d.hasMore && d.total > 24) ? '— You reached the end —' : '';
        }).catch(function () {
            if (seq === S.seq) { shelf.innerHTML = ''; $('#count').textContent = 'Could not load books. Check your connection.'; }
        }).then(function () {
            if (seq === S.seq) { S.busy = false; fill(); }
        });
    }
    function reset() { sync(); load(true); }

    var deb; $('#q').oninput = function () { clearTimeout(deb); deb = setTimeout(function () { S.q = $('#q').value.trim(); reset(); }, 250); };
    $('#sort').onchange = function () { S.sort = this.value; reset(); };
    $('#only').onchange = function () { S.only = this.checked; reset(); };
    $('#clear').onclick = function () { S.q = ''; S.cat = ''; S.only = false; $('#q').value = ''; $('#only').checked = false; reset(); };
    $('#pills').addEventListener('click', function (e) {
        var p = e.target.closest('.pill'); if (!p) return;
        S.cat = p.dataset.c; reset();
    });
    $('#view').onclick = function () {
        shelf.classList.toggle('list');
        var l = shelf.classList.contains('list'); this.textContent = l ? '☰' : '▦';
        try { localStorage.setItem('view', l ? 'list' : 'grid'); } catch (e) {}
    };
    if ('IntersectionObserver' in window) new IntersectionObserver(function (en) { if (en[0].isIntersecting) load(false); }, { rootMargin: '400px' }).observe($('#sentinel'));
    window.addEventListener('scroll', fill, { passive: true });

    function toggleFav(id) {
        var i = favs.indexOf(id);
        if (i > -1) { favs.splice(i, 1); toast('Removed from favorites'); } else { favs.push(id); toast('Added to favorites ♥'); }
        saveFavs(); hearts();
        if (S.cat === '__fav' && i > -1) { var c = $('.book[data-id="' + id + '"]', shelf); if (c) c.remove(); }
    }
    function openBook(id) {
        var b = cache[id]; if (!b) return; cur = b;
        var c = $('.book[data-id="' + id + '"] .cover', shelf), box = $('#mcover'), st = stock(b);
        box.innerHTML = c ? c.outerHTML : '<div class="cover" style="--h:' + (hash(b.title) % 360) + '"><span class="ct">' + h(b.title) + '</span><span class="ca">' + h(b.author) + '</span>' + img(b) + '</div>';
        $('#mt').textContent = b.title; $('#ma').textContent = 'by ' + b.author; $('#mc').textContent = b.cat;
        $('#mi').textContent = b.isbn; $('#mn').textContent = b.avail + ' of ' + b.total + ' available';
        $('#mb').style.width = (b.total > 0 ? b.avail * 100 / b.total : 0) + '%';
        $('#ms').textContent = b.avail > 0 ? (st[0] === 'low' ? 'Hurry: almost gone.' : 'Available now: you can borrow this book.') : 'All copies are borrowed at the moment.';
        // The button goes to this book: staff manage it; members borrow it, or reserve it when no copy is free
        // (the reserve form is on the book's page).
        var act = $('#mborrow');
        if (window.STAFF) { act.textContent = '⚙ Manage this book'; act.href = CTX + '/books?action=view&id=' + b.id; }
        else if (b.avail > 0) { act.textContent = '📥 Borrow'; act.href = CTX + '/loans/borrow?bookId=' + b.id; }
        else { act.textContent = '📌 Reserve'; act.href = CTX + '/books?action=view&id=' + b.id; }
        $('#mfav').textContent = isFav(b.id) ? '♥ In favorites' : '♡ Favorite';
        $('#sim').innerHTML = ''; $('#simt').textContent = '';
        $('#modal').hidden = false;
        fetchJson(CTX + '/api/books?cat=' + encodeURIComponent(b.cat) + '&size=6&sort=new').then(function (d) {
            if (!cur || cur.id !== b.id) return;
            var list = d.items.filter(function (x) { return x.id !== b.id; }).slice(0, 4);
            if (!list.length) return;
            $('#simt').textContent = 'More in ' + b.cat;
            $('#sim').innerHTML = list.map(function (x) { cache[x.id] = x; return '<button class="simb" type="button" data-id="' + x.id + '">' + h(x.title) + '</button>'; }).join('');
        }).catch(function () {});
    }
    function closeModal() { $('#modal').hidden = true; cur = null; }
    shelf.addEventListener('click', function (e) {
        var b = e.target.closest('.book'); if (!b || b.classList.contains('sk')) return;
        if (e.target.classList.contains('heart')) { e.stopPropagation(); toggleFav(+b.dataset.id); return; }
        openBook(+b.dataset.id);
    });
    $('#sim').addEventListener('click', function (e) { var s = e.target.closest('.simb'); if (s) openBook(+s.dataset.id); });
    $('#mx').onclick = closeModal;
    $('#modal').onclick = function (e) { if (e.target.id === 'modal') closeModal(); };
    $('#mfav').onclick = function () { if (!cur) return; toggleFav(cur.id); this.textContent = isFav(cur.id) ? '♥ In favorites' : '♡ Favorite'; };
    $('#surprise').onclick = function () {
        fetchJson(CTX + '/api/books?only=1&size=1&page=0').then(function (d) {
            if (!d.total) { toast('No books available right now'); return; }
            return fetchJson(CTX + '/api/books?only=1&size=1&page=' + Math.floor(Math.random() * d.total)).then(function (r) {
                if (r.items[0]) { cache[r.items[0].id] = r.items[0]; openBook(r.items[0].id); }
            });
        }).catch(function () {});
    };
    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape') closeModal();
        if (e.key === '/' && !/INPUT|TEXTAREA|SELECT/.test(document.activeElement.tagName)) { e.preventDefault(); $('#q').focus(); }
    });
    document.addEventListener('visibilitychange', function () {
        if (!document.hidden && Date.now() - S.at > 30000 && window.scrollY < 200) load(true);
    });
    load(true);
})();