/* =====================================================================
 *  Menu y Carta
 *  Mismo patron que el Catalogo de Productos: listado paginado desde
 *  procedimiento almacenado, modal de alta/edicion y acciones por fila.
 * ===================================================================== */

let paginadorCarta = null;
let modalCarta = null;
let guardandoCarta = false;

const ETIQUETAS_TIPO_CARTA = {
    PLATILLO: { texto: 'Platillo', clase: 'badge-tipo-platillo' },
    BEBIDA:   { texto: 'Bebida',   clase: 'badge-tipo-bebida' },
    POSTRE:   { texto: 'Postre',   clase: 'badge-tipo-postre' }
};

function initCarta() {
    const modalElemento = document.getElementById('modalCarta');
    if (!modalElemento) return;

    modalCarta = new bootstrap.Modal(modalElemento);

    paginadorCarta = TablaPaginada.crear({
        tabla: 'tablaCarta',
        etiqueta: 'items',
        mensajeVacio: 'No hay items en la carta con ese criterio.',
        iconoVacio: 'bi-journal-x',
        url: ({ page, size, busqueda, tipo }) =>
            `/admin/carta/paginado?page=${page}&size=${size}&busqueda=${busqueda}&tipo=${tipo || ''}`,
        filtros: { tipo: '' },
        render: filaCarta
    });

    paginadorCarta.cargar();
    cargarResumenCarta();
    initEventosCarta();
}

function initEventosCarta() {
    document.getElementById('buscadorCarta')
        ?.addEventListener('input', buscarCartaEnServidor);

    document.getElementById('filtroTipoCarta')
        ?.addEventListener('change', (e) => paginadorCarta?.filtrar({ tipo: e.target.value }));
}

const buscarCartaEnServidor = conRetardo(() => {
    const texto = document.getElementById('buscadorCarta')?.value || '';
    paginadorCarta?.buscar(texto);
});

function filaCarta(item) {
    const tipo = ETIQUETAS_TIPO_CARTA[item.tipo] || { texto: item.tipo || '-', clase: 'badge-tipo-platillo' };
    const datos = escaparAtributo(JSON.stringify({
        id: item.id,
        nombre: item.nombre,
        tipo: item.tipo,
        precio: item.precio,
        disponible: !!item.disponible
    }));

    return `
        <tr class="row-soft-enter">
            <td class="text-muted fw-bold">#${item.id}</td>
            <td class="fw-semibold text-start" title="${escaparHtmlCarta(item.nombre || '')}">
                ${escaparHtmlCarta(item.nombre || '')}
            </td>
            <td class="td-ancho-auto">
                <span class="badge-tipo ${tipo.clase}">${tipo.texto}</span>
            </td>
            <td class="fw-bold">S/ ${Number(item.precio || 0).toFixed(2)}</td>
            <td class="td-ancho-auto">
                ${item.disponible
                    ? '<span class="badge badge-soft-success">Disponible</span>'
                    : '<span class="badge badge-soft-danger">No disponible</span>'}
            </td>
            <td class="td-acciones">
                <div class="d-flex justify-content-center gap-2">
                    <button class="btn btn-sm btn-warning" title="Editar"
                            onclick='editarItemCarta(${datos})'>
                        <i class="bi bi-pencil"></i>
                    </button>
                    <button class="btn btn-sm btn-outline-dark" title="Receta y costo"
                            onclick="abrirReceta(${item.id})">
                        <i class="bi bi-journal-text"></i>
                    </button>
                    <button class="btn btn-sm ${item.disponible ? 'btn-outline-secondary' : 'btn-success'}"
                            onclick="toggleDisponibleCarta(${item.id})">
                        ${item.disponible ? 'Desactivar' : 'Activar'}
                    </button>
                    <button class="btn btn-sm btn-danger" title="Eliminar"
                            onclick="eliminarItemCarta(${item.id})">
                        <i class="bi bi-trash"></i>
                    </button>
                </div>
            </td>
        </tr>
    `;
}

