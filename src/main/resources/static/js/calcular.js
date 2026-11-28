const bodyEl = document.getElementById('app-body');
const CTX_PATH = (bodyEl.dataset.ctx || '/').replace(/\/$/, '');
const USUARIO_ID = Number(bodyEl.dataset.usuarioId) || 1;
const CSRF_TOKEN = bodyEl.dataset.csrf || '';

async function apiFetch(url, options = {}) {
    const metodo = (options.method || 'GET').toUpperCase();
    const headers = { ...(options.headers || {}) };
    if (!['GET', 'HEAD'].includes(metodo) && CSRF_TOKEN) {
        headers['X-CSRF-TOKEN'] = CSRF_TOKEN;
    }
    return fetch(url, { ...options, headers, credentials: 'same-origin' });
}

const btnCalcular = document.getElementById('btnCalcular');
const mensajeCalcular = document.getElementById('mensajeCalcular');
const sinResultado = document.getElementById('sinResultado');
const resultado = document.getElementById('resultado');
const listaFeriados = document.getElementById('listaFeriados');
const detalleFeriados = document.getElementById('detalleFeriados');

let feriadosDelPeriodo = [];
let horasFeriadoEditadasManualmente = false;

function valor(id) {
    return document.getElementById(id).value;
}

function dinero(valorNumerico) {
    return new Intl.NumberFormat('es-AR', {
        style: 'currency',
        currency: 'ARS',
        minimumFractionDigits: 2
    }).format(Number(valorNumerico));
}

function fila(etiqueta, valorTexto, clase = '') {
    const div = document.createElement('div');
    div.className = 'fila-detalle';
    div.innerHTML = `<span class="text-slate-400">${etiqueta}</span>
                     <span class="font-semibold ${clase}">${valorTexto}</span>`;
    return div;
}

function fechaIso(valorFecha) {
    if (Array.isArray(valorFecha)) {
        const [anio, mes, dia] = valorFecha;
        return `${anio}-${String(mes).padStart(2, '0')}-${String(dia).padStart(2, '0')}`;
    }
    return String(valorFecha).substring(0, 10);
}

function fechaCorta(iso) {
    return new Date(`${iso}T00:00:00`).toLocaleDateString('es-AR', {
        day: '2-digit', month: 'short', year: 'numeric'
    });
}

async function cargarFeriados() {
    const desde = valor('fechaInicio');
    const hasta = valor('fechaFin');
    if (!desde || !hasta || desde > hasta) {
        feriadosDelPeriodo = [];
        listaFeriados.innerHTML = '<p class="text-slate-500">Elegí un rango válido para ver los feriados.</p>';
        return;
    }

    try {
        const resp = await apiFetch(`${CTX_PATH}/api/feriados?desde=${desde}&hasta=${hasta}`);
        if (!resp.ok) throw new Error(`Error HTTP ${resp.status}`);
        feriadosDelPeriodo = await resp.json();

        // Cada feriado marcado aporta 8 hs. Se precarga el total, pero el usuario puede cambiarlo.
        if (!horasFeriadoEditadasManualmente) {
            document.getElementById('horasFeriado').value = String(feriadosDelPeriodo.length * 8);
        }

        listaFeriados.innerHTML = '';
        if (feriadosDelPeriodo.length === 0) {
            listaFeriados.innerHTML = '<p class="text-slate-500">No hay feriados marcados en el rango.</p>';
            return;
        }

        feriadosDelPeriodo.forEach(f => {
            const iso = fechaIso(f.fecha);
            const filaFeriado = document.createElement('div');
            filaFeriado.className = 'lista-feriado';

            const etiqueta = document.createElement('span');
            const tipo = f.trabajado ? 'trabajado' : 'no trabajado';
            etiqueta.textContent = `🎉 ${fechaCorta(iso)} · ${tipo}${f.descripcion ? ` · ${f.descripcion}` : ''}`;

            filaFeriado.appendChild(etiqueta);
            listaFeriados.appendChild(filaFeriado);
        });
    } catch (err) {
        feriadosDelPeriodo = [];
        listaFeriados.innerHTML = `<p class="text-rose-400">No se pudieron cargar los feriados: ${err.message}</p>`;
    }
}

