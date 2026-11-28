const bodyEl = document.getElementById('app-body');
const CTX_PATH = (bodyEl.dataset.ctx || '/').replace(/\/$/, ''); // "" o "/turnero"
const USUARIO_ID = Number(bodyEl.dataset.usuarioId) || 1;
const CSRF_TOKEN = bodyEl.dataset.csrf || '';

// Todas las llamadas al backend incluyen la sesión y el token CSRF cuando corresponda.
async function apiFetch(url, options = {}) {
    const metodo = (options.method || 'GET').toUpperCase();
    const headers = { ...(options.headers || {}) };
    if (!['GET', 'HEAD'].includes(metodo) && CSRF_TOKEN) {
        headers['X-CSRF-TOKEN'] = CSRF_TOKEN;
    }
    return fetch(url, { ...options, headers, credentials: 'same-origin' });
}
let anioSeleccionado = Number(bodyEl.dataset.anio) || new Date().getFullYear();
let mesSeleccionado = Number(bodyEl.dataset.mes) || (new Date().getMonth() + 1);
let modoVista = 'mensual'; // 'mensual' | 'anual'

let tiposTurno = [];

const selectMes = document.getElementById('selectMes');
const inputAnio = document.getElementById('inputAnio');
const contenedorCalendario = document.getElementById('contenedorCalendario');
const resumenTurnos = document.getElementById('resumenTurnos');
const estadoMensaje = document.getElementById('estadoMensaje');
const btnVistaMensual = document.getElementById('btnVistaMensual');
const btnVistaAnual = document.getElementById('btnVistaAnual');
const btnAplicarBucle = document.getElementById('btnAplicarBucle');
const btnEliminarBucle = document.getElementById('btnEliminarBucle');
const btnPatron626262 = document.getElementById('btnPatron626262');
const btnBorrarRango = document.getElementById('btnBorrarRango');
const btnBorrarAnio = document.getElementById('btnBorrarAnio');
const chkAutoBucle = document.getElementById('chkAutoBucle');
const popupTurno = document.getElementById('popupTurno');
const popupTitulo = document.getElementById('popupTitulo');
const popupFecha = document.getElementById('popupFecha');
const popupOpciones = document.getElementById('popupOpciones');
const popupQuitar = document.getElementById('popupQuitar');
const popupCerrar = document.getElementById('popupCerrar');
const popupFeriadoTrabajado = document.getElementById('popupFeriadoTrabajado');
const popupFeriadoNoTrabajado = document.getElementById('popupFeriadoNoTrabajado');
const popupQuitarFeriado = document.getElementById('popupQuitarFeriado');

let fechaPopupActual = null;
let celdaPopupActual = null;
let turnoPopupActual = null;
let feriadoPopupActual = null; // null | { trabajado: boolean }
let feriadosVisibles = new Map(); // fecha ISO -> trabajado

selectMes.value = mesSeleccionado;

function fechaIso(anio, mes, dia) {
    return `${anio}-${String(mes).padStart(2, '0')}-${String(dia).padStart(2, '0')}`;
}

function rangoDelMesVisible() {
    const anio = Number(inputAnio.value) || new Date().getFullYear();
    const mes = Number(selectMes.value) || (new Date().getMonth() + 1);
    return {
        desde: fechaIso(anio, mes, 1),
        hasta: fechaIso(anio, mes, new Date(anio, mes, 0).getDate())
    };
}

function setEstado(texto, esError = false) {
    estadoMensaje.textContent = texto;
    estadoMensaje.className = esError ? 'estado-mensaje error' : 'estado-mensaje';
}

function normalizarFecha(valor) {
    if (Array.isArray(valor)) {
        const [anio, mes, dia] = valor;
        return `${anio}-${String(mes).padStart(2, '0')}-${String(dia).padStart(2, '0')}`;
    }
    return String(valor).substring(0, 10);
}

function normalizarTurno(turno) {
    if (!turno) return null;
    return {
        id: turno.id,
        nombre: turno.nombre,
        codigo: turno.codigo,
        colorHex: turno.colorHex
    };
}

