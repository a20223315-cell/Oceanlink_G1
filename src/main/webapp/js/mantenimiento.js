document.addEventListener('DOMContentLoaded', () => {
  'use strict';
  const $ = (selector, root = document) => root.querySelector(selector);
  const all = (selector, root = document) => [...root.querySelectorAll(selector)];
  const wizard = $('[data-maintenance-wizard]');
  if (wizard) {
    const panels = all('[data-maintenance-step]', wizard);
    const labels = ['Tipo e infraestructura', 'Programación', 'Revisión'];
    const next = $('[data-maintenance-next]', wizard), back = $('[data-maintenance-back]', wizard);
    const save = $('[data-maintenance-save]', wizard), start = $('#inicio', wizard), end = $('#fin', wizard);
    let step = 0, generation = 0, impactReady = false;
    const selectedScope = () => $('input[name=alcance]:checked', wizard)?.value;
    const selectedElement = () => selectedScope() === 'ESTACION' ? $('#estacionId', wizard) : $('#segmentoId', wizard);
    const millis = value => Date.parse(value + '-05:00');
    const format = value => value ? new Intl.DateTimeFormat('es-PE', {dateStyle:'short', timeStyle:'short', timeZone:'America/Lima'}).format(millis(value)) : 'Pendiente';
    const duration = () => {
      const minutes = Math.round((millis(end.value) - millis(start.value)) / 60000);
      return Number.isFinite(minutes) && minutes > 0 ? `${Math.floor(minutes / 60)} h ${minutes % 60} min` : 'Seleccione un intervalo válido';
    };
    const updateDuration = () => { $('[data-maintenance-duration]', wizard).textContent = duration(); };
    const invalidateImpact = () => { generation++; impactReady = false; save.disabled = true; };
    const scope = () => {
      all('[data-scope-field]', wizard).forEach(field => {
        const active = field.dataset.scopeField === selectedScope(), select = $('select', field);
        field.hidden = !active; select.disabled = !active; select.required = active;
        window.OceanLinkValidation?.clear(select);
        window.OceanLinkControls?.refreshSelect(select);
      });
      $('[data-scope-error]', wizard).hidden = true;
      invalidateImpact();
    };
    const error = (field, text) => { window.OceanLinkValidation?.show(field, text); window.OceanLinkValidation?.focus(field); return false; };
    const validate = index => {
      if (index === 0 && !$('#tipoId', wizard).value) return error($('#tipoId', wizard), 'Seleccione el tipo de mantenimiento.');
      if (index === 0 && !selectedScope()) {
        $('[data-scope-error]', wizard).hidden = false; $('input[name=alcance]', wizard).focus(); return false;
      }
      for (const field of all('input,select,textarea', panels[index]).filter(field => !field.disabled && field.type !== 'radio')) {
        window.OceanLinkValidation?.clear(field);
        if (field.required && !field.value.trim()) return error(field, field.tagName === 'SELECT' ? 'Seleccione una infraestructura.' : 'Complete este campo.');
        if (!field.checkValidity()) return error(field, 'Revise el valor ingresado.');
      }
      if (index === 1 && !(millis(end.value) > millis(start.value))) return error(end, 'El fin programado debe ser posterior al inicio.');
      return true;
    };
    const review = () => {
      const values = {tipo: $('#tipoId', wizard).selectedOptions[0]?.textContent, elemento: selectedElement()?.selectedOptions[0]?.textContent, inicio:format(start.value), fin:format(end.value), duracion:duration(), descripcion:$('#descripcion', wizard).value.trim()};
      all('[data-review]', wizard).forEach(item => { item.textContent = values[item.dataset.review] || ''; });
    };
    const impact = async () => {
      const current = ++generation, element = selectedElement();
      const status = $('[data-maintenance-impact-status]', wizard), body = $('[data-maintenance-impact-body]', wizard), retry = $('[data-maintenance-impact-retry]', wizard);
      impactReady = false; save.disabled = true; body.replaceChildren(); retry.disabled = true;
      status.textContent = 'Consultando servicios y clientes asociados…';
      try {
        if (!element?.value) throw Error('Seleccione una infraestructura.');
        const query = new URLSearchParams({estacionId:selectedScope() === 'ESTACION' ? element.value : '', segmentoId:selectedScope() === 'SEGMENTO' ? element.value : ''});
        const response = await fetch('ImpactoServlet?' + query, {cache:'no-store'});
        if (response.redirected || !response.ok) throw Error('No se pudo consultar el impacto. Reintente la consulta.');
        const rows = await response.json();
        if (current !== generation) return;
        for (const values of rows) {
          const row = body.insertRow();
          values.forEach(value => { row.insertCell().textContent = value; });
        }
        if (!rows.length) { const cell = body.insertRow().insertCell(); cell.colSpan = 4; cell.className = 'crud-empty'; cell.textContent = 'No se identificaron servicios activos asociados.'; }
        status.textContent = `${rows.length} servicios · ${new Set(rows.map(row => row[1])).size} clientes potencialmente afectados.`;
        impactReady = true; save.disabled = false;
      } catch (ex) { if (current === generation) status.textContent = ex.message || 'No se pudo consultar el impacto. Reintente la consulta.'; }
      finally { if (current === generation) retry.disabled = false; }
    };
    const show = (index, focus = true) => {
      step = index; wizard.dataset.step = String(index);
      panels.forEach((panel, i) => { panel.hidden = i !== index; });
      all('[data-step-indicator]', wizard).forEach((item, i) => {
        item.classList.toggle('complete', i < index); item.classList.toggle('active', i === index);
        if (i === index) item.setAttribute('aria-current', 'step'); else item.removeAttribute('aria-current');
      });
      $('[data-step-status]', wizard).textContent = `Paso ${index + 1} de 3 · ${labels[index]}`;
      back.hidden = index === 0; next.hidden = index === 2; save.hidden = index !== 2;
      if (index === 2) { review(); impact(); }
      if (focus) $('h2', panels[index]).focus({preventScroll:true});
    };
    next.addEventListener('click', () => { if (validate(step)) show(step + 1); });
    back.addEventListener('click', () => { if (step > 0) show(step - 1); });
    all('input[name=alcance]', wizard).forEach(input => input.addEventListener('change', scope));
    all('#estacionId,#segmentoId', wizard).forEach(select => select.addEventListener('change', invalidateImpact));
    [start, end].forEach(input => { input.addEventListener('change', updateDuration); input.addEventListener('input', updateDuration); });
    $('[data-maintenance-impact-retry]', wizard).addEventListener('click', impact);
    wizard.addEventListener('submit', event => {
      if (step < 2) { event.preventDefault(); if (validate(step)) show(step + 1); return; }
      for (let index = 0; index < 2; index++) {
        if (!validate(index)) { event.preventDefault(); show(index); return; }
      }
      if (!impactReady || wizard.dataset.saving === 'true') { event.preventDefault(); return; }
      wizard.dataset.saving = 'true'; save.disabled = true;
    });
    scope(); updateDuration(); show(0, false);
  }

  const detail = $('[data-maintenance-detail]');
  if (detail) {
    const open = action => {
      const dialog = $(`[data-maintenance-dialog="${action}"]`, detail);
      if (!dialog || dialog.open) return;
      dialog._opener = document.activeElement; dialog.showModal();
    };
    all('[data-maintenance-open]', detail).forEach(button => button.addEventListener('click', () => open(button.dataset.maintenanceOpen)));
    all('[data-maintenance-dialog]', detail).forEach(dialog => {
      all('[data-maintenance-close]', dialog).forEach(button => button.addEventListener('click', () => dialog.close()));
      dialog.addEventListener('click', event => {
        if (event.target !== dialog) return;
        const rect = dialog.getBoundingClientRect();
        if (event.clientX < rect.left || event.clientX > rect.right || event.clientY < rect.top || event.clientY > rect.bottom) dialog.close();
      });
      dialog.addEventListener('close', () => dialog._opener?.focus());
       
      const form = $('form', dialog);
      form?.addEventListener('submit', event => {
        if (form.dataset.saving === 'true') { event.preventDefault(); return; }
        form.dataset.saving = 'true'; all('button[type=submit]', form).forEach(button => { button.disabled = true; });
      });
    });
    if (detail.dataset.openAction) open(detail.dataset.openAction);
  }
});
