/* =====================================================================
 *  Configuracion: empresa, sedes, parametros y series de comprobante.
 * ===================================================================== */

let sedesConfig = [];
let seriesConfig = [];
let almacenesConfig = [];

const ETIQUETA_GRUPO = { GENERAL: 'General', COCINA: 'Cocina', INVENTARIO: 'Inventario', CAJA: 'Caja', SEGURIDAD: 'Seguridad', COMPROBANTES: 'Comprobantes' };

async function initConfiguracion() {
    if (!document.getElementById('tablaParametros')) return;
    almacenesConfig = await fetch('/api/almacenes').then(r => r.ok ? r.json() : []).catch(() => []);
    cargarEmpresa();
    await cargarSedes();
    cargarParametros();
    cargarSeries();
}

// ---------------- empresa ----------------

async function cargarEmpresa() {
    const e = await (await fetch('/api/configuracion/empresa')).json();
    document.getElementById('empresaRazonSocial').value = e.razonSocial || '';
    document.getElementById('empresaNombreComercial').value = e.nombreComercial || '';
    document.getElementById('empresaRuc').value = e.ruc || '';
    document.getElementById('empresaDireccion').value = e.direccion || '';
    document.getElementById('empresaTelefono').value = e.telefono || '';
    document.getElementById('empresaCorreo').value = e.correo || '';
    document.getElementById('empresaMoneda').value = e.moneda || 'PEN';
}

async function guardarEmpresa() {
    await enviarConfig('/api/configuracion/empresa', 'PUT', {
        razonSocial: document.getElementById('empresaRazonSocial').value,
        nombreComercial: document.getElementById('empresaNombreComercial').value,
        ruc: document.getElementById('empresaRuc').value,
        direccion: document.getElementById('empresaDireccion').value,
        telefono: document.getElementById('empresaTelefono').value,
        correo: document.getElementById('empresaCorreo').value
    });
}

// ---------------- sedes ----------------

async function cargarSedes() {
    sedesConfig = await (await fetch('/api/configuracion/sedes')).json();
    document.getElementById('tablaSedes').innerHTML = sedesConfig.map(s => `
        <tr>
            <td class="text-muted fw-bold">#${s.id}</td>
            <td class="fw-semibold">${escaparConfig(s.nombre)}</td>
            <td>${escaparConfig(s.direccion || '-')}</td>
            <td>${escaparConfig(s.telefono || '-')}</td>
            <td><span class="badge ${s.activo ? 'badge-soft-success' : 'badge-soft-danger'}">${s.activo ? 'Activa' : 'Inactiva'}</span></td>
            <td><button class="btn btn-sm btn-outline-primary" onclick="editarSede(${s.id})"><i class="bi bi-pencil-square"></i></button></td>
        </tr>`).join('');
}

function abrirModalSede() {
    ['sedeId', 'sedeNombre', 'sedeDireccion', 'sedeTelefono'].forEach(id => document.getElementById(id).value = '');
    document.getElementById('sedeActivo').value = 'true';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('modalSede')).show();
}

function editarSede(id) {
    const s = sedesConfig.find(x => x.id === id);
    abrirModalSede();
    document.getElementById('sedeId').value = s.id;
    document.getElementById('sedeNombre').value = s.nombre || '';
    document.getElementById('sedeDireccion').value = s.direccion || '';
    document.getElementById('sedeTelefono').value = s.telefono || '';
    document.getElementById('sedeActivo').value = String(s.activo);
}

async function guardarSede() {
    const id = document.getElementById('sedeId').value;
    const ok = await enviarConfig('/api/configuracion/sedes', 'POST', {
        id: id ? Number(id) : null,
        nombre: document.getElementById('sedeNombre').value,
        direccion: document.getElementById('sedeDireccion').value,
        telefono: document.getElementById('sedeTelefono').value,
        activo: document.getElementById('sedeActivo').value === 'true'
    });
    if (ok) {
        bootstrap.Modal.getInstance(document.getElementById('modalSede'))?.hide();
        cargarSedes();
    }
}

// ---------------- parametros ----------------

async function cargarParametros() {
    const parametros = await (await fetch('/api/configuracion/parametros')).json();
    document.getElementById('tablaParametros').innerHTML = parametros.map(p => `
        <tr>
            <td><span class="badge badge-tipo-postre">${ETIQUETA_GRUPO[p.grupo] || p.grupo}</span></td>
            <td>
                <div class="fw-semibold">${escaparConfig(p.descripcion || p.clave)}</div>
                <small class="text-muted">${escaparConfig(p.clave)}</small>
            </td>
            <td>${controlParametro(p)}</td>
            <td class="text-end">${p.editable ? `<button class="btn btn-sm btn-primary" onclick="guardarParametro('${p.clave}')">Guardar</button>` : ''}</td>
        </tr>`).join('');
}