async function cargarTiposTurno() {
    try {
        const resp = await apiFetch(`${CTX_PATH}/api/calendario/tipos?usuarioId=${USUARIO_ID}`);
        if (!resp.ok) throw new Error(`Error HTTP ${resp.status}`);
        tiposTurno = (await resp.json()).map(normalizarTurno);
    } catch (err) {
        setEstado(`Error al cargar los tipos de turno: ${err.message}`, true);
    }
}

function pintarCelda(celda, turno, esFeriado = false) {
    const badge = celda.querySelector('[data-badge]');
    const marcadorFeriado = celda.querySelector('[data-feriado]');

    celda.classList.toggle('es-feriado', esFeriado);
    if (marcadorFeriado) marcadorFeriado.classList.toggle('hidden', !esFeriado);

    if (turno) {
        celda.style.backgroundColor = `${turno.colorHex}26`;
        celda.style.borderColor = esFeriado ? '#fb7185' : turno.colorHex;
        badge.textContent = turno.codigo;
        badge.style.backgroundColor = turno.colorHex;
        badge.style.color = '#0f172a';
        badge.classList.remove('hidden');
    } else {
        celda.style.backgroundColor = esFeriado ? 'rgba(244, 63, 94, 0.12)' : '';
        celda.style.borderColor = esFeriado ? '#fb7185' : '';
        badge.textContent = '';
        badge.classList.add('hidden');
    }
}

async function asignarTurnoDia(fechaIso, celdaEl, idTurno) {
    if (idTurno == null) {
        setEstado('No se pudo identificar el turno elegido', true);
        return;
    }
    try {
        setEstado(`Guardando ${fechaIso}...`);
        const resp = await apiFetch(`${CTX_PATH}/api/calendario/turnos`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                usuarioId: USUARIO_ID,
                tipoTurnoId: idTurno,
                fecha: fechaIso,
                observacion: null
            })
        });

        if (!resp.ok) {
            let detalle = `Error HTTP ${resp.status}`;
            try {
                const errorBody = await resp.json();
                if (errorBody.error) detalle = errorBody.error;
                else if (errorBody.message) detalle = errorBody.message;
            } catch (_) { /* cuerpo no JSON */ }
            throw new Error(detalle);
        }

        const data = await resp.json();
        pintarCelda(celdaEl, normalizarTurno(data.turno));
        setEstado(`Turno asignado para ${fechaIso}`);
        await cargarCalendario();
    } catch (err) {
        setEstado(`No se pudo guardar el turno: ${err.message}`, true);
    }
}

