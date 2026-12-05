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

  // Diet tick boxes: save instantly and update totals.
  var summary = document.getElementById('diet-summary');
  document.querySelectorAll('.diet-check').forEach(function (box) {
    box.addEventListener('change', function () {
      var label = box.closest('.food');
      label.classList.toggle('taken', box.checked);
      var body = new URLSearchParams({ date: summary.dataset.date, itemId: box.value, taken: box.checked });
      fetch('/diet/toggle', { method: 'POST', body: withCsrf(body) })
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
})();
