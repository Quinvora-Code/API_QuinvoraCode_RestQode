/* =====================================================================
 *  Unidades de medida y conversiones
 * ===================================================================== */

let unidadesCatalogo = [];
let productosParaConversion = [];

async function initUnidades() {
    if (!document.getElementById('tablaUnidades')) return;
    await cargarUnidadesCatalogo();
    cargarConversiones();
    fetch('/api/productos').then(r => r.ok ? r.json() : []).then(p => productosParaConversion = p).catch(() => {});
}

async function cargarUnidadesCatalogo() {
    unidadesCatalogo = await (await fetch('/api/unidades')).json();
    const magnitud = { MASA: 'Masa', VOLUMEN: 'Volumen', UNIDAD: 'Unidad', LONGITUD: 'Longitud', OTRO: 'Otro' };
    document.getElementById('tablaUnidades').innerHTML = unidadesCatalogo.map(u => `
        <tr>
            <td class="fw-bold">${escaparUnidad(u.codigo)}</td>
            <td>${escaparUnidad(u.nombre)}</td>
            <td>${magnitud[u.tipo] || u.tipo}</td>
            <td><span class="badge ${u.activo ? 'badge-soft-success' : 'badge-soft-danger'}">${u.activo ? 'Activa' : 'Inactiva'}</span></td>
            <td><button class="btn btn-sm btn-outline-primary" onclick="editarUnidad(${u.id})"><i class="bi bi-pencil-square"></i></button></td>
        </tr>`).join('');
}

async function cargarConversiones() {
    const conversiones = await (await fetch('/api/unidades/conversiones')).json();
    document.getElementById('tablaConversiones').innerHTML = conversiones.length ? conversiones.map(c => {
        const producto = productosParaConversion.find(p => p.id === c.productoId);
        return `
        <tr>
            <td class="fw-semibold">1 ${escaparUnidad(c.unidadOrigen.codigo)} = ${Number(c.factor)} ${escaparUnidad(c.unidadDestino.codigo)}</td>
            <td>${c.productoId ? escaparUnidad(producto ? producto.nombre : 'Producto #' + c.productoId) : '<span class="text-muted">Todos</span>'}</td>
            <td>${Number(c.factor)}</td>
            <td>
                <button class="btn btn-sm btn-outline-primary" onclick='editarConversion(${JSON.stringify(c)})'><i class="bi bi-pencil-square"></i></button>
                <button class="btn btn-sm btn-outline-danger" onclick="eliminarConversion(${c.id})"><i class="bi bi-trash"></i></button>
            </td>
        </tr>`;
    }).join('') : '<tr><td colspan="4" class="text-muted">Sin conversiones registradas.</td></tr>';
}

function abrirModalUnidad() {
    ['unidadId', 'unidadCodigo', 'unidadNombre'].forEach(id => document.getElementById(id).value = '');
    document.getElementById('unidadTipo').value = 'UNIDAD';
    document.getElementById('unidadActivo').value = 'true';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('modalUnidad')).show();
}

function editarUnidad(id) {
    const u = unidadesCatalogo.find(x => x.id === id);
    abrirModalUnidad();
    document.getElementById('unidadId').value = u.id;
    document.getElementById('unidadCodigo').value = u.codigo;
    document.getElementById('unidadNombre').value = u.nombre;
    document.getElementById('unidadTipo').value = u.tipo;
    document.getElementById('unidadActivo').value = String(u.activo);
}

async function guardarUnidad() {
    const id = document.getElementById('unidadId').value;
    await enviarUnidades('/api/unidades', {
        id: id ? Number(id) : null,
        codigo: document.getElementById('unidadCodigo').value,
        nombre: document.getElementById('unidadNombre').value,
        tipo: document.getElementById('unidadTipo').value,
        activo: document.getElementById('unidadActivo').value === 'true'
    }, 'modalUnidad');
    await cargarUnidadesCatalogo();
}

function llenarSelectsConversion() {
    const opciones = unidadesCatalogo.filter(u => u.activo).map(u => `<option value="${u.id}">${escaparUnidad(u.codigo)} - ${escaparUnidad(u.nombre)}</option>`).join('');
    document.getElementById('conversionOrigen').innerHTML = opciones;
    document.getElementById('conversionDestino').innerHTML = opciones;
    document.getElementById('conversionProducto').innerHTML = '<option value="">Todos los productos</option>' +
        productosParaConversion.map(p => `<option value="${p.id}">${escaparUnidad(p.nombre)}</option>`).join('');
}

function abrirModalConversion() {
    llenarSelectsConversion();
    document.getElementById('conversionId').value = '';
    document.getElementById('conversionFactor').value = '';
    document.getElementById('conversionProducto').value = '';
    bootstrap.Modal.getOrCreateInstance(document.getElementById('modalConversion')).show();
}

function editarConversion(c) {
    abrirModalConversion();
    document.getElementById('conversionId').value = c.id;
    document.getElementById('conversionOrigen').value = c.unidadOrigen.id;
    document.getElementById('conversionDestino').value = c.unidadDestino.id;
    document.getElementById('conversionFactor').value = c.factor;
    document.getElementById('conversionProducto').value = c.productoId || '';
}

async function guardarConversion() {
    const id = document.getElementById('conversionId').value;
    await enviarUnidades('/api/unidades/conversiones', {
        id: id ? Number(id) : null,
        unidadOrigenId: Number(document.getElementById('conversionOrigen').value),
        unidadDestinoId: Number(document.getElementById('conversionDestino').value),
        factor: document.getElementById('conversionFactor').value,
        productoId: document.getElementById('conversionProducto').value || null
    }, 'modalConversion');
    cargarConversiones();
}

async function eliminarConversion(id) {
    const ok = await Swal.fire({ title: '¿Eliminar la conversión?', icon: 'warning', showCancelButton: true, confirmButtonText: 'Eliminar', cancelButtonText: 'Cancelar', confirmButtonColor: '#dc2626' });
    if (!ok.isConfirmed) return;
    await fetch(`/api/unidades/conversiones/${id}`, { method: 'DELETE' });
    cargarConversiones();
}

async function enviarUnidades(url, cuerpo, modalId) {
    try {
        const res = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(cuerpo) });
        const texto = await res.text();
        if (!res.ok) throw new Error(texto);
        bootstrap.Modal.getInstance(document.getElementById(modalId))?.hide();
        Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: 'Guardado', showConfirmButton: false, timer: 1400 });
    } catch (error) {
        Swal.fire({ icon: 'error', title: 'No se pudo guardar', text: error.message });
    }
}

function escaparUnidad(texto) {
    return String(texto ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