async function cargarResumenCarta() {
    try {
        const res = await fetch('/admin/carta/resumen');
        if (!res.ok) return;

        const data = await res.json();
        fijarTexto('cartaKpiTotal', data.total ?? 0);
        fijarTexto('cartaKpiDisponibles', data.disponibles ?? 0);
        fijarTexto('cartaKpiNoDisponibles', data.noDisponibles ?? 0);
        fijarTexto('cartaKpiPrecio', `S/ ${Number(data.precioPromedio || 0).toFixed(2)}`);
    } catch (error) {
        console.error('No se pudo cargar el resumen de la carta:', error);
    }
}

// ---------------- alta / edicion ----------------

function abrirModalCarta() {
    limpiarFormularioCarta();
    modalCarta.show();
}

function limpiarFormularioCarta() {
    document.getElementById('cartaId').value = '';
    document.getElementById('cartaNombre').value = '';
    document.getElementById('cartaTipo').value = 'PLATILLO';
    document.getElementById('cartaPrecio').value = '';
    document.getElementById('cartaDisponible').value = 'true';
    ocultarAlertaCarta();
}

function editarItemCarta(item) {
    limpiarFormularioCarta();

    document.getElementById('cartaId').value = item.id ?? '';
    document.getElementById('cartaNombre').value = item.nombre ?? '';
    document.getElementById('cartaTipo').value = item.tipo ?? 'PLATILLO';
    document.getElementById('cartaPrecio').value = item.precio ?? '';
    document.getElementById('cartaDisponible').value = String(!!item.disponible);

    modalCarta.show();
}

async function guardarItemCarta() {
    if (guardandoCarta) return;

    const nombre = (document.getElementById('cartaNombre').value || '').trim();
    const precio = parseFloat(document.getElementById('cartaPrecio').value);

    if (nombre.length < 2) return mostrarAlertaCarta('El nombre debe tener al menos 2 caracteres.');
    if (!(precio > 0)) return mostrarAlertaCarta('El precio debe ser mayor a 0.');

    const id = document.getElementById('cartaId').value;
    const cuerpo = {
        id: id ? parseInt(id, 10) : null,
        nombre,
        tipo: document.getElementById('cartaTipo').value,
        precio,
        disponible: document.getElementById('cartaDisponible').value === 'true'
    };

    guardandoCarta = true;
    const boton = document.getElementById('btnGuardarCarta');
    boton.disabled = true;
    boton.textContent = 'Guardando...';

    try {
        const res = await fetch('/admin/carta/guardar', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(cuerpo)
        });

        const texto = await res.text();
        if (!res.ok) {
            mostrarAlertaCarta(texto || 'No se pudo guardar el item.');
            return;
        }

        modalCarta.hide();
        await paginadorCarta.recargar();
        cargarResumenCarta();
        toastCarta(id ? 'Item actualizado correctamente.' : 'Item agregado a la carta.', 'success');

    } catch (error) {
        console.error('Error guardando item de carta:', error);
        mostrarAlertaCarta('Ocurrió un problema inesperado al guardar.');
    } finally {
        guardandoCarta = false;
        boton.disabled = false;
        boton.textContent = 'Guardar';
    }
}

async function toggleDisponibleCarta(id) {
    try {
        const res = await fetch(`/admin/carta/toggle/${id}`, { method: 'PATCH' });
        if (!res.ok) throw new Error(await res.text());

        await paginadorCarta.recargar();
        cargarResumenCarta();
        toastCarta('Disponibilidad actualizada.', 'success');
    } catch (error) {
        toastCarta('No se pudo cambiar la disponibilidad.', 'danger');
    }
}