function controlParametro(p) {
    const id = `param_${p.clave.replace(/\./g, '_')}`;
    const deshabilitado = p.editable ? '' : 'disabled';

    if (p.clave === 'inventario.almacen_restaurante_id') {
        return `<select id="${id}" class="form-select" ${deshabilitado}>
            <option value="">Sin almacén asignado</option>
            ${almacenesConfig.map(a => `<option value="${a.id}" ${String(a.id) === String(p.valor) ? 'selected' : ''}>${escaparConfig(a.nombre)}</option>`).join('')}
        </select>`;
    }
    if (p.clave === 'comprobantes.tipo_por_defecto') {
        return `<select id="${id}" class="form-select" ${deshabilitado}>
            ${['TICKET', 'BOLETA', 'FACTURA'].map(t => `<option value="${t}" ${t === p.valor ? 'selected' : ''}>${t}</option>`).join('')}
        </select>`;
    }
    if (p.tipo === 'BOOLEANO') {
        return `<div class="form-check form-switch"><input id="${id}" class="form-check-input" type="checkbox" ${p.valor === 'true' ? 'checked' : ''} ${deshabilitado}></div>`;
    }
    if (p.tipo === 'NUMERO') {
        return `<input id="${id}" type="number" class="form-control" value="${escaparConfig(p.valor || '')}" ${deshabilitado}>`;
    }
    return `<input id="${id}" class="form-control" value="${escaparConfig(p.valor || '')}" ${deshabilitado}>`;
}

async function guardarParametro(clave) {
    const control = document.getElementById(`param_${clave.replace(/\./g, '_')}`);
    const valor = control.type === 'checkbox' ? String(control.checked) : control.value;
    await enviarConfig(`/api/configuracion/parametros/${clave}`, 'PUT', { valor });
}

// ---------------- series ----------------

async function cargarSeries() {
    seriesConfig = await (await fetch('/api/configuracion/series')).json();
    document.getElementById('tablaSeries').innerHTML = seriesConfig.map(s => {
        const sede = sedesConfig.find(x => x.id === s.sedeId);
        const siguiente = `${s.serie}-${String(s.ultimoCorrelativo + 1).padStart(8, '0')}`;
        return `
        <tr>
            <td class="fw-bold">${escaparConfig(s.serie)}</td>
            <td>${s.tipo}</td>
            <td>${escaparConfig(sede ? sede.nombre : '#' + s.sedeId)}</td>
            <td>${s.ultimoCorrelativo}</td>
            <td class="text-muted">${siguiente}</td>
            <td><span class="badge ${s.activo ? 'badge-soft-success' : 'badge-soft-danger'}">${s.activo ? 'Activa' : 'Inactiva'}</span></td>
            <td><button class="btn btn-sm btn-outline-primary" onclick="editarSerie(${s.id})"><i class="bi bi-pencil-square"></i></button></td>
        </tr>`;
    }).join('');
}

function abrirModalSerie() {
    document.getElementById('serieSede').innerHTML = sedesConfig.map(s => `<option value="${s.id}">${escaparConfig(s.nombre)}</option>`).join('');
    document.getElementById('serieId').value = '';
    document.getElementById('serieCodigo').value = '';
    document.getElementById('serieTipo').value = 'BOLETA';
    document.getElementById('serieActivo').value = 'true';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('modalSerie')).show();
}

function editarSerie(id) {
    const s = seriesConfig.find(x => x.id === id);
    abrirModalSerie();
    document.getElementById('serieId').value = s.id;
    document.getElementById('serieCodigo').value = s.serie;
    document.getElementById('serieTipo').value = s.tipo;
    document.getElementById('serieSede').value = s.sedeId;
    document.getElementById('serieActivo').value = String(s.activo);
}

async function guardarSerie() {
    const id = document.getElementById('serieId').value;
    const ok = await enviarConfig('/api/configuracion/series', 'POST', {
        id: id ? Number(id) : null,
        serie: document.getElementById('serieCodigo').value,
        tipo: document.getElementById('serieTipo').value,
        sedeId: Number(document.getElementById('serieSede').value),
        activo: document.getElementById('serieActivo').value === 'true'
    });
    if (ok) {
        bootstrap.Modal.getInstance(document.getElementById('modalSerie'))?.hide();
        cargarSeries();
    }
}

// ---------------- utilidades ----------------

async function enviarConfig(url, metodo, cuerpo) {
    try {
        const res = await fetch(url, { method: metodo, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(cuerpo) });
        const texto = await res.text();
        if (!res.ok) throw new Error(texto);
        Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: 'Cambios guardados', showConfirmButton: false, timer: 1400 });
        return true;
    } catch (error) {
        Swal.fire({ icon: 'error', title: 'No se pudo guardar', text: error.message });
        return false;
    }
}

function escaparConfig(texto) {
    return String(texto ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