function construirGrillaMes(anio, mes, diasDelMes, compacta = false) {
    const nombresDias = ['Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb', 'Dom'];
    const nombresMeses = [
        'Enero', 'Febrero', 'Marzo', 'Abril', 'Mayo', 'Junio',
        'Julio', 'Agosto', 'Septiembre', 'Octubre', 'Noviembre', 'Diciembre'
    ];

    const tarjeta = document.createElement('div');
    tarjeta.className = 'bg-slate-900 border border-slate-800 rounded-2xl p-4';

    const titulo = document.createElement('h3');
    titulo.className = 'text-base font-bold text-slate-200 mb-3';
    titulo.textContent = `${nombresMeses[mes - 1]} ${anio}`;
    tarjeta.appendChild(titulo);

    const cabeceraDias = document.createElement('div');
    cabeceraDias.className = 'grid grid-cols-7 gap-1.5 text-center text-xs font-semibold text-slate-400 mb-1.5';
    nombresDias.forEach(d => {
        const el = document.createElement('div');
        el.textContent = d;
        cabeceraDias.appendChild(el);
    });
    tarjeta.appendChild(cabeceraDias);

    const grilla = document.createElement('div');
    grilla.className = 'grid grid-cols-7 gap-1.5';

    const primerDia = new Date(anio, mes - 1, 1);
    const offsetInicio = (primerDia.getDay() + 6) % 7;

    for (let i = 0; i < offsetInicio; i++) {
        const vacio = document.createElement('div');
        vacio.className = compacta ? 'h-10' : 'h-16 sm:h-20';
        grilla.appendChild(vacio);
    }

    diasDelMes.forEach(item => {
        const fechaIso = normalizarFecha(item.fecha);
        const fechaObj = new Date(`${fechaIso}T00:00:00`);
        const diaNumero = fechaObj.getDate();

        const celda = document.createElement('button');
        celda.type = 'button';
        celda.className = `celda-dia ${compacta ? 'compacta' : 'normal'}`;

        const numSpan = document.createElement('span');
        numSpan.className = 'font-semibold text-slate-200 leading-none';
        numSpan.textContent = diaNumero;

        const badge = document.createElement('span');
        badge.setAttribute('data-badge', '');
        badge.className = 'hidden self-end px-1.5 py-0.5 rounded-md text-xs font-bold leading-none';

        const marcadorFeriado = document.createElement('span');
        marcadorFeriado.setAttribute('data-feriado', '');
        marcadorFeriado.className = 'hidden marcador-feriado';
        marcadorFeriado.textContent = '🎉';
        marcadorFeriado.title = feriadosVisibles.get(fechaIso)
            ? 'Feriado trabajado' : 'Feriado no trabajado';

        const filaSuperior = document.createElement('div');
        filaSuperior.className = 'w-full flex items-start justify-between gap-1';
        filaSuperior.appendChild(numSpan);
        filaSuperior.appendChild(marcadorFeriado);

        celda.appendChild(filaSuperior);
        celda.appendChild(badge);
        const turnoDeLaCelda = normalizarTurno(item.turno);
        pintarCelda(celda, turnoDeLaCelda, feriadosVisibles.has(fechaIso));

        celda.onclick = () => abrirPopupTurno(fechaIso, celda, turnoDeLaCelda);
        grilla.appendChild(celda);
    });

    tarjeta.appendChild(grilla);
    return tarjeta;
}

function actualizarResumen(dias) {
    const conteo = {};
    tiposTurno.forEach(t => {
        conteo[t.codigo] = { nombre: t.nombre, colorHex: t.colorHex, total: 0 };
    });

    dias.forEach(d => {
        const turno = normalizarTurno(d.turno);
        if (turno && conteo[turno.codigo]) {
            conteo[turno.codigo].total += 1;
        }
    });

    resumenTurnos.innerHTML = '';
    Object.values(conteo).forEach(item => {
        const box = document.createElement('div');
        box.className = 'bg-slate-800/70 border border-slate-700/70 rounded-xl p-3 flex items-center justify-between';
        box.innerHTML = `
            <span class="flex items-center gap-2 font-medium text-slate-200">
                <span class="w-3 h-3 rounded-full" style="background-color: ${item.colorHex}"></span>
                ${item.nombre}
            </span>
            <span class="text-lg font-bold text-white">${item.total}</span>
        `;
        resumenTurnos.appendChild(box);
    });

    const totalFeriados = Array.from(feriadosVisibles.keys()).filter(fecha =>
        modoVista === 'anual' || Number(fecha.split('-')[1]) === mesSeleccionado
    ).length;
    const boxFeriados = document.createElement('div');
    boxFeriados.className = 'bg-rose-950/50 border border-rose-800/60 rounded-xl p-3 flex items-center justify-between';
    boxFeriados.innerHTML = `
        <span class="flex items-center gap-2 font-medium text-rose-200">🎉 Feriados</span>
        <span class="text-lg font-bold text-white">${totalFeriados}</span>
    `;
    resumenTurnos.appendChild(boxFeriados);
}

async function cargarFeriados(anio) {
    try {
        const resp = await apiFetch(`${CTX_PATH}/api/feriados?desde=${anio}-01-01&hasta=${anio}-12-31`);
        if (!resp.ok) throw new Error(`Error HTTP ${resp.status}`);
        const datos = await resp.json();
        feriadosVisibles = new Map(datos.map(f => [normalizarFecha(f.fecha), Boolean(f.trabajado)]));
    } catch (err) {
        feriadosVisibles = new Map();
        setEstado(`Error al cargar los feriados: ${err.message}`, true);
    }
}

