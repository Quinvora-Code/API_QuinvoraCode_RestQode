/* =====================================================================
 *  Reservas de mesa
 * ===================================================================== */

let paginadorReservas = null;
let mesasReserva = [];

const ESTADO_RESERVA = {
    PENDIENTE: ['badge-tipo-postre', 'Pendiente'],
    CONFIRMADA: ['badge-tipo-bebida', 'Confirmada'],
    SENTADA: ['badge-soft-success', 'Sentada'],
    CANCELADA: ['badge-soft-danger', 'Cancelada'],
    NO_ASISTIO: ['badge-tipo-platillo', 'No asistió']
};

async function initReservas() {
    if (!document.getElementById('tablaReservas')) return;

    const hoy = new Date();
    const enUnaSemana = new Date(); enUnaSemana.setDate(hoy.getDate() + 7);
    document.getElementById('reservaDesde').value = hoy.toISOString().slice(0, 10);
    document.getElementById('reservaHasta').value = enUnaSemana.toISOString().slice(0, 10);

    mesasReserva = await fetch('/api/mesas-restaurante').then(r => r.ok ? r.json() : []).catch(() => []);

    paginadorReservas = TablaPaginada.crear({
        tabla: 'tablaReservas',
        etiqueta: 'reservas',
        mensajeVacio: 'No hay reservas en el rango seleccionado.',
        iconoVacio: 'bi-calendar-x',
        url: ({ page, size, busqueda }) => `/api/reservas/paginado?page=${page}&size=${size}&busqueda=${busqueda}`
            + `&desde=${document.getElementById('reservaDesde').value}&hasta=${document.getElementById('reservaHasta').value}`
            + `&estado=${document.getElementById('reservaEstadoFiltro').value}`,
        render: filaReserva
    });
    paginadorReservas.cargar();

    ['reservaDesde', 'reservaHasta', 'reservaEstadoFiltro'].forEach(id =>
        document.getElementById(id).addEventListener('change', () => paginadorReservas.reiniciar()));
    document.getElementById('reservaBuscador').addEventListener('input', conRetardo(e => paginadorReservas.buscar(e.target.value)));
}

function filaReserva(r) {
    const [clase, etiqueta] = ESTADO_RESERVA[r.estado] || ['', r.estado];
    const activa = r.estado === 'PENDIENTE' || r.estado === 'CONFIRMADA';
    const boton = (estado, icono, titulo, color) =>
        `<button class="btn btn-sm btn-outline-${color}" title="${titulo}" onclick="cambiarEstadoReserva(${r.id}, '${estado}')"><i class="bi ${icono}"></i></button>`;

    return `
        <tr>
            <td class="fw-semibold">${new Date(r.fechaHora).toLocaleString('es-PE', { weekday: 'short', day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' })}</td>
            <td class="text-start" title="${escaparReserva(r.observacion || '')}">${escaparReserva(r.nombreContacto)}${r.observacion ? ' <i class="bi bi-chat-left-text text-muted"></i>' : ''}</td>
            <td>${escaparReserva(r.telefono || '-')}</td>
            <td>${r.personas}</td>
            <td>${r.numeroMesa ? 'Mesa ' + r.numeroMesa : '-'}</td>
            <td class="td-ancho-auto"><span class="badge ${clase}">${etiqueta}</span></td>
            <td class="td-acciones">
                <div class="d-flex gap-1 justify-content-center">
                    ${r.estado === 'PENDIENTE' ? boton('CONFIRMADA', 'bi-check2', 'Confirmar', 'primary') : ''}
                    ${activa ? boton('SENTADA', 'bi-person-check', 'Cliente llegó', 'success') : ''}
                    ${activa ? boton('NO_ASISTIO', 'bi-person-x', 'No asistió', 'secondary') : ''}
                    ${activa ? boton('CANCELADA', 'bi-x-lg', 'Cancelar', 'danger') : ''}
                    ${activa ? `<button class="btn btn-sm btn-outline-dark" title="Editar" onclick='editarReserva(${JSON.stringify(r)})'><i class="bi bi-pencil"></i></button>` : ''}
                </div>
            </td>
        </tr>`;
}

