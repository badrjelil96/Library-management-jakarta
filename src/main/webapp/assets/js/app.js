(function(){
    var r=document.documentElement,t=localStorage.getItem('theme');
    if(t)r.setAttribute('data-theme',t);
    var tb=document.getElementById('theme');
    if(tb)tb.onclick=function(){var n=r.getAttribute('data-theme')==='dark'?'light':'dark';r.setAttribute('data-theme',n);localStorage.setItem('theme',n)};
    var m=document.getElementById('menu');
    if(m)m.onclick=function(){document.querySelector('.side').classList.toggle('open')};
    document.querySelectorAll('[data-count]').forEach(function(e){var to=+e.dataset.count,s=performance.now();(function f(n){var p=Math.min((n-s)/900,1);e.textContent=Math.round(to*p);if(p<1)requestAnimationFrame(f)})(s)});
    document.querySelectorAll('[data-eye]').forEach(function(b){b.onclick=function(){var i=document.getElementById(b.dataset.eye);i.type=i.type==='password'?'text':'password'}});
    var np=document.getElementById('np'),mt=document.getElementById('meter');
    if(np&&mt)np.oninput=function(){var v=np.value,s=0;if(v.length>=8)s++;if(/[A-Z]/.test(v)&&/[a-z]/.test(v))s++;if(/\d/.test(v))s++;if(/[^A-Za-z0-9]/.test(v))s++;mt.style.width=(s*25)+'%';mt.style.background=['#ef4444','#ef4444','#f59e0b','#10b981','#10b981'][s]};
})();