async function cargarCalendario() {
    anioSeleccionado = parseInt(inputAnio.value, 10) || new Date().getFullYear();
    mesSeleccionado = parseInt(selectMes.value, 10);
    await cargarFeriados(anioSeleccionado);

    const url = modoVista === 'mensual'
        ? `${CTX_PATH}/api/calendario/mensual?usuarioId=${USUARIO_ID}&anio=${anioSeleccionado}&mes=${mesSeleccionado}`
        : `${CTX_PATH}/api/calendario/anual?usuarioId=${USUARIO_ID}&anio=${anioSeleccionado}`;

    try {
        const resp = await apiFetch(url);
        if (!resp.ok) throw new Error(`Error HTTP ${resp.status}`);
        const dias = await resp.json();

        dias.forEach(d => {
            const turno = normalizarTurno(d.turno);
            if (turno && !tiposTurno.some(t => t.codigo === turno.codigo)) {
                tiposTurno.push(turno);
            }
        });

        contenedorCalendario.innerHTML = '';

        if (modoVista === 'mensual') {
            contenedorCalendario.appendChild(construirGrillaMes(anioSeleccionado, mesSeleccionado, dias, false));
            actualizarResumen(dias);
        } else {
            const gridAnual = document.createElement('div');
            gridAnual.className = 'grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4';

            for (let m = 1; m <= 12; m++) {
                const diasMes = dias.filter(d => parseInt(normalizarFecha(d.fecha).split('-')[1], 10) === m);
                gridAnual.appendChild(construirGrillaMes(anioSeleccionado, m, diasMes, true));
            }
            contenedorCalendario.appendChild(gridAnual);
            actualizarResumen(dias);
        }
    } catch (err) {
        setEstado(`Error al cargar el calendario: ${err.message}`, true);
    }
}

async function aplicarBucle() {
    const { desde, hasta } = rangoDelMesVisible();
    const anioFin = inputAnio.value;

    const mensaje = `Se tomará el patrón que marcaste en el calendario y se repetirá hasta el 31/12/${anioFin}.\n`
        + 'Los días sin marcar dentro del patrón quedan libres. Se limpian las exclusiones anteriores '
        + 'y se reconstruye el ciclo completo desde la primera fecha marcada.\n\n'
        + '¿Continuar?';
    if (!confirm(mensaje)) {
        return;
    }

    btnAplicarBucle.disabled = true;
    try {
        setEstado('Aplicando bucle...');
        const resp = await apiFetch(`${CTX_PATH}/api/calendario/bucle`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                usuarioId: USUARIO_ID,
                fechaInicio: desde,
                fechaFin: hasta
            })
        });

        const data = await resp.json();
        if (!resp.ok) throw new Error(data.error || `Error HTTP ${resp.status}`);

        setEstado(`✓ ${data.mensaje}: ${data.diasEscritos} día(s) escritos`);
        if (chkAutoBucle.checked) await guardarBucleAutomatico(desde, hasta);
        await cargarCalendario();
    } catch (err) {
        setEstado(`No se pudo aplicar el bucle: ${err.message}`, true);
    } finally {
        btnAplicarBucle.disabled = false;
    }
}

async function marcarPatron626262() {
    const { desde } = rangoDelMesVisible();

    btnPatron626262.disabled = true;
    try {
        setEstado('Marcando patrón 6-2-6-2-6-2...');
        const resp = await apiFetch(
            `${CTX_PATH}/api/calendario/patron-626262?usuarioId=${USUARIO_ID}&fechaInicio=${desde}`,
            { method: 'POST' }
        );
        const data = await resp.json();
        if (!resp.ok) throw new Error(data.error || `Error HTTP ${resp.status}`);

        setEstado(`✓ ${data.mensaje}: ${data.diasMarcados} día(s). Ciclo de 24 días cargado. Ahora tocá "Aplicar bucle".`);
        await cargarCalendario();
    } catch (err) {
        setEstado(`No se pudo marcar el patrón: ${err.message}`, true);
    } finally {
        btnPatron626262.disabled = false;
    }
}