function abrirModalReserva() {
    ['reservaId', 'reservaNombre', 'reservaTelefono', 'reservaObservacion'].forEach(id => document.getElementById(id).value = '');
    document.getElementById('reservaPersonas').value = 2;
    const manana = new Date(); manana.setHours(manana.getHours() + 2, 0, 0, 0);
    document.getElementById('reservaFechaHora').value = aDatetimeLocal(manana);
    document.getElementById('reservaMesa').innerHTML = '<option value="">Asignar al llegar</option>' +
        mesasReserva.map(m => `<option value="${m.id}">${escaparReserva(m.nombre)}</option>`).join('');
    document.getElementById('reservaAlerta').classList.add('d-none');
    bootstrap.Modal.getOrCreateInstance(document.getElementById('modalReserva')).show();
}

function editarReserva(r) {
    abrirModalReserva();
    document.getElementById('reservaId').value = r.id;
    document.getElementById('reservaNombre').value = r.nombreContacto || '';
    document.getElementById('reservaTelefono').value = r.telefono || '';
    document.getElementById('reservaFechaHora').value = String(r.fechaHora).slice(0, 16);
    document.getElementById('reservaPersonas').value = r.personas;
    document.getElementById('reservaMesa').value = r.mesaId || '';
    document.getElementById('reservaObservacion').value = r.observacion || '';
}

async function guardarReserva() {
    const id = document.getElementById('reservaId').value;
    const cuerpo = {
        id: id ? Number(id) : null,
        nombreContacto: document.getElementById('reservaNombre').value,
        telefono: document.getElementById('reservaTelefono').value,
        fechaHora: document.getElementById('reservaFechaHora').value,
        personas: Number(document.getElementById('reservaPersonas').value),
        mesaId: document.getElementById('reservaMesa').value ? Number(document.getElementById('reservaMesa').value) : null,
        observacion: document.getElementById('reservaObservacion').value
    };
    try {
        const res = await fetch('/api/reservas', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(cuerpo) });
        const texto = await res.text();
        if (!res.ok) throw new Error(texto);
        bootstrap.Modal.getInstance(document.getElementById('modalReserva'))?.hide();
        paginadorReservas.recargar();
        Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: 'Reserva guardada', showConfirmButton: false, timer: 1500 });
    } catch (error) {
        const alerta = document.getElementById('reservaAlerta');
        alerta.textContent = error.message;
        alerta.classList.remove('d-none');
    }
}

// Lo que ve el usuario al cambiar el estado de una reserva.
// Las dos que cierran la reserva se confirman; las otras son reversibles.
const AVISO_RESERVA = {
    CONFIRMADA: { hecho: 'Reserva confirmada.' },
    SENTADA:    { hecho: 'Se registró la llegada del cliente.' },
    NO_ASISTIO: { hecho: 'Marcada como no asistió.',
                  pregunta: '¿Marcar que el cliente no asistió?',
                  detalle: 'La reserva se cierra y la mesa queda libre.',
                  boton: 'Sí, no asistió' },
    CANCELADA:  { hecho: 'Reserva cancelada.',
                  pregunta: '¿Cancelar la reserva?',
                  detalle: 'La reserva se cierra y la mesa queda libre.',
                  boton: 'Sí, cancelar' }
};

async function cambiarEstadoReserva(id, estado) {
    const aviso = AVISO_RESERVA[estado] || {};

    if (aviso.pregunta) {
        const confirmacion = await Swal.fire({
            title: aviso.pregunta,
            text: aviso.detalle,
            icon: 'question',
            showCancelButton: true,
            confirmButtonText: aviso.boton,
            cancelButtonText: 'Volver',
            reverseButtons: true,
            focusCancel: true
        });

        if (!confirmacion.isConfirmed) return;
    }

    try {
        const res = await fetch(`/api/reservas/${id}/estado`, { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ estado }) });
        if (!res.ok) throw new Error(await res.text());
        paginadorReservas.recargar();
        Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: aviso.hecho || 'Reserva actualizada.', showConfirmButton: false, timer: 1800 });
    } catch (error) {
        Swal.fire({ icon: 'error', title: 'No se pudo actualizar', text: error.message });
    }
}

function aDatetimeLocal(fecha) {
    const pad = (n) => String(n).padStart(2, '0');
    return `${fecha.getFullYear()}-${pad(fecha.getMonth() + 1)}-${pad(fecha.getDate())}T${pad(fecha.getHours())}:${pad(fecha.getMinutes())}`;
}

function escaparReserva(texto) {
    return String(texto ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
