// Diet History: one bar per day (kcal eaten), dashed plan line, per-bar hover tooltip.
(function () {
  var el = document.getElementById('diet-chart');
  var data = window.dietHistory;
  if (!el || !data || !data.days || !data.days.length) return;

  var NS = 'http://www.w3.org/2000/svg';
  var days = data.days, plan = data.planned || 0, n = days.length;
  var narrow = el.clientWidth < 600;
  var W = narrow ? 420 : 900, H = 280, m = { l: 46, r: narrow ? 12 : 64, t: 14, b: 28 };
  var max = plan;
  days.forEach(function (d) { if (d.kcal != null && d.kcal > max) max = d.kcal; });
  var step = max > 3000 ? 1000 : 500;
  var hi = Math.max(step, Math.ceil(max * 1.08 / step) * step);
  var slot = (W - m.l - m.r) / n;
  var bw = Math.max(2, Math.min(28, slot - 2));         // always leaves a >= 2px gap between bars
  function x(i) { return m.l + slot * i + (slot - bw) / 2; }
  function y(v) { return m.t + (hi - v) / hi * (H - m.t - m.b); }
  function node(name, attrs, parent) {
    var e = document.createElementNS(NS, name);
    for (var k in attrs) e.setAttribute(k, attrs[k]);
    (parent || svg).appendChild(e);
    return e;
  }
  var nf = new Intl.NumberFormat();
  var dfShort = new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'short', timeZone: 'UTC' });
  var dfLong = new Intl.DateTimeFormat(undefined, { weekday: 'short', day: 'numeric', month: 'short', timeZone: 'UTC' });
  function date(s) { return new Date(s + 'T00:00:00Z'); }

  var svg = document.createElementNS(NS, 'svg');
  svg.setAttribute('viewBox', '0 0 ' + W + ' ' + H);
  svg.setAttribute('role', 'img');
  svg.setAttribute('aria-label', 'Calories eaten per day; the day-by-day table below has the same numbers');
  el.appendChild(svg);

  // Recessive grid and y labels.
  for (var v = 0; v <= hi; v += step) {
    node('line', { x1: m.l, x2: W - m.r, y1: y(v), y2: y(v), class: 'grid' });
    node('text', { x: m.l - 8, y: y(v) + 4, class: 'axis', 'text-anchor': 'end' }).textContent = nf.format(v);
  }
  // X labels: a handful of dates.
  var ticks = Math.min(n, narrow ? 3 : 6);
  for (var t = 0; t < ticks; t++) {
    var i = ticks === 1 ? 0 : Math.round(t * (n - 1) / (ticks - 1));
    node('text', { x: x(i) + bw / 2, y: H - 8, class: 'axis',
      'text-anchor': t === 0 ? 'start' : t === ticks - 1 ? 'end' : 'middle' }).textContent = dfShort.format(date(days[i].date));
  }

  // Bars: rounded top, square at the baseline.
  var bars = [];
  days.forEach(function (d, i) {
    if (d.kcal == null || d.kcal <= 0) { bars.push(null); return; }
    var x0 = x(i), y0 = y(d.kcal), yb = y(0), r = Math.min(4, bw / 2, yb - y0);
    var path = 'M' + x0 + ',' + yb + 'V' + (y0 + r) + 'Q' + x0 + ',' + y0 + ' ' + (x0 + r) + ',' + y0 +
      'H' + (x0 + bw - r) + 'Q' + (x0 + bw) + ',' + y0 + ' ' + (x0 + bw) + ',' + (y0 + r) + 'V' + yb + 'Z';
    bars.push(node('path', { d: path, class: 'bar' }));
  });

  // Plan line, labelled at the right end.
  if (plan > 0) {
    node('line', { x1: m.l, x2: W - m.r, y1: y(plan), y2: y(plan), class: 'plan-line' });
    if (!narrow) {
      var pl = node('text', { x: W - m.r + 6, y: y(plan) + 4, class: 'end-label' });
      pl.textContent = 'Plan';
      node('text', { x: W - m.r + 6, y: y(plan) + 18, class: 'axis' }).textContent = nf.format(plan);
    }
  }

  // Hover: whole column is the hit target.
  var tip = document.createElement('div');
  tip.className = 'chart-tip';
  el.appendChild(tip);
  var hit = node('rect', { x: m.l, y: m.t, width: W - m.l - m.r, height: H - m.t - m.b, fill: 'transparent' });
  var current = -1;
  function show(i) {
    if (i === current) return;
    if (current >= 0 && bars[current]) bars[current].classList.remove('active');
    current = i;
    var d = days[i];
    if (bars[i]) bars[i].classList.add('active');
    var html = '<b>' + dfLong.format(date(d.date)) + '</b>';
    if (d.kcal == null) html += '<span>Nothing logged</span>';
    else {
      html += '<span><b>' + nf.format(d.kcal) + ' kcal</b>' + (plan ? ' · ' + Math.round(d.kcal * 100 / plan) + '% of plan' : '') + '</span>' +
        '<span>P ' + d.protein + ' g · C ' + d.carbs + ' g · F ' + d.fat + ' g</span>';
    }
    tip.innerHTML = html;
    var rect = svg.getBoundingClientRect(), scale = rect.width / W;
    var top = d.kcal == null ? y(plan || hi / 2) : y(d.kcal);
    tip.style.left = ((x(i) + bw / 2) * scale) + 'px';
    tip.style.top = (top * scale - 8) + 'px';
    tip.style.display = 'flex';
  }
  function hide() {
    if (current >= 0 && bars[current]) bars[current].classList.remove('active');
    current = -1;
    tip.style.display = 'none';
  }
  function at(evt) {
    var rect = svg.getBoundingClientRect();
    var px = (evt.clientX - rect.left) * W / rect.width;
    return Math.max(0, Math.min(n - 1, Math.floor((px - m.l) / slot)));
  }
  hit.addEventListener('pointermove', function (e) { show(at(e)); });
  hit.addEventListener('pointerdown', function (e) { show(at(e)); });
  hit.addEventListener('pointerleave', hide);
})();