async function borrarRango(anioCompleto = false) {
    const anio = Number(inputAnio.value) || new Date().getFullYear();
    const rango = rangoDelMesVisible();
    const desde = anioCompleto ? fechaIso(anio, 1, 1) : rango.desde;
    const hasta = anioCompleto ? fechaIso(anio, 12, 31) : rango.hasta;

    if (!desde || !hasta) {
        setEstado('Elegí el rango de fechas a borrar', true);
        return;
    }
    if (desde > hasta) {
        setEstado('La fecha "Desde" no puede ser posterior a "Hasta"', true);
        return;
    }

    const etiqueta = anioCompleto ? `todo el año ${anio}` : `el rango ${desde} → ${hasta}`;
    if (!confirm(`¿Borrar ${etiqueta}? Se eliminarán todos los turnos asignados en ese período.\n\nEsta acción no se puede deshacer.`)) {
        return;
    }

    const boton = anioCompleto ? btnBorrarAnio : btnBorrarRango;
    boton.disabled = true;
    try {
        setEstado(`Borrando ${etiqueta}...`);
        const resp = await apiFetch(
            `${CTX_PATH}/api/calendario/rango?usuarioId=${USUARIO_ID}&fechaInicio=${desde}&fechaFin=${hasta}&excluir=true`,
            { method: 'DELETE' }
        );
        const data = await resp.json();
        if (!resp.ok) throw new Error(data.error || `Error HTTP ${resp.status}`);

        setEstado(`✓ ${data.mensaje}: ${data.diasBorrados} día(s) borrados`);
        await cargarCalendario();
    } catch (err) {
        setEstado(`No se pudo borrar: ${err.message}`, true);
    } finally {
        boton.disabled = false;
    }
}

function abrirPopupTurno(fechaIso, celdaEl, turnoActual = null) {
    fechaPopupActual = fechaIso;
    celdaPopupActual = celdaEl;
    turnoPopupActual = turnoActual;
    const trabajado = feriadosVisibles.has(fechaIso) ? feriadosVisibles.get(fechaIso) : null;
    feriadoPopupActual = trabajado === null ? null : { trabajado };
    const detalleFeriado = trabajado === null
        ? ''
        : (trabajado ? ' · 🎉 Feriado trabajado' : ' · 🏖️ Feriado no trabajado');
    popupFecha.textContent = `Fecha: ${fechaIso}${detalleFeriado}`;
    popupFeriadoTrabajado.classList.toggle('marcado', trabajado === true);
    popupFeriadoNoTrabajado.classList.toggle('marcado', trabajado === false);
    popupQuitarFeriado.classList.toggle('hidden', feriadoPopupActual === null);

    popupOpciones.innerHTML = '';
    tiposTurno.forEach(t => {
        const esActual = turnoActual && t.codigo === turnoActual.codigo;
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = esActual ? 'popup-opcion seleccionada' : 'popup-opcion';
        btn.innerHTML = `<span class="punto" style="background-color: ${t.colorHex}"></span>
                         <span>${t.nombre} (${t.codigo})</span>${esActual ? '<span class="ml-auto text-slate-400 text-xs">actual</span>' : ''}`;
        btn.onclick = async () => {
            const fechaElegida = fechaPopupActual;
            const celdaElegida = celdaPopupActual;
            cerrarPopupTurno();
            await asignarTurnoDia(fechaElegida, celdaElegida, t.id);
        };
        popupOpciones.appendChild(btn);
    });

    popupTurno.classList.remove('hidden');
}

function cerrarPopupTurno() {
    popupTurno.classList.add('hidden');
    fechaPopupActual = null;
    celdaPopupActual = null;
    turnoPopupActual = null;
    feriadoPopupActual = null;
}

