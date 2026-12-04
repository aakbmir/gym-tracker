// Body-weight trend: daily weigh-ins (dots), 7-day average (line), target band; crosshair tooltip.
(function () {
  var el = document.getElementById('weight-chart');
  var data = window.weightData;
  if (!el || !data || !data.points || data.points.length < 2) return;

  var NS = 'http://www.w3.org/2000/svg';
  var pts = data.points.map(function (p) {
    return { t: Date.parse(p.date + 'T00:00:00Z'), date: p.date, w: p.weight, a: p.avg };
  });
  var DAY = 86400000, WEEK = 7 * DAY;
  var t0 = pts[0].t, t1 = pts[pts.length - 1].t;
  if (t1 - t0 < 6 * DAY) t1 = t0 + 6 * DAY;
  // Target band starts at the first week's average, anchored at the end of week 1.
  var bandStart = Math.min(t0 + 6 * DAY, pts[pts.length - 1].t);
  var base = data.start;
  function band(t, rate) { return base + rate * Math.max(0, t - bandStart) / WEEK; }

  var vals = [];
  pts.forEach(function (p) { vals.push(p.w, p.a); });
  vals.push(band(t1, data.rateHigh), base);
  var lo = Math.floor((Math.min.apply(null, vals) - 0.3) * 2) / 2;
  var hi = Math.ceil((Math.max.apply(null, vals) + 0.3) * 2) / 2;

  var narrow = el.clientWidth < 600;
  var W = narrow ? 420 : 900, H = narrow ? 300 : 300, m = { l: 40, r: 12, t: 12, b: 28 };
  function x(t) { return m.l + (t - t0) / (t1 - t0) * (W - m.l - m.r); }
  function y(v) { return m.t + (hi - v) / (hi - lo) * (H - m.t - m.b); }
  function node(name, attrs, parent) {
    var n = document.createElementNS(NS, name);
    for (var k in attrs) n.setAttribute(k, attrs[k]);
    (parent || svg).appendChild(n);
    return n;
  }

  var svg = document.createElementNS(NS, 'svg');
  svg.setAttribute('viewBox', '0 0 ' + W + ' ' + H);
  svg.setAttribute('role', 'img');
  svg.setAttribute('aria-label', 'Body weight trend chart; the weigh-ins table below has the same data');
  el.appendChild(svg);

  // Recessive grid + y labels (every 0.5 kg, thinned to <= 7 lines).
  var step = 0.5;
  while ((hi - lo) / step > 7) step *= 2;
  for (var v = lo; v <= hi + 1e-9; v += step) {
    node('line', { x1: m.l, x2: W - m.r, y1: y(v), y2: y(v), class: 'grid' });
    var tl = node('text', { x: m.l - 8, y: y(v) + 4, class: 'axis', 'text-anchor': 'end' });
    tl.textContent = (Math.round(v * 10) / 10).toString();
  }
  // X labels: ~5 dates.
  var fmt = new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'short', timeZone: 'UTC' });
  var ticks = narrow ? 3 : 5;
  for (var i = 0; i < ticks; i++) {
    var tt = t0 + (t1 - t0) * i / (ticks - 1);
    var xl = node('text', { x: x(tt), y: H - 8, class: 'axis',
      'text-anchor': i === 0 ? 'start' : i === ticks - 1 ? 'end' : 'middle' });
    xl.textContent = fmt.format(new Date(tt));
  }

  // Target band.
  node('polygon', { class: 'band', points: [
    [x(bandStart), y(band(bandStart, data.rateLow))], [x(t1), y(band(t1, data.rateLow))],
    [x(t1), y(band(t1, data.rateHigh))], [x(bandStart), y(band(bandStart, data.rateHigh))]
  ].map(function (p) { return p.join(','); }).join(' ') });

  // Daily dots, then the average line on top.
  pts.forEach(function (p) { node('circle', { cx: x(p.t), cy: y(p.w), r: 4, class: 'dot' }); });
  node('path', { class: 'avg', d: pts.map(function (p, i) {
    return (i ? 'L' : 'M') + x(p.t).toFixed(1) + ',' + y(p.a).toFixed(1);
  }).join('') });
  var last = pts[pts.length - 1];
  node('circle', { cx: x(last.t), cy: y(last.a), r: 5, class: 'avg-end' });
  var endLabel = node('text', { x: x(last.t) - 8, y: y(last.a) - 10, class: 'end-label', 'text-anchor': 'end' });
  endLabel.textContent = last.a.toFixed(1) + ' kg avg';

  // Crosshair + tooltip.
  var cross = node('line', { y1: m.t, y2: H - m.b, class: 'cross', visibility: 'hidden' });
  var hl = node('circle', { r: 6, class: 'hl', visibility: 'hidden' });
  var tip = document.createElement('div');
  tip.className = 'chart-tip';
  el.appendChild(tip);
  var hit = node('rect', { x: m.l, y: 0, width: W - m.l - m.r, height: H, fill: 'transparent' });
  var dfmt = new Intl.DateTimeFormat(undefined, { weekday: 'short', day: 'numeric', month: 'short', timeZone: 'UTC' });

  function show(evt) {
    var r = svg.getBoundingClientRect();
    var px = (evt.clientX - r.left) / r.width * W;
    var best = pts[0];
    pts.forEach(function (p) { if (Math.abs(x(p.t) - px) < Math.abs(x(best.t) - px)) best = p; });
    var cx = x(best.t);
    cross.setAttribute('x1', cx); cross.setAttribute('x2', cx); cross.setAttribute('visibility', 'visible');
    hl.setAttribute('cx', cx); hl.setAttribute('cy', y(best.w)); hl.setAttribute('visibility', 'visible');
    tip.innerHTML = '<b>' + dfmt.format(new Date(best.t)) + '</b><span>Weigh-in <b>' + best.w + ' kg</b></span>' +
      '<span>7-day avg <b>' + best.a.toFixed(2) + ' kg</b></span>';
    tip.style.display = 'flex';
    var left = cx / W * r.width;
    tip.style.left = Math.min(Math.max(left, 70), r.width - 70) + 'px';
    tip.style.top = (y(best.w) / H * r.height - 12) + 'px';
  }
  function hide() {
    cross.setAttribute('visibility', 'hidden'); hl.setAttribute('visibility', 'hidden'); tip.style.display = 'none';
  }
  hit.addEventListener('mousemove', show);
  hit.addEventListener('touchstart', function (e) { show(e.touches[0]); }, { passive: true });
  hit.addEventListener('mouseleave', hide);
})();