async function eliminarItemCarta(id) {
    const confirmacion = await Swal.fire({
        title: '¿Eliminar este item?',
        text: 'Dejará de estar disponible para los mozos. Esta acción no se puede deshacer.',
        icon: 'warning',
        showCancelButton: true,
        confirmButtonText: 'Sí, eliminar',
        cancelButtonText: 'Cancelar',
        confirmButtonColor: '#dc2626'
    });

    if (!confirmacion.isConfirmed) return;

    try {
        const res = await fetch(`/admin/carta/${id}`, { method: 'DELETE' });
        if (!res.ok) throw new Error(await res.text());

        await paginadorCarta.recargar();
        cargarResumenCarta();
        toastCarta('Item eliminado de la carta.', 'success');
    } catch (error) {
        toastCarta('No se pudo eliminar el item.', 'danger');
    }
}

// ---------------- utilidades ----------------

function mostrarAlertaCarta(mensaje) {
    const alerta = document.getElementById('cartaFormAlert');
    if (!alerta) return;
    alerta.textContent = mensaje;
    alerta.classList.remove('d-none');
}

function ocultarAlertaCarta() {
    document.getElementById('cartaFormAlert')?.classList.add('d-none');
}

function toastCarta(mensaje, tipo = 'success') {
    if (typeof Swal === 'undefined') return;
    Swal.fire({
        toast: true,
        position: 'top-end',
        icon: tipo === 'danger' ? 'error' : 'success',
        title: mensaje,
        showConfirmButton: false,
        timer: 1800
    });
}

function fijarTexto(id, valor) {
    const elemento = document.getElementById(id);
    if (elemento) elemento.textContent = valor;
}