async function quitarTurno() {
    if (!fechaPopupActual) return;
    const fecha = fechaPopupActual;
    const celda = celdaPopupActual;
    cerrarPopupTurno();
    try {
        setEstado(`Quitando turno de ${fecha}...`);
        const resp = await apiFetch(
            `${CTX_PATH}/api/calendario/rango?usuarioId=${USUARIO_ID}&fechaInicio=${fecha}&fechaFin=${fecha}&excluir=true`,
            { method: 'DELETE' }
        );
        const data = await resp.json();
        if (!resp.ok) throw new Error(data.error || `Error HTTP ${resp.status}`);

        pintarCelda(celda, null);
        setEstado(`✓ Turno quitado de ${fecha}`);
        await cargarCalendario();
    } catch (err) {
        setEstado(`No se pudo quitar el turno: ${err.message}`, true);
    }
}

async function marcarFeriado(trabajado, quitar = false) {
    if (!fechaPopupActual) return;
    const fecha = fechaPopupActual;
    cerrarPopupTurno();

    const botones = [popupFeriadoTrabajado, popupFeriadoNoTrabajado, popupQuitarFeriado];
    botones.forEach(b => { b.disabled = true; });
    try {
        setEstado(`${quitar ? 'Quitando' : 'Marcando'} feriado ${fecha}...`);
        const url = quitar
            ? `${CTX_PATH}/api/feriados?fecha=${fecha}`
            : `${CTX_PATH}/api/feriados?fecha=${fecha}&usuarioId=${USUARIO_ID}&trabajado=${trabajado}`;
        const resp = await apiFetch(url, { method: quitar ? 'DELETE' : 'POST' });
        const data = await resp.json();
        if (!resp.ok) throw new Error(data.error || `Error HTTP ${resp.status}`);

        if (quitar) {
            setEstado(`✓ Feriado quitado el ${fecha}`);
        } else if (trabajado) {
            setEstado(`✓ Feriado trabajado el ${fecha}. El turno se mantuvo.`);
        } else {
            setEstado(`✓ Feriado no trabajado el ${fecha}. El turno pasó a Libre.`);
        }
        await cargarCalendario();
    } catch (err) {
        setEstado(`No se pudo actualizar el feriado: ${err.message}`, true);
    } finally {
        botones.forEach(b => { b.disabled = false; });
    }
}

async function guardarBucleAutomatico() {
    const rango = rangoDelMesVisible();
    const fechaInicio = rango.desde;
    const fechaFin = rango.hasta;
    chkAutoBucle.disabled = true;
    try {
        setEstado('Guardando bucle automático...');
        const resp = await apiFetch(`${CTX_PATH}/api/calendario/bucle/guardar`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                usuarioId: USUARIO_ID,
                fechaInicio: fechaInicio,
                fechaFin: fechaFin
            })
        });
        const data = await resp.json();
        if (!resp.ok) throw new Error(data.error || `Error HTTP ${resp.status}`);

        setEstado(`✓ Bucle automático guardado (ciclo de ${data.longitud} días)`);
        await activarBucleAutomatico(true);
    } catch (err) {
        setEstado(`No se pudo guardar el bucle: ${err.message}`, true);
    } finally {
        chkAutoBucle.disabled = false;
    }
}

async function activarBucleAutomatico(activo) {
    try {
        const resp = await apiFetch(`${CTX_PATH}/api/calendario/bucle/activar?usuarioId=${USUARIO_ID}&activo=${activo}`, {
            method: 'POST'
        });
        const data = await resp.json();
        if (!resp.ok) throw new Error(data.error || `Error HTTP ${resp.status}`);
        if (activo) setEstado('♾️ Bucle automático ACTIVO');
        chkAutoBucle.checked = activo;
    } catch (err) {
        setEstado(`No se pudo cambiar el bucle: ${err.message}`, true);
    }
}

async function consultarEstadoBucle() {
    try {
        const resp = await apiFetch(`${CTX_PATH}/api/calendario/bucle/config?usuarioId=${USUARIO_ID}`);
        const data = await resp.json();
        chkAutoBucle.checked = Boolean(data.configurado && data.activo);
    } catch (err) {
        chkAutoBucle.checked = false;
    }
}