btnCalcular.addEventListener('click', async () => {
    const payload = {
        usuarioId: USUARIO_ID,
        fechaInicio: valor('fechaInicio'),
        fechaFin: valor('fechaFin'),
        valorHora: Number(valor('valorHora')),
        antiguedadAnios: Number(valor('antiguedad')),
        porcentajeNocturnidad: Number(valor('porcentajeNocturnidad')),
        descuentoPorcentaje: Number(valor('descuento')),
        bonoAdicional: Number(valor('bono')),
        horasFeriado: Number(valor('horasFeriado'))
    };

    if (!payload.fechaInicio || !payload.fechaFin) {
        mensajeCalcular.textContent = 'Elegí el rango de fechas';
        mensajeCalcular.className = 'estado-mensaje error';
        return;
    }
    if (payload.fechaInicio > payload.fechaFin) {
        mensajeCalcular.textContent = 'La fecha "Desde" no puede ser posterior a "Hasta"';
        mensajeCalcular.className = 'estado-mensaje error';
        return;
    }

    btnCalcular.disabled = true;
    mensajeCalcular.textContent = 'Calculando...';
    mensajeCalcular.className = 'estado-mensaje';

    try {
        const resp = await apiFetch(`${CTX_PATH}/api/sueldo/calcular`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const data = await resp.json();
        if (!resp.ok) throw new Error(data.error || `Error HTTP ${resp.status}`);

        document.getElementById('resBruto').textContent = dinero(data.sueldoBruto);
        document.getElementById('resNeto').textContent = dinero(data.sueldoNeto);

        const detalle = document.getElementById('detalleCalculo');
        detalle.innerHTML = '';
        detalle.appendChild(fila('Días del período', data.diasCalculados));
        detalle.appendChild(fila('Días laborales', data.diasLaborales));
        detalle.appendChild(fila('Días feriados', data.diasFeriados));
        detalle.appendChild(fila('Horas totales', data.horasTotales));
        detalle.appendChild(fila('Horas nocturnas', data.horasNocturnas));
        detalle.appendChild(fila('Valor hora', dinero(data.valorHoraFinal)));
        detalle.appendChild(fila('Valor hora nocturno', dinero(data.valorHoraNocturno)));
        detalle.appendChild(fila('Subtotal turnos', dinero(data.subtotalTurnos)));
        detalle.appendChild(fila(`Horas feriado (${data.horasFeriado} hs)`,
                                 dinero(data.pagoFeriado), 'text-rose-300'));
        detalle.appendChild(fila('Subtotal turnos + feriado', dinero(data.subtotalConFeriado)));
        detalle.appendChild(fila(`Antigüedad (1% × ${valor('antiguedad')} año(s))`, dinero(data.adicionalAntiguedad)));
        detalle.appendChild(fila('Bono adicional', dinero(data.bonoAdicional)));
        detalle.appendChild(fila('Descuento', `− ${dinero(data.descuento)}`, 'text-rose-400'));

        detalleFeriados.innerHTML = '';
        if (feriadosDelPeriodo.length === 0) {
            detalleFeriados.appendChild(fila('Sin feriados marcados en el rango', '—'));
        } else {
            feriadosDelPeriodo.forEach(f => {
                detalleFeriados.appendChild(fila(
                    `🎉 ${fechaCorta(fechaIso(f.fecha))} · ${f.trabajado ? 'trabajado' : 'no trabajado'}`,
                    'incluido en horas feriado'
                ));
            });
        }

        const turnos = document.getElementById('detalleTurnos');
        turnos.innerHTML = '';
        if (data.detalle.length === 0) {
            turnos.appendChild(fila('Sin turnos marcados en el rango', '—'));
        } else {
            data.detalle.forEach(t => {
                turnos.appendChild(fila(
                    `${t.nombre} (${t.codigo}) · ${t.dias} día(s)`,
                    `${t.horas} hs`
                ));
            });
        }

        sinResultado.classList.add('hidden');
        resultado.classList.remove('hidden');
        mensajeCalcular.textContent = '✓ Cálculo realizado';
    } catch (err) {
        mensajeCalcular.textContent = `No se pudo calcular: ${err.message}`;
        mensajeCalcular.className = 'estado-mensaje error';
    } finally {
        btnCalcular.disabled = false;
    }
});

document.getElementById('horasFeriado').addEventListener('input', () => {
    horasFeriadoEditadasManualmente = true;
});
document.getElementById('fechaInicio').addEventListener('change', cargarFeriados);
document.getElementById('fechaFin').addEventListener('change', cargarFeriados);

cargarFeriados();
