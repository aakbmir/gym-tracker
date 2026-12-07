// Small progressive enhancements; every page works with plain forms too.
(function () {
  // Spring Security's CSRF token, present only when the login is switched on.
  var csrfToken = document.querySelector('meta[name="_csrf"]');
  var csrfParam = document.querySelector('meta[name="_csrf_param"]');
  function withCsrf(body) {
    if (csrfToken && csrfParam) body.append(csrfParam.content, csrfToken.content);
    return body;
  }

  // Show/hide inline edit rows.
  document.addEventListener('click', function (e) {
    var toggle = e.target.closest('[data-toggle]');
    if (toggle) {
      var row = document.getElementById(toggle.dataset.toggle);
      if (row) {
        row.classList.toggle('hidden');
        var first = row.querySelector('input:not([type=hidden])');
        if (first && !row.classList.contains('hidden')) first.focus();
      }
    }

    var showAll = e.target.closest('[data-show-all]');
    if (showAll) {
      document.getElementById(showAll.dataset.showAll).classList.remove('collapsed');
      showAll.remove();
    }

    // Workout log: add / remove set rows.
    if (e.target.closest('[data-add-set]')) {
      var sets = document.getElementById('sets');
      var rows = sets.querySelectorAll('.set-row');
      var last = rows[rows.length - 1];
      var clone = last.cloneNode(true); // keeps last set's numbers as a starting point
      sets.appendChild(clone);
      renumber();
      clone.querySelector('input').focus();
    }
    var remove = e.target.closest('[data-remove-set]');
    if (remove) {
      var all = document.querySelectorAll('#sets .set-row');
      if (all.length > 1) {
        remove.closest('.set-row').remove();
      } else {
        all[0].querySelectorAll('input').forEach(function (i) { i.value = ''; });
      }
      renumber();
    }
  });

  function renumber() {
    document.querySelectorAll('#sets .set-no').forEach(function (el, i) { el.textContent = i + 1; });
  }

  // Confirmation before destructive forms.
  document.addEventListener('submit', function (e) {
    var msg = e.target.dataset.confirm;
    if (msg && !window.confirm(msg)) e.preventDefault();
  });

  // Date pickers that navigate (?date=...).
  document.querySelectorAll('[data-date-nav]').forEach(function (input) {
    input.addEventListener('change', function () {
      if (!input.value) return;
      var url = new URL(window.location.href);
      url.searchParams.set('date', input.value);
      window.location.href = url.toString();
    });
  });

  // Diet Today meals: eaten / planned calories, protein, carbs and fat on each meal (ticked foods + foods added
  // today); the meal you just changed opens again after the reload.
  var mealTotals = function (meal) {
    var nums = meal.querySelector('[data-meal-nums]');
    if (!nums) return;
    var eaten = { kcal: 0, p: 0, c: 0, f: 0 }, plan = { kcal: 0, p: 0, c: 0, f: 0 };
    var add = function (totals, el, prefix) {
      Object.keys(totals).forEach(function (k) { totals[k] += parseFloat(el.getAttribute(prefix + k)) || 0; });
    };
    meal.querySelectorAll('.diet-check').forEach(function (b) {
      add(plan, b, 'data-plan-');
      if (b.checked) add(eaten, b, 'data-');
    });
    meal.querySelectorAll('[data-extra]').forEach(function (e) { add(eaten, e, 'data-'); });
    Object.keys(eaten).forEach(function (k) {
      nums.querySelector('[data-eaten="' + k + '"]').textContent = Math.round(eaten[k]);
      nums.querySelector('[data-plan="' + k + '"]').textContent = '/ ' + Math.round(plan[k]) + (k === 'kcal' ? ' kcal' : ' g');
    });
  };
  document.querySelectorAll('details.meal').forEach(function (meal) {
    mealTotals(meal);
    meal.querySelectorAll('.diet-check').forEach(function (b) { b.addEventListener('change', function () { mealTotals(meal); }); });
    meal.querySelectorAll('form').forEach(function (f) {
      f.addEventListener('submit', function () { try { sessionStorage.setItem('openMeal', meal.id); } catch (e) {} });
    });
  });
  try {
    var reopen = sessionStorage.getItem('openMeal');
    if (reopen) { sessionStorage.removeItem('openMeal'); var m = document.getElementById(reopen); if (m) m.open = true; }
  } catch (e) {}

  // "Last 3 times": a body-part button shows its panel (one at a time); tapping it again hides it.
  document.querySelectorAll('.recent-tab').forEach(function (tab) {
    tab.addEventListener('click', function () {
      var box = tab.closest('.recent'), open = tab.getAttribute('aria-expanded') !== 'true';
      box.querySelectorAll('.recent-tab').forEach(function (t) { t.setAttribute('aria-expanded', 'false'); });
      box.querySelectorAll('.recent-panel').forEach(function (p) { p.classList.add('hidden'); });
      if (open) {
        tab.setAttribute('aria-expanded', 'true');
        document.getElementById('recent-' + tab.dataset.recent).classList.remove('hidden');
      }
    });
  });

  // Diet tick boxes: save instantly and update totals.
  var summary = document.getElementById('diet-summary');
  document.querySelectorAll('.diet-check').forEach(function (box) {
    box.addEventListener('change', function () {
      var label = box.closest('.food');
      label.classList.toggle('taken', box.checked);
      var body = new URLSearchParams({ date: summary.dataset.date, itemId: box.value, taken: box.checked });
      if (box.dataset.component !== undefined) body.append('component', box.dataset.component);
      fetch('/diet/today/tick', { method: 'POST', body: withCsrf(body) })
        .then(function (r) { if (!r.ok) throw new Error(r.status); return r.json(); })
        .then(function (d) {
          document.getElementById('kcal').textContent = d.consumedCalories;
          document.getElementById('protein').textContent = d.consumedProtein;
          document.getElementById('carbs').textContent = d.consumedCarbs;
          document.getElementById('fat').textContent = d.consumedFat;
          document.getElementById('kcal-bar').style.width = d.percent + '%';
        })
        .catch(function () {
          box.checked = !box.checked;
          label.classList.toggle('taken', box.checked);
          alert('Could not save — is the app still running?');
        });
    });
  });

  // Leg-day checklist tick boxes.
  var legday = document.getElementById('legday');
  document.querySelectorAll('.ld-check').forEach(function (box) {
    box.addEventListener('change', function () {
      var label = box.closest('.food');
      label.classList.toggle('taken', box.checked);
      var body = new URLSearchParams({ date: legday.dataset.date, itemId: box.value, done: box.checked });
      fetch('/legday/toggle', { method: 'POST', body: withCsrf(body) })
        .then(function (r) { if (!r.ok) throw new Error(r.status); return r.json(); })
        .then(function (d) {
          document.getElementById('ld-done').textContent = d.done;
          document.getElementById('ld-bar').style.width = (d.total ? Math.round(d.done * 100 / d.total) : 0) + '%';
        })
        .catch(function () {
          box.checked = !box.checked;
          label.classList.toggle('taken', box.checked);
          alert('Could not save — is the app still running?');
        });
    });
  });
  // Track Workout: tick the exercises you'll do today, then "Start workout".
  var chooseForm = document.getElementById('choose-form');
  if (chooseForm) {
    var boxes = chooseForm.querySelectorAll('.choose-check');
    var countEl = document.getElementById('chosen-count');
    var startBtn = document.getElementById('start-btn');
    var refresh = function () {
      var n = 0;
      boxes.forEach(function (b) {
        b.closest('.exercise-card').classList.toggle('chosen', b.checked);
        if (b.checked) n++;
      });
      countEl.textContent = n;
      startBtn.textContent = n ? 'Start workout with ' + n + ' →' : 'Start workout →';
    };
    boxes.forEach(function (b) { b.addEventListener('change', refresh); });
    chooseForm.querySelectorAll('[data-select-all]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var mine = chooseForm.querySelectorAll('.choose-check[data-part="' + btn.dataset.selectAll + '"]');
        var all = Array.prototype.every.call(mine, function (b) { return b.checked; });
        mine.forEach(function (b) { b.checked = !all; });
        btn.textContent = all ? 'Select all' : 'Select none';
        refresh();
      });
    });
    // Following the "History & log" link inside a card must not toggle its tick box.
    chooseForm.querySelectorAll('.history-link').forEach(function (a) {
      a.addEventListener('click', function (e) { e.stopPropagation(); });
    });
    chooseForm.addEventListener('submit', function (e) {
      var n = chooseForm.querySelectorAll('.choose-check:checked').length;
      if (!n && !window.confirm('No exercises ticked. Remove these body parts from today\'s workout?')) e.preventDefault();
    });
    refresh();
  }

  // Today's Workout: done / not done ticks.
  var tw = document.getElementById('today-workout');
  document.querySelectorAll('.tw-check').forEach(function (box) {
    box.addEventListener('change', function () {
      var row = box.closest('.plan-row');
      var state = row.querySelector('.plan-state');
      var apply = function (on) {
        row.classList.toggle('taken', on);
        state.textContent = on ? 'Done' : 'Not done';
      };
      apply(box.checked);
      var body = new URLSearchParams({ date: tw.dataset.date, exerciseId: box.value, completed: box.checked });
      fetch('/workout/today/tick', { method: 'POST', body: withCsrf(body) })
        .then(function (r) { if (!r.ok) throw new Error(r.status); return r.json(); })
        .then(function (d) {
          document.getElementById('tw-done').textContent = d.done;
          document.getElementById('tw-bar').style.width = (d.total ? Math.round(d.done * 100 / d.total) : 0) + '%';
          document.getElementById('tw-all-done').classList.toggle('show', d.total > 0 && d.done === d.total);
        })
        .catch(function () {
          box.checked = !box.checked;
          apply(box.checked);
          alert('Could not save — is the app still running?');
        });
    });
  });
  // Diet forms: work out kcal and macros from food + quantity as you type.
  document.querySelectorAll('[data-estimate-form]').forEach(function (form) {
    var food = form.querySelector('[name=food]'), qty = form.querySelector('[name=quantity]');
    var out = form.querySelector('[data-estimate]'), toggle = form.querySelector('[data-manual-toggle]');
    var manual = form.querySelector('.manual-fields');
    var timer, seq = 0, last = null, started = false;
    var isManual = function () { return toggle && toggle.checked; };
    var esc = function (t) { var d = document.createElement('span'); d.textContent = t; return d.innerHTML; };
    var render = function (d) {
      last = d;
      if (isManual()) { out.innerHTML = '<span class="muted">Using the numbers you enter below.</span>'; return; }
      if (!d || (!d.lines.length && !d.unknown.length)) {
        out.innerHTML = '<span class="muted">Type a food and amount — calories are worked out for you.</span>'; return;
      }
      var html = '<b class="est-total">' + d.calories + ' kcal</b> <span class="muted">· P ' + d.protein + ' g · C ' + d.carbs + ' g · F ' + d.fat + ' g</span>';
      if (d.lines.length > 1 || (d.lines.length && d.unknown.length)) {
        html += '<span class="est-lines">' + d.lines.map(function (l) {
          return esc(l.food) + ' ' + l.grams + ' g = ' + l.calories;
        }).join(' · ') + '</span>';
      }
      if (d.unknown.length) {
        html += '<span class="est-warn">Not recognised: ' + d.unknown.map(esc).join(', ') +
          '. Try a common name with an amount (e.g. 150 g, 2 slices), or tick “Enter calories myself”.</span>';
      }
      out.innerHTML = html;
      out.classList.toggle('incomplete', !d.complete);
    };
    var update = function () {
      clearTimeout(timer);
      timer = setTimeout(function () {
        var mine = ++seq;
        var params = new URLSearchParams({ food: food.value, quantity: qty.value });
        fetch('/diet/calories?' + params).then(function (r) { return r.json(); })
          .then(function (d) { if (mine === seq) render(d); }).catch(function () {});
      }, 250);
    };
    food.addEventListener('input', update);
    qty.addEventListener('input', update);
    // Hidden forms (✎ amount, + Add food) only calculate once they are opened.
    form.addEventListener('focusin', function () { if (!started) { started = true; if (food.value || qty.value) update(); } });
    if (toggle) toggle.addEventListener('change', function () {
      manual.classList.toggle('hidden', !toggle.checked);
      if (toggle.checked && last && last.complete) {
        manual.querySelector('[name=calories]').value = last.calories;
        manual.querySelector('[name=protein]').value = last.protein;
        manual.querySelector('[name=carbs]').value = last.carbs;
        manual.querySelector('[name=fat]').value = last.fat;
      }
      render(last);
    });
    form.addEventListener('submit', function (e) {
      if (!isManual() && last && !last.complete && (food.value || qty.value)) {
        e.preventDefault();
        out.classList.add('shake');
        setTimeout(function () { out.classList.remove('shake'); }, 400);
      }
    });
    if (!form.closest('.hidden') && !form.classList.contains('hidden') && (food.value || qty.value)) { started = true; update(); }
  });

  // Food boxes: suggestions from the food list (food_master) as you type.
  document.querySelectorAll('input[name=food]:not([type=hidden]), [data-food-search]').forEach(function (input) {
    var host = input.parentNode, list = document.createElement('ul'), timer, seq = 0, items = [], active = -1;
    host.classList.add('suggest-host');
    list.className = 'suggest hidden';
    list.setAttribute('role', 'listbox');
    input.setAttribute('autocomplete', 'off');
    host.appendChild(list);
    var esc = function (t) { var d = document.createElement('span'); d.textContent = t; return d.innerHTML; };
    var close = function () { list.classList.add('hidden'); active = -1; };
    var pick = function (i) {
      if (!items[i]) return;
      input.value = items[i].name;
      close();
      input.dispatchEvent(new Event('input', { bubbles: true }));
      if (input.form && input.hasAttribute('data-food-search')) input.form.submit();
    };
    var show = function (data, q) {
      items = data; active = -1;
      if (!data.length) {
        list.innerHTML = q.length >= 3 ? '<li class="suggest-none">Not in the food list. If you add it, it is noted under Food List so its calories can be added later.</li>' : '';
      } else {
        list.innerHTML = data.map(function (f, i) {
          var serving = f.serving ? f.serving + ' g = ' + f.servingKcal + ' kcal' : f.kcal + ' kcal / 100 g';
          return '<li role="option" data-i="' + i + '"><b>' + esc(f.name) + '</b><span>' + esc(serving) + ' · ' + esc(f.category) + '</span></li>';
        }).join('');
      }
      list.classList.toggle('hidden', !list.innerHTML);
    };
    input.addEventListener('input', function (e) {
      if (!e.isTrusted) return; // our own event after a pick
      clearTimeout(timer);
      var q = input.value.trim();
      if (q.length < 2) { close(); return; }
      timer = setTimeout(function () {
        var mine = ++seq;
        fetch('/diet/food-list/search?' + new URLSearchParams({ q: q })).then(function (r) { return r.json(); })
          .then(function (d) { if (mine === seq && document.activeElement === input) show(d, q); }).catch(function () {});
      }, 150);
    });
    input.addEventListener('keydown', function (e) {
      if (list.classList.contains('hidden') || !items.length) return;
      if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
        e.preventDefault();
        active = (active + (e.key === 'ArrowDown' ? 1 : items.length - 1)) % items.length;
        list.querySelectorAll('li').forEach(function (li, i) { li.classList.toggle('active', i === active); });
      } else if (e.key === 'Enter' && active >= 0) { e.preventDefault(); pick(active); }
      else if (e.key === 'Escape') close();
    });
    list.addEventListener('mousedown', function (e) {
      var li = e.target.closest('li[data-i]');
      if (li) { e.preventDefault(); pick(+li.dataset.i); }
    });
    input.addEventListener('blur', function () { setTimeout(close, 100); });
  });

  // Opening a ✎ / + Add food form puts the cursor in it.
  document.addEventListener('click', function (e) {
    var t = e.target.closest('.edit-btn, .add-food-btn');
    if (!t) return;
    var f = document.getElementById(t.dataset.toggle);
    if (f && !f.classList.contains('hidden')) {
      var input = f.querySelector('input[name=quantity]:not([type=hidden])');
      if (t.classList.contains('add-food-btn')) input = f.querySelector('input[name=food]');
      if (input) { input.focus(); if (input.select) input.select(); }
    }
  });
})();
