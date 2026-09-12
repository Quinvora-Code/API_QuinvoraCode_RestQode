/* =====================================================================
 *  Caja: apertura, ingresos/egresos, arqueo de cierre e historial.
 * ===================================================================== */

let cajaResumenActual = null;
let paginadorTurnosCaja = null;

const solesCaja = (v) => `S/ ${Number(v || 0).toFixed(2)}`;

function initCaja() {
    if (!document.getElementById('tablaTurnosCaja')) return;

    paginadorTurnosCaja = TablaPaginada.crear({
        tabla: 'tablaTurnosCaja',
        etiqueta: 'turnos',
        mensajeVacio: 'Todavía no hay turnos de caja registrados.',
        iconoVacio: 'bi-safe',
        filasMinimas: 6,
        url: ({ page, size }) => `/api/caja/turnos?page=${page}&size=${size}`,
        render: filaTurnoCaja
    });

    cargarCajaActual();
    paginadorTurnosCaja.cargar();
}

async function cargarCajaActual() {
    try {
        const res = await fetch('/api/caja/actual');
        cajaResumenActual = await res.json();
    } catch (error) {
        cajaResumenActual = { abierta: false };
    }

    const abierta = cajaResumenActual.abierta === true;
    document.getElementById('cajaCerrada').classList.toggle('d-none', abierta);
    document.getElementById('cajaAbierta').classList.toggle('d-none', !abierta);

    document.getElementById('cajaAcciones').innerHTML = abierta ? `
        <button class="btn btn-outline-success btn-icon" onclick="abrirMovimientoCaja('INGRESO')"><i class="bi bi-plus-circle me-2"></i>Ingreso</button>
        <button class="btn btn-outline-warning btn-icon" onclick="abrirMovimientoCaja('EGRESO')"><i class="bi bi-dash-circle me-2"></i>Egreso</button>
        <button class="btn btn-danger btn-icon" onclick="abrirCierreCaja()"><i class="bi bi-lock me-2"></i>Cerrar caja</button>` : '';

    if (abierta) pintarCajaAbierta(cajaResumenActual);
}

function pintarCajaAbierta(r) {
    document.getElementById('cajaKpiInicial').textContent = solesCaja(r.montoInicial);
    document.getElementById('cajaKpiCobrado').textContent = solesCaja(r.totalCobrado);
    document.getElementById('cajaKpiMovimientos').textContent = solesCaja(Number(r.ingresosManuales || 0) - Number(r.egresosManuales || 0));
    document.getElementById('cajaKpiEsperado').textContent = solesCaja(r.efectivoEsperado);

    document.getElementById('cajaPorMetodo').innerHTML = (r.porMetodo || []).length
        ? r.porMetodo.map(m => `<tr><td>${m.metodo}</td><td class="text-center">${m.operaciones}</td><td class="text-end fw-semibold">${solesCaja(m.monto)}</td></tr>`).join('')
        : '<tr><td colspan="3" class="text-muted text-center">Aún no hay cobros en este turno.</td></tr>';

    document.getElementById('cajaMovimientos').innerHTML = (r.movimientos || []).length
        ? r.movimientos.map(m => `
            <tr>
                <td>${new Date(m.fecha).toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit' })}</td>
                <td><span class="badge ${m.tipo === 'INGRESO' ? 'badge-soft-success' : 'badge-soft-danger'}">${m.tipo}</span></td>
                <td>${escaparCaja(m.concepto)}</td>
                <td>${escaparCaja(m.usuario || '')}</td>
                <td class="text-end fw-semibold">${solesCaja(m.monto)}</td>
            </tr>`).join('')
        : '<tr><td colspan="5" class="text-muted text-center">Sin movimientos manuales.</td></tr>';
}

async function abrirCaja() {
    await enviarCaja('/api/caja/abrir', {
        montoInicial: document.getElementById('cajaMontoInicial').value,
        observacion: document.getElementById('cajaObservacionApertura').value
    }, 'Caja abierta');
}

function abrirMovimientoCaja(tipo) {
    document.getElementById('movCajaTipo').value = tipo;
    document.getElementById('tituloMovimientoCaja').textContent = tipo === 'INGRESO' ? 'Registrar ingreso' : 'Registrar egreso';
    document.getElementById('movCajaConcepto').value = '';
    document.getElementById('movCajaMonto').value = '';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('modalMovimientoCaja')).show();
}

async function guardarMovimientoCaja() {
    const ok = await enviarCaja('/api/caja/movimientos', {
        tipo: document.getElementById('movCajaTipo').value,
        concepto: document.getElementById('movCajaConcepto').value,
        monto: document.getElementById('movCajaMonto').value
    }, 'Movimiento registrado');
    if (ok) bootstrap.Modal.getInstance(document.getElementById('modalMovimientoCaja'))?.hide();
}

function abrirCierreCaja() {
    document.getElementById('cierreEsperado').textContent = Number(cajaResumenActual.efectivoEsperado || 0).toFixed(2);
    document.getElementById('cierreContado').value = '';
    document.getElementById('cierreObservacion').value = '';
    previsualizarDiferencia();
    bootstrap.Modal.getOrCreateInstance(document.getElementById('modalCierreCaja')).show();
}

function previsualizarDiferencia() {
    const contado = Number(document.getElementById('cierreContado').value || 0);
    const diferencia = contado - Number(cajaResumenActual?.efectivoEsperado || 0);
    const etiqueta = document.getElementById('cierreDiferencia');
    etiqueta.textContent = `${diferencia >= 0 ? '+' : '-'} S/ ${Math.abs(diferencia).toFixed(2)}`;
    etiqueta.className = Math.abs(diferencia) < 0.005 ? 'text-success' : 'text-danger';
}

