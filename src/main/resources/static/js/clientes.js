/* =====================================================================
 *  Clientes: listado paginado por SP y alta/edicion.
 * ===================================================================== */

let paginadorClientes = null;

function initClientes() {
    if (!document.getElementById('tablaClientes')) return;

    paginadorClientes = TablaPaginada.crear({
        tabla: 'tablaClientes',
        etiqueta: 'clientes',
        mensajeVacio: 'No hay clientes que coincidan con la búsqueda.',
        iconoVacio: 'bi-person-vcard',
        url: ({ page, size, busqueda }) => `/api/clientes/paginado?page=${page}&size=${size}&busqueda=${busqueda}`,
        render: filaCliente
    });
    paginadorClientes.cargar();

    document.getElementById('buscadorCliente')?.addEventListener('input', conRetardo(e => paginadorClientes.buscar(e.target.value)));
}

function filaCliente(c) {
    const documento = c.tipoDocumento === 'SIN_DOCUMENTO' ? '<span class="text-muted">Sin documento</span>' : `${c.tipoDocumento} ${escaparCliente(c.numeroDocumento || '')}`;
    return `
        <tr>
            <td>${documento}</td>
            <td class="fw-semibold text-start" title="${escaparCliente(c.nombre)}">${escaparCliente(c.nombre)}</td>
            <td>${escaparCliente(c.telefono || '-')}</td>
            <td title="${escaparCliente(c.correo || '')}">${escaparCliente(c.correo || '-')}</td>
            <td>${c.compras ?? 0}</td>
            <td class="fw-semibold">S/ ${Number(c.totalComprado || 0).toFixed(2)}</td>
            <td class="td-ancho-auto"><span class="badge ${c.activo ? 'badge-soft-success' : 'badge-soft-danger'}">${c.activo ? 'Activo' : 'Inactivo'}</span></td>
            <td class="td-acciones">
                ${c.id === 1 ? '' : `<button class="btn btn-sm btn-outline-primary" onclick="editarCliente(${c.id})"><i class="bi bi-pencil-square"></i></button>`}
            </td>
        </tr>`;
}

function abrirModalCliente() {
    ['clienteId', 'clienteNumero', 'clienteNombre', 'clienteDireccion', 'clienteTelefono', 'clienteCorreo'].forEach(id => document.getElementById(id).value = '');
    document.getElementById('clienteTipoDocumento').value = 'DNI';
    document.getElementById('clienteActivo').value = 'true';
    document.getElementById('clienteAlerta').classList.add('d-none');
    bootstrap.Modal.getOrCreateInstance(document.getElementById('modalCliente')).show();
}

async function editarCliente(id) {
    const c = await (await fetch(`/api/clientes/${id}`)).json();
    abrirModalCliente();
    document.getElementById('clienteId').value = c.id;
    document.getElementById('clienteTipoDocumento').value = c.tipoDocumento;
    document.getElementById('clienteNumero').value = c.numeroDocumento || '';
    document.getElementById('clienteNombre').value = c.nombre || '';
    document.getElementById('clienteDireccion').value = c.direccion || '';
    document.getElementById('clienteTelefono').value = c.telefono || '';
    document.getElementById('clienteCorreo').value = c.correo || '';
    document.getElementById('clienteActivo').value = String(c.activo !== false);
}

async function consultarSunatCliente() {
    const numero = document.getElementById('clienteNumero').value.trim();
    if (document.getElementById('clienteTipoDocumento').value !== 'RUC' || numero.length !== 11) {
        mostrarAlertaCliente('La consulta SUNAT requiere un RUC de 11 dígitos.');
        return;
    }
    try {
        const res = await fetch(`/api/proveedores/consultar-ruc/${numero}`);
        if (!res.ok) throw new Error(await res.text());
        const datos = await res.json();
        document.getElementById('clienteNombre').value = datos.razonSocial || datos.nombre || '';
        document.getElementById('clienteDireccion').value = datos.direccion || '';
    } catch (error) {
        mostrarAlertaCliente('No se pudo consultar SUNAT: ' + error.message);
    }
}

async function guardarCliente() {
    const id = document.getElementById('clienteId').value;
    const cuerpo = {
        id: id ? Number(id) : null,
        tipoDocumento: document.getElementById('clienteTipoDocumento').value,
        numeroDocumento: document.getElementById('clienteNumero').value,
        nombre: document.getElementById('clienteNombre').value,
        direccion: document.getElementById('clienteDireccion').value,
        telefono: document.getElementById('clienteTelefono').value,
        correo: document.getElementById('clienteCorreo').value,
        activo: document.getElementById('clienteActivo').value === 'true'
    };
    try {
        const res = await fetch('/api/clientes', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(cuerpo) });
        const texto = await res.text();
        if (!res.ok) throw new Error(texto);
        bootstrap.Modal.getInstance(document.getElementById('modalCliente'))?.hide();
        paginadorClientes.recargar();
        Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: 'Cliente guardado', showConfirmButton: false, timer: 1500 });
    } catch (error) {
        mostrarAlertaCliente(error.message);
    }
}

function mostrarAlertaCliente(mensaje) {
    const alerta = document.getElementById('clienteAlerta');
    alerta.textContent = mensaje;
    alerta.classList.remove('d-none');
}

function escaparCliente(texto) {
    return String(texto ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
