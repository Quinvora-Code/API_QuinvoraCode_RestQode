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