async function cerrarCaja() {
    const confirmacion = await Swal.fire({
        title: '¿Cerrar la caja?', text: 'Ya no se podrán registrar cobros en este turno.',
        icon: 'warning', showCancelButton: true, confirmButtonText: 'Sí, cerrar', cancelButtonText: 'Cancelar', confirmButtonColor: '#dc2626'
    });
    if (!confirmacion.isConfirmed) return;

    const ok = await enviarCaja('/api/caja/cerrar', {
        montoContado: document.getElementById('cierreContado').value,
        observacion: document.getElementById('cierreObservacion').value
    }, 'Caja cerrada');
    if (ok) bootstrap.Modal.getInstance(document.getElementById('modalCierreCaja'))?.hide();
}

async function enviarCaja(url, cuerpo, mensajeExito) {
    try {
        const res = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(cuerpo) });
        const texto = await res.text();
        if (!res.ok) throw new Error(texto || 'No se pudo completar la operación.');
        Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: mensajeExito, showConfirmButton: false, timer: 1600 });
        await cargarCajaActual();
        paginadorTurnosCaja?.recargar();
        return true;
    } catch (error) {
        Swal.fire({ icon: 'error', title: 'Caja', text: error.message, confirmButtonColor: '#7a1c1c' });
        return false;
    }
}

function filaTurnoCaja(t) {
    const fecha = (v) => v ? new Date(v).toLocaleString('es-PE', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' }) : '-';
    const diferencia = t.diferencia == null ? '-' : `<span class="${Math.abs(Number(t.diferencia)) < 0.005 ? 'text-success' : 'text-danger'} fw-semibold">${solesCaja(t.diferencia)}</span>`;
    return `
        <tr>
            <td class="fw-bold text-muted">#${t.id}</td>
            <td>${fecha(t.fechaApertura)}</td>
            <td>${fecha(t.fechaCierre)}</td>
            <td title="${escaparCaja(t.usuarioApertura || '')}">${escaparCaja(t.usuarioApertura || '-')}</td>
            <td>${solesCaja(t.montoInicial)}</td>
            <td class="fw-semibold">${solesCaja(t.totalCobrado)}</td>
            <td>${t.efectivoEsperado == null ? '-' : solesCaja(t.efectivoEsperado)}</td>
            <td>${t.montoContado == null ? '-' : solesCaja(t.montoContado)}</td>
            <td class="td-ancho-auto">${diferencia}</td>
            <td class="td-ancho-auto"><span class="badge ${t.estado === 'ABIERTA' ? 'badge-soft-success' : 'badge-tipo-postre'}">${t.estado}</span></td>
            <td class="td-acciones"><button class="btn btn-sm btn-outline-primary" onclick="verTurnoCaja(${t.id})"><i class="bi bi-eye"></i></button></td>
        </tr>`;
}

async function verTurnoCaja(id) {
    try {
        const r = await (await fetch(`/api/caja/turnos/${id}`)).json();
        document.getElementById('detalleTurnoId').textContent = `#${r.id}`;
        document.getElementById('detalleTurnoCuerpo').innerHTML = `
            <div class="row g-2 mb-3 small">
                <div class="col-md-6">Abrió: <b>${escaparCaja(r.usuarioApertura || '-')}</b> · ${new Date(r.fechaApertura).toLocaleString('es-PE')}</div>
                <div class="col-md-6">Cerró: <b>${escaparCaja(r.usuarioCierre || '-')}</b> · ${r.fechaCierre ? new Date(r.fechaCierre).toLocaleString('es-PE') : 'En curso'}</div>
            </div>
            <table class="table table-sm">
                <tr><td>Fondo inicial</td><td class="text-end">${solesCaja(r.montoInicial)}</td></tr>
                <tr><td>Cobrado total</td><td class="text-end">${solesCaja(r.totalCobrado)}</td></tr>
                <tr><td>Ingresos manuales</td><td class="text-end">${solesCaja(r.ingresosManuales)}</td></tr>
                <tr><td>Egresos manuales</td><td class="text-end">${solesCaja(r.egresosManuales)}</td></tr>
                <tr><td><b>Efectivo esperado</b></td><td class="text-end"><b>${solesCaja(r.efectivoEsperado)}</b></td></tr>
                <tr><td>Efectivo contado</td><td class="text-end">${r.montoContado == null ? '-' : solesCaja(r.montoContado)}</td></tr>
                <tr><td><b>Diferencia</b></td><td class="text-end"><b>${r.diferencia == null ? '-' : solesCaja(r.diferencia)}</b></td></tr>
            </table>
            <h6 class="fw-bold">Por medio de pago</h6>
            <ul class="mb-2">${(r.porMetodo || []).map(m => `<li>${m.metodo}: ${solesCaja(m.monto)} (${m.operaciones})</li>`).join('') || '<li class="text-muted">Sin cobros</li>'}</ul>
            ${r.observacion ? `<p class="text-muted mb-0">Observación: ${escaparCaja(r.observacion)}</p>` : ''}`;
        bootstrap.Modal.getOrCreateInstance(document.getElementById('modalDetalleTurno')).show();
    } catch (error) {
        Swal.fire({ icon: 'error', title: 'No se pudo cargar el turno', text: error.message });
    }
}

function escaparCaja(texto) {
    return String(texto ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
