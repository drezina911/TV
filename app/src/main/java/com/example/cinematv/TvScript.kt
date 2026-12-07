package com.example.cinematv

/** JavaScript, який вставляється в кожну сторінку: підсвічена рамка фокуса, навігація стрілками, прибирання реклами. */
object TvScript {
    const val JS = """
(function(){
  if (window.__tvInit) { return; }
  window.__tvInit = true;
  var cur = null;

  var st = document.createElement('style');
  st.textContent =
    '::-webkit-scrollbar{display:none}' +
    '.tv-focus{outline:5px solid #ff9800 !important;outline-offset:3px !important;box-shadow:0 0 18px 4px rgba(255,152,0,.7) !important;}' +
    '.tv-hide{display:none !important}';
  document.head.appendChild(st);

  // блокуємо рекламні спливаючі вікна
  window.open = function(){ return null; };

  function visible(e){
    var r = e.getBoundingClientRect();
    if (r.width < 8 || r.height < 8) { return false; }
    var cs = getComputedStyle(e);
    return cs.visibility !== 'hidden' && cs.display !== 'none' && !e.disabled;
  }

  function cands(){
    var all = document.querySelectorAll('a[href],button,input:not([type=hidden]),select,textarea,[onclick],[tabindex]');
    var out = [], seen = {};
    for (var i = 0; i < all.length; i++) {
      var e = all[i];
      if (e.getAttribute('tabindex') === '-1') { continue; }
      if (!visible(e)) { continue; }
      var r = e.getBoundingClientRect();
      if (r.width > window.innerWidth * 0.9 && r.height > window.innerHeight * 0.9) { continue; }
      if (e.tagName === 'A' && e.href) {
        var k = seen[e.href];
        if (k !== undefined) {
          var o = out[k].getBoundingClientRect();
          if (o.width * o.height < r.width * r.height) { out[k] = e; }
          continue;
        }
        seen[e.href] = out.length;
      }
      out.push(e);
    }
    return out;
  }

  function setCur(e){
    if (cur) { cur.classList.remove('tv-focus'); }
    cur = e;
    if (!e) { return; }
    e.classList.add('tv-focus');
    var r = e.getBoundingClientRect();
    var needV = r.top < 90 || r.bottom > window.innerHeight - 40;
    try { e.scrollIntoView({block: needV ? 'center' : 'nearest', inline: 'nearest'}); } catch (x) {}
  }

  function firstInView(list){
    var best = null, bs = 1e9;
    for (var i = 0; i < list.length; i++) {
      var r = list[i].getBoundingClientRect();
      if (r.top < 0 || r.bottom > window.innerHeight) { continue; }
      var s = r.top * 3 + r.left;
      if (s < bs) { bs = s; best = list[i]; }
    }
    return best || list[0] || null;
  }

  window.__tvMove = function(dir){
    var list = cands();
    if (!cur || !document.body.contains(cur) || !visible(cur)) {
      setCur(firstInView(list));
      return;
    }
    var a = cur.getBoundingClientRect();
    var ax = a.left + a.width / 2, ay = a.top + a.height / 2;
    var best = null, bs = 1e9;
    for (var i = 0; i < list.length; i++) {
      var e = list[i];
      if (e === cur || cur.contains(e) || e.contains(cur)) { continue; }
      var r = e.getBoundingClientRect();
      var dx = r.left + r.width / 2 - ax, dy = r.top + r.height / 2 - ay, m, o;
      if (dir === 'right') { if (dx < 8) { continue; } m = dx; o = Math.abs(dy); }
      else if (dir === 'left') { if (dx > -8) { continue; } m = -dx; o = Math.abs(dy); }
      else if (dir === 'down') { if (dy < 8) { continue; } m = dy; o = Math.abs(dx); }
      else { if (dy > -8) { continue; } m = -dy; o = Math.abs(dx); }
      var s = m + o * 2.5;
      if (s < bs) { bs = s; best = e; }
    }
    if (best) { setCur(best); }
    else if (dir === 'down') { window.scrollBy(0, 400); }
    else if (dir === 'up') { window.scrollBy(0, -400); }
  };

  // координати центру виділеного елемента (для справжнього "дотику")
  window.__tvCenter = function(){
    if (!cur || !document.body.contains(cur) || !visible(cur)) { return null; }
    var r = cur.getBoundingClientRect();
    var x = Math.min(Math.max(r.left + r.width / 2, 4), window.innerWidth - 4);
    var y = Math.min(Math.max(r.top + r.height / 2, 4), window.innerHeight - 4);
    return Math.round(x) + ',' + Math.round(y) + ',' + window.innerWidth;
  };

  // прибираємо банер "Мобільний додаток" та подібні
  function hideBanners(){
    var all = document.querySelectorAll('div,section,a');
    for (var i = 0; i < all.length; i++) {
      var e = all[i];
      if (e.classList.contains('tv-hide')) { continue; }
      var t = e.textContent || '';
      if (t.length > 200 || !/HDrezka\s*App|Мобильное приложение/i.test(t)) { continue; }
      var top = e;
      while (top.parentElement && top.parentElement !== document.body) {
        var p = top.parentElement;
        var pt = p.textContent || '';
        if (p.getBoundingClientRect().height > 260 || pt.length > 400) { break; }
        top = p;
      }
      top.classList.add('tv-hide');
    }
  }
  hideBanners();
  var timer = null;
  new MutationObserver(function(){
    clearTimeout(timer);
    timer = setTimeout(hideBanners, 500);
  }).observe(document.body, {childList: true, subtree: true});
})();
"""
}