async function eliminarBucle() {
    if (!confirm('¿Eliminar el bucle y sus turnos?\n\n'
        + 'Se borra el patrón guardado, el estado automático, las fechas excluidas '
        + 'y TODOS los turnos desde el inicio del ciclo en adelante '
        + '(los que generó el bucle y los que hayas puesto a mano).\n\n'
        + 'Los feriados no se tocan. Esta acción no se puede deshacer.')) {
        return;
    }

    btnEliminarBucle.disabled = true;
    try {
        setEstado('Eliminando el bucle y sus turnos...');
        const resp = await apiFetch(
            `${CTX_PATH}/api/calendario/bucle/config?usuarioId=${USUARIO_ID}&borrarTurnos=true`,
            { method: 'DELETE' }
        );
        const data = await resp.json();
        if (!resp.ok) throw new Error(data.error || `Error HTTP ${resp.status}`);

        chkAutoBucle.checked = false;
        setEstado(`✓ ${data.mensaje}: ${data.turnosBorrados} turno(s) borrados`);
        await cargarCalendario();
    } catch (err) {
        setEstado(`No se pudo eliminar el bucle: ${err.message}`, true);
    } finally {
        btnEliminarBucle.disabled = false;
    }
}

popupCerrar.addEventListener('click', cerrarPopupTurno);
popupQuitar.addEventListener('click', quitarTurno);
popupFeriadoTrabajado.addEventListener('click', () => marcarFeriado(true));
popupFeriadoNoTrabajado.addEventListener('click', () => marcarFeriado(false));
popupQuitarFeriado.addEventListener('click', () => marcarFeriado(false, true));
popupTurno.addEventListener('click', (e) => {
    if (e.target === popupTurno) cerrarPopupTurno();
});
document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && !popupTurno.classList.contains('hidden')) cerrarPopupTurno();
});
chkAutoBucle.addEventListener('change', async () => {
    if (chkAutoBucle.checked) {
        await guardarBucleAutomatico();
        await cargarCalendario();
    } else {
        await activarBucleAutomatico(false);
    }
});

btnBorrarAnio.addEventListener('click', () => borrarRango(true));
btnBorrarRango.addEventListener('click', () => borrarRango(false));
btnPatron626262.addEventListener('click', marcarPatron626262);
btnAplicarBucle.addEventListener('click', aplicarBucle);
btnEliminarBucle.addEventListener('click', eliminarBucle);
selectMes.addEventListener('change', cargarCalendario);
inputAnio.addEventListener('change', cargarCalendario);

document.getElementById('btnAnterior').addEventListener('click', () => {
    if (modoVista === 'mensual') {
        mesSeleccionado -= 1;
        if (mesSeleccionado < 1) {
            mesSeleccionado = 12;
            anioSeleccionado -= 1;
            inputAnio.value = anioSeleccionado;
        }
        selectMes.value = mesSeleccionado;
    } else {
        anioSeleccionado -= 1;
        inputAnio.value = anioSeleccionado;
    }
    cargarCalendario();
});

document.getElementById('btnSiguiente').addEventListener('click', () => {
    if (modoVista === 'mensual') {
        mesSeleccionado += 1;
        if (mesSeleccionado > 12) {
            mesSeleccionado = 1;
            anioSeleccionado += 1;
            inputAnio.value = anioSeleccionado;
        }
        selectMes.value = mesSeleccionado;
    } else {
        anioSeleccionado += 1;
        inputAnio.value = anioSeleccionado;
    }
    cargarCalendario();
});

btnVistaMensual.addEventListener('click', () => {
    modoVista = 'mensual';
    btnVistaMensual.classList.add('activa');
    btnVistaAnual.classList.remove('activa');
    cargarCalendario();
});

btnVistaAnual.addEventListener('click', () => {
    modoVista = 'anual';
    btnVistaAnual.classList.add('activa');
    btnVistaMensual.classList.remove('activa');
    cargarCalendario();
});

(async () => {
    await cargarTiposTurno();
    await consultarEstadoBucle();
    await cargarCalendario();
})();
