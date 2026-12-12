/* EventoITCH · comportamiento de la interfaz.
 *  - menú lateral (riel de iconos + panel colapsable)
 *  - formularios que traen datos de registros ya existentes (/api/...)
 *  - selector de color hexadecimal
 *  - escaneo del código QR para registrar asistencia
 * Los textos que vienen del servidor se insertan con textContent (nunca con innerHTML). */
(function () {
  'use strict';

  // ------------------------------------------------------------------ utilidades
  const $ = (sel, root) => (root || document).querySelector(sel);
  const $$ = (sel, root) => Array.from((root || document).querySelectorAll(sel));

  function el(tag, props, ...hijos) {
    const nodo = document.createElement(tag);
    Object.entries(props || {}).forEach(([k, v]) => {
      if (k === 'class') nodo.className = v;
      else if (k === 'style') nodo.setAttribute('style', v);
      else nodo.setAttribute(k, v);
    });
    hijos.flat().forEach(h => {
      if (h === null || h === undefined || h === false) return;
      nodo.append(h.nodeType ? h : document.createTextNode(String(h)));
    });
    return nodo;
  }

  function csrf() {
    const token = $('meta[name="_csrf"]');
    const header = $('meta[name="_csrf_header"]');
    return token && header ? { [header.content]: token.content } : {};
  }

  async function getJson(url) {
    const r = await fetch(url, { headers: { 'Accept': 'application/json' } });
    if (!r.ok) throw new Error('No se pudo consultar ' + url);
    return r.json();
  }

  function guardar(clave, valor) { try { localStorage.setItem(clave, valor); } catch (e) { /* sin almacenamiento */ } }
  function leer(clave) { try { return localStorage.getItem(clave); } catch (e) { return null; } }

  function limpiarSelect(select, textoInicial) {
    select.replaceChildren(el('option', { value: '' }, textoInicial));
  }

  // ------------------------------------------------------------------ menú lateral
  const body = document.body;
  if (leer('eitch.panel') === 'colapsado') body.classList.add('panel-collapsed');

  $$('[data-toggle-panel]').forEach(b => b.addEventListener('click', () => {
    const colapsado = body.classList.toggle('panel-collapsed');
    guardar('eitch.panel', colapsado ? 'colapsado' : 'abierto');
  }));
  $$('[data-open-menu]').forEach(b => b.addEventListener('click', () => body.classList.add('panel-open')));
  $$('[data-close-menu]').forEach(b => b.addEventListener('click', () => body.classList.remove('panel-open')));

  // Un clic en un icono del riel abre su grupo en el panel
  $$('[data-rail-group]').forEach(btn => btn.addEventListener('click', () => {
    const destino = document.getElementById(btn.dataset.railGroup);
    body.classList.remove('panel-collapsed');
    body.classList.add('panel-open');
    if (destino && window.bootstrap) {
      window.bootstrap.Collapse.getOrCreateInstance(destino, { toggle: false }).show();
    }
  }));

  // Avisos que se cierran solos
  $$('.alert[data-autoclose]').forEach(a => setTimeout(() => {
    if (window.bootstrap) window.bootstrap.Alert.getOrCreateInstance(a).close(); else a.remove();
  }, 7000));

  // ------------------------------------------------------------------ selector de color
  $$('[data-js="color-field"]').forEach(campo => {
    const picker = $('input[type="color"]', campo);
    const texto = $('input[type="text"]', campo);
    const vista = $('.chip', campo.parentElement);
    const valido = v => /^#[0-9A-Fa-f]{6}$/.test(v);
    const aplicar = v => {
      if (!valido(v)) return;
      picker.value = v.toLowerCase();
      texto.value = v.toUpperCase();
      if (vista) vista.style.setProperty('--c', v);
    };
    picker.addEventListener('input', () => aplicar(picker.value));
    texto.addEventListener('input', () => { if (valido(texto.value)) aplicar(texto.value); });
    $$('.swatch', campo.parentElement).forEach(s => s.addEventListener('click', () => aplicar(s.dataset.color)));
    aplicar(texto.value || picker.value);
  });

  // ------------------------------------------------------------------ tarjeta con los datos de un evento
  function pintarEvento(contenedor, d) {
    contenedor.style.setProperty('--c', d.color);
    const sesiones = d.sesiones.filter(s => !s.pasada);
    contenedor.replaceChildren(
      el('h4', {}, d.titulo),
      el('div', { class: 'mb-2 d-flex gap-2 flex-wrap' },
        el('span', { class: 'chip', style: '--c:' + d.color }, el('span', { class: 'dot' }), d.categoria),
        el('span', { class: 'badge-estado estado-' + d.estado.toLowerCase() }, d.estadoEtiqueta)),
      el('dl', { class: 'kv' },
        el('dt', {}, 'Espacio'), el('dd', {}, d.espacio + (d.esAlAireLibre ? ' (aire libre)' : '')),
        el('dt', {}, 'Organizador'), el('dd', {}, d.organizador),
        el('dt', {}, 'Cupo'), el('dd', {}, d.inscritos + ' de ' + d.cupoMaximo + ' lugares ocupados'),
        el('dt', {}, 'Lista de espera'), el('dd', {}, String(d.enEspera))),
      el('div', { class: 'progress-soft mt-3', style: '--c:' + d.color },
        el('span', { style: 'width:' + Math.min(100, Math.round(d.inscritos * 100 / d.cupoMaximo)) + '%' })),
      el('h4', { class: 'mt-3' }, 'Fechas registradas'),
      sesiones.length
        ? el('ul', { class: 'mini-list' }, sesiones.map(s =>
            el('li', {}, el('span', {}, s.fechaTexto), el('span', {}, s.horaInicio + ' – ' + s.horaFin))))
        : el('p', { class: 'hint-empty' }, 'No tiene fechas próximas.'));
  }

  function tarjetaVacia(contenedor, titulo, texto) {
    contenedor.style.removeProperty('--c');
    contenedor.replaceChildren(el('h4', {}, titulo), el('p', { class: 'hint-empty' }, texto));
  }

  // ------------------------------------------------------------------ formulario de usuarios
  const formUsuario = $('[data-js="usuario-form"]');
  if (formUsuario) {
    const tipo = $('#tipoUsuario', formUsuario), bloque = $('#bloque-password', formUsuario);
    const nota = $('#nota-invitado', formUsuario), lbl = $('#lbl-clave', formUsuario), pista = $('#hint-clave', formUsuario);
    const alternar = () => {
      const invitado = tipo.value === 'INVITADO';
      bloque.hidden = invitado;
      nota.hidden = !invitado;
      lbl.textContent = invitado ? 'RFC' : 'Número de control o RFC';
      pista.textContent = invitado ? 'Escribe el RFC de 12 o 13 caracteres; con él entrará a la plataforma.'
        : 'Número de control (estudiantes) o RFC (docentes, organizadores y administradores).';
    };
    tipo.addEventListener('change', alternar);
    alternar();
  }

  // ------------------------------------------------------------------ fechas: lunes a viernes salvo administrador
  $$('input[type="date"][data-solo-laborales]').forEach((inp) => {
    const aviso = document.createElement('div');
    aviso.className = 'hint text-danger';
    aviso.hidden = true;
    aviso.textContent = 'Los eventos se agendan de lunes a viernes. Un sábado o domingo solo lo puede agendar el administrador.';
    inp.insertAdjacentElement('afterend', aviso);
    inp.addEventListener('change', () => {
      if (!inp.value) { aviso.hidden = true; return; }
      const d = new Date(inp.value + 'T12:00:00').getDay();
      const finDeSemana = d === 0 || d === 6;
      aviso.hidden = !finDeSemana;
      inp.setCustomValidity(finDeSemana ? aviso.textContent : '');
    });
  });

  // ------------------------------------------------------------------ constancias: vista previa a un lado
  const marco = $('#preview-frame');
  if (marco) {
    $$('[data-preview]').forEach(btn => btn.addEventListener('click', () => {
      marco.src = btn.dataset.pdf;
      marco.hidden = false;
      const vacio = $('#preview-vacio');
      if (vacio) vacio.hidden = true;
    }));
    const primero = $('[data-preview]');
    if (primero) primero.click(); // muestra la primera constancia al abrir la página
  }

  // ------------------------------------------------------------------ agenda: eventos de varios días
  const fechaFin = $('#fechaFin'), bloqueDias = $('#bloque-dias'), fechaIni = $('#fecha');
  if (fechaFin && bloqueDias) {
    const alternarDias = () => {
      bloqueDias.hidden = !fechaFin.value;
      if (fechaIni && fechaIni.value) fechaFin.min = fechaIni.value;
    };
    fechaFin.addEventListener('change', alternarDias);
    if (fechaIni) fechaIni.addEventListener('change', alternarDias);
    alternarDias();
  }

  // ------------------------------------------------------------------ formulario de agenda
  const agenda = $('[data-js="agenda-form"]');
  if (agenda) {
    const selEvento = $('#eventoId', agenda), selEspacio = $('#espacioId', agenda);
    const ini = $('#horaInicio', agenda), fin = $('#horaFin', agenda);
    const copiar = $('#copiarDeId', agenda), info = $('#info-evento');
    let sesiones = [];

    function copiarDe(s, forzar) {
      if (!s) return;
      if (forzar || !selEspacio.value) selEspacio.value = String(s.espacioId);
      if (forzar || !ini.value) ini.value = s.horaInicio;
      if (forzar || !fin.value) fin.value = s.horaFin;
    }

    async function cargar(forzar) {
      if (!selEvento.value) {
        tarjetaVacia(info, 'Datos del evento', 'Elige un evento para ver su espacio, cupo y fechas. Se completarán el espacio y el horario de su última sesión.');
        if (copiar) limpiarSelect(copiar, 'Elige primero un evento');
        return;
      }
      try {
        const d = await getJson('/api/eventos/' + selEvento.value);
        pintarEvento(info, d);
        sesiones = d.sesiones;
        if (copiar) limpiarSelect(copiar, sesiones.length ? 'No copiar (capturar manualmente)' : 'Este evento aún no tiene sesiones');
        if (copiar) sesiones.forEach(s => copiar.append(el('option', { value: s.id }, s.fechaTexto + ' · ' + s.horaInicio + ' – ' + s.horaFin + ' · ' + s.espacio)));
        if (!selEspacio.value) selEspacio.value = String(d.espacioId); // espacio propio del evento
        if (d.ultimaSesion) copiarDe(d.ultimaSesion, forzar);
        else if (forzar) selEspacio.value = String(d.espacioId);
      } catch (e) {
        tarjetaVacia(info, 'Datos del evento', 'No se pudieron cargar los datos del evento.');
      }
    }
    selEvento.addEventListener('change', () => cargar(true));
    if (copiar) copiar.addEventListener('change', () => copiarDe(sesiones.find(s => String(s.id) === copiar.value), true));
    cargar(false);
  }

  // ------------------------------------------------------------------ formulario de evento
  const evento = $('[data-js="evento-form"]');
  if (evento) {
    const selEspacio = $('#espacioId', evento), cupo = $('#cupoMaximo', evento), aire = $('#esAlAireLibre', evento);
    const nota = $('#nota-espacio'), plantilla = $('#plantilla', evento);

    async function datosEspacio() {
      if (!selEspacio.value) { nota.textContent = ''; return; }
      try {
        const e = await getJson('/api/espacios/' + selEspacio.value);
        cupo.max = e.capacidad;
        nota.textContent = e.tipo + ' · capacidad para ' + e.capacidad + ' personas' + (e.esAlAireLibre ? ' · al aire libre' : '')
          + (e.estado !== 'DISPONIBLE' ? ' · ' + e.estadoEtiqueta.toLowerCase() : '');
        nota.className = e.estado === 'DISPONIBLE' ? 'hint good' : 'hint text-danger';
        if (e.esAlAireLibre) aire.checked = true;
      } catch (err) { nota.textContent = ''; }
    }
    selEspacio.addEventListener('change', datosEspacio);
    datosEspacio();

    if (plantilla) {
      plantilla.addEventListener('change', async () => {
        if (!plantilla.value) return;
        try {
          const d = await getJson('/api/eventos/' + plantilla.value);
          $('#categoriaId', evento).value = String(d.categoriaId);
          selEspacio.value = String(d.espacioId);
          $('#organizadorId', evento).value = String(d.organizadorId);
          cupo.value = d.cupoMaximo;
          aire.checked = d.esAlAireLibre;
          const desc = $('#descripcion', evento);
          if (!desc.value) desc.value = d.descripcion || '';
          $('#nota-plantilla').textContent = 'Datos copiados de «' + d.titulo + '». Escribe un título distinto; si es el mismo evento en otra fecha, agrégala desde su agenda.';
          datosEspacio();
        } catch (err) { /* sin cambios */ }
      });
    }
  }

  // ------------------------------------------------------------------ formulario de inscripción
  const inscripcion = $('[data-js="inscripcion-form"]');
  if (inscripcion) {
    const selEvento = $('#eventoId', inscripcion), selEst = $('#estudianteId', inscripcion);
    const infoEv = $('#info-evento'), infoEst = $('#info-estudiante');

    async function cargarEvento() {
      if (!selEvento.value) { tarjetaVacia(infoEv, 'Datos del evento', 'Elige un evento para ver sus lugares disponibles.'); return; }
      try {
        const d = await getJson('/api/eventos/' + selEvento.value);
        pintarEvento(infoEv, d);
        if (d.lugaresDisponibles === 0) {
          infoEv.append(el('p', { class: 'hint text-danger mt-2' }, 'Sin lugares: la persona entrará a la lista de espera.'));
        }
      } catch (e) { tarjetaVacia(infoEv, 'Datos del evento', 'No se pudieron cargar los datos.'); }
    }
    async function cargarEstudiante() {
      if (!selEst.value) { tarjetaVacia(infoEst, 'Datos del estudiante', 'Elige un estudiante para ver su información.'); return; }
      try {
        const u = await getJson('/api/usuarios/' + selEst.value);
        infoEst.replaceChildren(el('h4', {}, u.nombreCompleto), el('dl', { class: 'kv' },
          el('dt', {}, 'No. control'), el('dd', {}, u.numeroControlRfc),
          el('dt', {}, 'Correo'), el('dd', {}, u.email || '—'),
          el('dt', {}, 'Teléfono'), el('dd', {}, u.telefono || '—'),
          el('dt', {}, 'Tipo'), el('dd', {}, u.tipo)));
      } catch (e) { tarjetaVacia(infoEst, 'Datos del estudiante', 'No se pudieron cargar los datos.'); }
    }
    selEvento.addEventListener('change', cargarEvento);
    selEst.addEventListener('change', cargarEstudiante);
    cargarEvento(); cargarEstudiante();
  }

  // ------------------------------------------------------------------ constancias: estudiantes del evento elegido
  const constancia = $('[data-js="constancia-form"]');
  if (constancia) {
    const selEvento = $('#eventoId', constancia), selEst = $('#estudianteId', constancia);
    const elegido = selEst.dataset.valor || '';
    async function cargar() {
      limpiarSelect(selEst, selEvento.value ? 'Selecciona un estudiante' : 'Elige primero un evento');
      if (!selEvento.value) return;
      try {
        const lista = await getJson('/api/eventos/' + selEvento.value + '/inscritos');
        lista.forEach(i => selEst.append(el('option', { value: i.estudianteId },
          i.nombre + ' (' + i.numeroControl + ') · ' + i.asistencias + ' asistencia(s)')));
        if (elegido) selEst.value = elegido;
      } catch (e) { /* lista vacía */ }
    }
    selEvento.addEventListener('change', () => { selEst.dataset.valor = ''; cargar(); });
    cargar();
  }

  // ------------------------------------------------------------------ clima: fechas del evento elegido
  const clima = $('[data-js="clima-form"]');
  if (clima) {
    const selEvento = $('#eventoId', clima), fecha = $('#fecha', clima), lista = $('#fechas-evento', clima);
    async function cargar() {
      lista.replaceChildren();
      if (!selEvento.value) return;
      try {
        const d = await getJson('/api/eventos/' + selEvento.value);
        const proximas = d.sesiones.filter(s => !s.pasada);
        if (proximas.length) {
          if (!fecha.value) fecha.value = proximas[0].fecha;
          proximas.forEach(s => lista.append(el('button', { type: 'button', class: 'btn btn-soft btn-sm', 'data-fecha': s.fecha }, s.fechaTexto)));
        }
      } catch (e) { /* sin sugerencias */ }
    }
    lista.addEventListener('click', ev => { const b = ev.target.closest('[data-fecha]'); if (b) fecha.value = b.dataset.fecha; });
    selEvento.addEventListener('change', () => { fecha.value = ''; cargar(); });
    cargar();
  }

  // ------------------------------------------------------------------ reprogramar: horario de la sesión elegida
  $$('select[data-fill-times]').forEach(sel => sel.addEventListener('change', () => {
    const op = sel.selectedOptions[0];
    const destino = $(sel.dataset.fillTimes);
    if (!op || !destino || !op.dataset.ini) return;
    $('[name="horaInicio"]', destino).value = op.dataset.ini;
    $('[name="horaFin"]', destino).value = op.dataset.fin;
  }));

  // ------------------------------------------------------------------ asistencia: QR y registro manual
  const escaner = $('[data-js="scanner"]');
  if (escaner) {
    const entrada = $('#codigo', escaner), selEvento = $('#eventoPuerta', escaner);
    const resultado = $('#scan-result', escaner), bitacora = $('#scan-log', escaner);
    const btnCamara = $('#btn-camara', escaner), btnParar = $('#btn-parar', escaner), lector = $('#lector');
    let ocupado = false, ultimo = '', ultimoMs = 0, camara = null;

    function mostrar(d, codigoCorto) {
      resultado.className = 'scan-result show ' + (d.ok ? 'ok' : 'fail');
      resultado.replaceChildren(
        d.ok ? el('div', { class: 'who' }, el('i', { class: 'bi bi-check-circle-fill me-1' }), d.estudiante) : el('div', { class: 'who' }, el('i', { class: 'bi bi-x-circle-fill me-1' }), 'No se registró'),
        el('div', {}, d.ok ? (d.evento + ' · ' + d.hora + ' h · ' + d.numeroControl) : d.mensaje));
      bitacora.prepend(el('li', {}, el('i', { class: 'bi ' + (d.ok ? 'bi-check-circle-fill ok' : 'bi-x-circle-fill fail') }),
        el('span', {}, (d.ok ? d.estudiante + ' · ' + d.hora : d.mensaje))));
      while (bitacora.children.length > 6) bitacora.lastChild.remove();
    }

    async function enviar(codigo) {
      const limpio = (codigo || '').trim();
      const ahora = Date.now();
      if (!limpio || ocupado || (limpio === ultimo && ahora - ultimoMs < 4000)) return;
      ocupado = true; ultimo = limpio; ultimoMs = ahora;
      try {
        const r = await fetch('/api/asistencias/qr', {
          method: 'POST',
          headers: Object.assign({ 'Content-Type': 'application/json', 'Accept': 'application/json' }, csrf()),
          body: JSON.stringify({ codigo: limpio, eventoId: selEvento.value || null })
        });
        let d;
        try { d = await r.json(); } catch (e) { d = { ok: false, mensaje: 'Respuesta inesperada del servidor (' + r.status + ')' }; }
        mostrar(d);
      } catch (e) {
        mostrar({ ok: false, mensaje: 'No se pudo conectar con el servidor' });
      } finally {
        entrada.value = '';
        setTimeout(() => { ocupado = false; }, 1200);
      }
    }

    // lectores USB: escriben el código y pulsan Enter
    entrada.addEventListener('keydown', ev => { if (ev.key === 'Enter') { ev.preventDefault(); enviar(entrada.value); } });
    $('#btn-enviar', escaner).addEventListener('click', () => enviar(entrada.value));

    // cámara (requiere HTTPS o localhost)
    btnCamara.addEventListener('click', async () => {
      if (!window.Html5Qrcode) { mostrar({ ok: false, mensaje: 'No se pudo cargar el lector de cámara. Usa el campo de texto o un lector USB.' }); return; }
      try {
        camara = new window.Html5Qrcode('lector');
        await camara.start({ facingMode: 'environment' }, { fps: 10, qrbox: { width: 240, height: 240 } }, texto => enviar(texto), () => { });
        btnCamara.classList.add('d-none'); btnParar.classList.remove('d-none');
      } catch (e) {
        mostrar({ ok: false, mensaje: 'No se pudo activar la cámara. Revisa los permisos del navegador (se requiere HTTPS o localhost).' });
      }
    });
    btnParar.addEventListener('click', async () => {
      if (camara) { try { await camara.stop(); camara.clear(); } catch (e) { /* ya detenida */ } camara = null; }
      btnParar.classList.add('d-none'); btnCamara.classList.remove('d-none');
    });
  }

  const manual = $('[data-js="manual-form"]');
  if (manual) {
    const selEvento = $('#eventoManual', manual), selInsc = $('#inscripcionId', manual);
    selEvento.addEventListener('change', async () => {
      limpiarSelect(selInsc, selEvento.value ? 'Selecciona a la persona' : 'Elige primero un evento');
      if (!selEvento.value) return;
      try {
        const lista = await getJson('/api/eventos/' + selEvento.value + '/inscritos');
        if (!lista.length) selInsc.firstChild.textContent = 'Este evento no tiene personas inscritas';
        lista.forEach(i => {
          const op = el('option', { value: i.inscripcionId }, i.nombre + ' (' + i.numeroControl + ')' + (i.asistioHoy ? ' · ya registrada hoy' : ''));
          if (i.asistioHoy) op.disabled = true;
          selInsc.append(op);
        });
      } catch (e) { /* lista vacía */ }
    });
  }
})();