function escaparHtmlCarta(texto) {
    return String(texto ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function escaparAtributo(texto) {
    return String(texto ?? '').replace(/'/g, '&#39;').replace(/"/g, '&quot;');
}


// =====================================================================
//  Receta y costo del plato
// =====================================================================

let recetaCartaId = null;
let productosReceta = [];
let unidadesReceta = [];

async function abrirReceta(cartaId) {
    recetaCartaId = cartaId;
    if (!productosReceta.length || !unidadesReceta.length) {
        [productosReceta, unidadesReceta] = await Promise.all([
            fetch('/api/productos').then(r => r.ok ? r.json() : []),
            fetch('/api/unidades?soloActivas=true').then(r => r.ok ? r.json() : [])
        ]);
    }
    await cargarFichaReceta();
    bootstrap.Modal.getOrCreateInstance(document.getElementById('modalReceta')).show();
}

async function cargarFichaReceta() {
    const ficha = await (await fetch(`/api/recetas/carta/${recetaCartaId}`)).json();
    document.getElementById('recetaTitulo').textContent = ficha.cartaNombre;
    document.getElementById('recetaRendimiento').value = ficha.rendimiento ?? 1;
    document.getElementById('recetaPreparacion').value = ficha.preparacion || '';
    document.getElementById('recetaActiva').checked = ficha.activo !== false;
    document.getElementById('recetaAlerta').classList.add('d-none');
    document.getElementById('btnEliminarReceta').classList.toggle('d-none', !ficha.tieneReceta);

    const cuerpo = document.getElementById('recetaIngredientes');
    cuerpo.innerHTML = '';
    (ficha.ingredientes || []).forEach(agregarFilaIngrediente);
    if (!ficha.tieneReceta) agregarFilaIngrediente();

    pintarCostosReceta(ficha);
}

function agregarFilaIngrediente(linea = {}) {
    const fila = document.createElement('tr');
    fila.innerHTML = `
        <td>
            <select class="form-select form-select-sm ing-producto" onchange="sugerirUnidadIngrediente(this)">
                <option value="">Seleccione insumo</option>
                ${productosReceta.filter(p => p.activo !== false).map(p =>
                    `<option value="${p.id}" data-unidad="${p.unidad ? p.unidad.id : ''}" ${p.id === linea.productoId ? 'selected' : ''}>${escaparHtmlCarta(p.nombre)} (${escaparHtmlCarta(p.unidadMedida || '')})</option>`).join('')}
            </select>
        </td>
        <td><input type="number" class="form-control form-control-sm ing-cantidad" min="0.001" step="0.001" value="${linea.cantidad ?? ''}"></td>
        <td>
            <select class="form-select form-select-sm ing-unidad">
                ${unidadesReceta.map(u => `<option value="${u.id}" ${u.id === linea.unidadMedidaId ? 'selected' : ''}>${escaparHtmlCarta(u.codigo)}</option>`).join('')}
            </select>
        </td>
        <td><input type="number" class="form-control form-control-sm ing-merma" min="0" max="99" step="0.5" value="${linea.mermaPorcentaje ?? 0}"></td>
        <td class="text-end small">${linea.costo != null ? 'S/ ' + Number(linea.costo).toFixed(2) : (linea.aviso ? `<span class="text-danger" title="${escaparHtmlCarta(linea.aviso)}">sin costo</span>` : '-')}</td>
        <td><button type="button" class="btn btn-sm btn-outline-danger" onclick="this.closest('tr').remove()">×</button></td>
    `;
    document.getElementById('recetaIngredientes').appendChild(fila);
}

function sugerirUnidadIngrediente(select) {
    const unidadProducto = select.selectedOptions[0]?.dataset.unidad;
    if (unidadProducto) select.closest('tr').querySelector('.ing-unidad').value = unidadProducto;
}

function pintarCostosReceta(ficha) {
    const soles = (v) => `S/ ${Number(v || 0).toFixed(2)}`;
    document.getElementById('recetaCostoTotal').textContent = soles(ficha.costoTotal);
    document.getElementById('recetaCostoPorcion').textContent = soles(ficha.costoPorcion);
    document.getElementById('recetaPrecio').textContent = soles(ficha.precioVenta);
    document.getElementById('recetaMargen').textContent = `${soles(ficha.margen)} (${Number(ficha.margenPorcentaje || 0).toFixed(1)}%)`;
    document.getElementById('recetaMargen').className = 'fw-bold ' + (Number(ficha.margen) >= 0 ? 'text-success' : 'text-danger');
    document.getElementById('recetaCostoIncompleto').classList.toggle('d-none', ficha.costoCompleto !== false);
}

async function guardarReceta() {
    const ingredientes = [];
    document.querySelectorAll('#recetaIngredientes tr').forEach(fila => {
        const productoId = fila.querySelector('.ing-producto').value;
        if (!productoId) return;
        ingredientes.push({
            productoId: Number(productoId),
            unidadMedidaId: Number(fila.querySelector('.ing-unidad').value),
            cantidad: Number(fila.querySelector('.ing-cantidad').value),
            mermaPorcentaje: Number(fila.querySelector('.ing-merma').value || 0)
        });
    });

    try {
        const res = await fetch(`/api/recetas/carta/${recetaCartaId}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                rendimiento: Number(document.getElementById('recetaRendimiento').value || 1),
                preparacion: document.getElementById('recetaPreparacion').value,
                activo: document.getElementById('recetaActiva').checked,
                ingredientes
            })
        });
        const texto = await res.text();
        if (!res.ok) throw new Error(texto);
        await cargarFichaReceta();
        toastCarta('Receta guardada.', 'success');
    } catch (error) {
        const alerta = document.getElementById('recetaAlerta');
        alerta.textContent = error.message;
        alerta.classList.remove('d-none');
    }
}

async function eliminarReceta() {
    const ok = await Swal.fire({ title: '¿Eliminar la receta?', text: 'El plato dejará de descontar insumos del almacén.', icon: 'warning',
        showCancelButton: true, confirmButtonText: 'Eliminar', cancelButtonText: 'Cancelar', confirmButtonColor: '#dc2626' });
    if (!ok.isConfirmed) return;
    await fetch(`/api/recetas/carta/${recetaCartaId}`, { method: 'DELETE' });
    await cargarFichaReceta();
}
