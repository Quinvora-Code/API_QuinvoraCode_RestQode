/* =====================================================================
 *  Turnos del personal
 * ===================================================================== */

let paginadorTurnos = null;
let personalTurnos = [];

const HORARIO_TIPO = { MANANA: ['08:00', '16:00'], TARDE: ['16:00', '00:00'], NOCHE: ['00:00', '08:00'] };
const ESTADO_TURNO = {
    PROGRAMADO: ['badge-tipo-postre', 'Programado'],
    EN_CURSO: ['badge-tipo-bebida', 'En curso'],
    FINALIZADO: ['badge-soft-success', 'Finalizado'],
    AUSENTE: ['badge-soft-danger', 'Ausente']
};

async function initTurnos() {
    if (!document.getElementById('tablaTurnos')) return;

    const hoy = new Date();
    const hace7 = new Date(); hace7.setDate(hoy.getDate() - 7);
    const en7 = new Date(); en7.setDate(hoy.getDate() + 7);
    document.getElementById('turnoDesde').value = hace7.toISOString().slice(0, 10);
    document.getElementById('turnoHasta').value = en7.toISOString().slice(0, 10);

    personalTurnos = await fetch('/api/turnos/personal').then(r => r.ok ? r.json() : []).catch(() => []);
    document.getElementById('turnoUsuarioFiltro').innerHTML = '<option value="">Todos</option>' +
        personalTurnos.map(u => `<option value="${u.id}">${escaparTurno(u.nombre)}</option>`).join('');

    paginadorTurnos = TablaPaginada.crear({
        tabla: 'tablaTurnos',
        etiqueta: 'turnos',
        mensajeVacio: 'No hay turnos en el rango seleccionado.',
        iconoVacio: 'bi-calendar-week',
        url: ({ page, size }) => `/api/turnos/paginado?page=${page}&size=${size}`
            + `&desde=${document.getElementById('turnoDesde').value}&hasta=${document.getElementById('turnoHasta').value}`
            + `&usuarioId=${document.getElementById('turnoUsuarioFiltro').value || 0}`,
        render: filaTurno
    });
    paginadorTurnos.cargar();

    ['turnoDesde', 'turnoHasta', 'turnoUsuarioFiltro'].forEach(id =>
        document.getElementById(id).addEventListener('change', () => paginadorTurnos.reiniciar()));
}

function filaTurno(t) {
    const hora = (v) => v ? new Date(v).toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit' }) : '-';
    const [clase, etiqueta] = ESTADO_TURNO[t.estado] || ['', t.estado];
    const tardanza = t.minutosTardanza == null ? '-' : (t.minutosTardanza === 0
        ? '<span class="text-success">Puntual</span>' : `<span class="text-danger">${t.minutosTardanza} min</span>`);
    const accion = (url, icono, titulo, color) =>
        `<button class="btn btn-sm btn-outline-${color}" title="${titulo}" onclick="accionTurno(${t.id}, '${url}')"><i class="bi ${icono}"></i></button>`;

    return `
        <tr>
            <td class="text-start fw-semibold" title="${escaparTurno(t.rolNombre || '')}">${escaparTurno(t.usuarioNombre)} <small class="text-muted">${escaparTurno(t.rolNombre || '')}</small></td>
            <td>${t.tipo.charAt(0) + t.tipo.slice(1).toLowerCase()}</td>
            <td>${new Date(t.inicioProgramado).toLocaleDateString('es-PE', { day: '2-digit', month: '2-digit' })} ${hora(t.inicioProgramado)} - ${hora(t.finProgramado)}</td>
            <td>${hora(t.entradaReal)}</td>
            <td>${hora(t.salidaReal)}</td>
            <td class="td-ancho-auto">${tardanza}</td>
            <td>${t.cuentasAtendidas ?? 0}</td>
            <td class="fw-semibold">S/ ${Number(t.totalVendido || 0).toFixed(2)}</td>
            <td class="td-ancho-auto"><span class="badge ${clase}">${etiqueta}</span></td>
            <td class="td-acciones">
                <div class="d-flex gap-1 justify-content-center">
                    ${t.estado === 'PROGRAMADO' ? accion('entrada', 'bi-box-arrow-in-right', 'Registrar entrada', 'success') : ''}
                    ${t.estado === 'EN_CURSO' ? accion('salida', 'bi-box-arrow-right', 'Registrar salida', 'primary') : ''}
                    ${t.estado === 'PROGRAMADO' ? accion('ausente', 'bi-person-x', 'Marcar ausencia', 'danger') : ''}
                    ${t.estado === 'PROGRAMADO' ? `<button class="btn btn-sm btn-outline-dark" title="Editar" onclick='editarTurno(${JSON.stringify(t)})'><i class="bi bi-pencil"></i></button>` : ''}
                </div>
            </td>
        </tr>`;
}

function abrirModalTurno() {
    document.getElementById('turnoId').value = '';
    document.getElementById('turnoUsuario').innerHTML = personalTurnos.map(u => `<option value="${u.id}">${escaparTurno(u.nombre)}${u.rol ? ' - ' + escaparTurno(u.rol) : ''}</option>`).join('');
    document.getElementById('turnoTipo').value = 'MANANA';
    document.getElementById('turnoFecha').value = new Date().toISOString().slice(0, 10);
    document.getElementById('turnoObservacion').value = '';
    document.getElementById('turnoAlerta').classList.add('d-none');
    aplicarHorarioTipo();
    bootstrap.Modal.getOrCreateInstance(document.getElementById('modalTurno')).show();
}

function editarTurno(t) {
    abrirModalTurno();
    document.getElementById('turnoId').value = t.id;
    document.getElementById('turnoUsuario').value = t.usuarioId;
    document.getElementById('turnoTipo').value = t.tipo;
    document.getElementById('turnoFecha').value = String(t.inicioProgramado).slice(0, 10);
    document.getElementById('turnoInicio').value = String(t.inicioProgramado).slice(11, 16);
    document.getElementById('turnoFin').value = String(t.finProgramado).slice(11, 16);
    document.getElementById('turnoObservacion').value = t.observacion || '';
}

function aplicarHorarioTipo() {
    const horario = HORARIO_TIPO[document.getElementById('turnoTipo').value];
    if (!horario) return;
    document.getElementById('turnoInicio').value = horario[0];
    document.getElementById('turnoFin').value = horario[1];
}

async function guardarTurno() {
    const fecha = document.getElementById('turnoFecha').value;
    const inicio = document.getElementById('turnoInicio').value;
    const fin = document.getElementById('turnoFin').value;

    // Un fin menor o igual al inicio cruza la medianoche
    const fechaFin = new Date(`${fecha}T00:00`);
    if (fin <= inicio) fechaFin.setDate(fechaFin.getDate() + 1);
    const fechaFinTexto = fechaFin.toISOString().slice(0, 10);

    const id = document.getElementById('turnoId').value;
    try {
        const res = await fetch('/api/turnos', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                id: id ? Number(id) : null,
                usuarioId: Number(document.getElementById('turnoUsuario').value),
                tipo: document.getElementById('turnoTipo').value,
                inicioProgramado: `${fecha}T${inicio}:00`,
                finProgramado: `${fechaFinTexto}T${fin}:00`,
                observacion: document.getElementById('turnoObservacion').value
            })
        });
        const texto = await res.text();
        if (!res.ok) throw new Error(texto);
        bootstrap.Modal.getInstance(document.getElementById('modalTurno'))?.hide();
        paginadorTurnos.recargar();
    } catch (error) {
        const alerta = document.getElementById('turnoAlerta');
        alerta.textContent = error.message;
        alerta.classList.remove('d-none');
    }
}

// Marcar una ausencia se confirma: queda en el historial del trabajador.
// Entrada y salida se registran directo, que es lo que se hace a diario.
const AVISO_TURNO = {
    entrada: { hecho: 'Entrada registrada.' },
    salida:  { hecho: 'Salida registrada.' },
    ausente: { hecho: 'Turno marcado como ausencia.',
               pregunta: '¿Marcar ausencia?',
               detalle: 'Queda registrado en el historial del trabajador.',
               boton: 'Sí, marcar ausencia' }
};

async function accionTurno(id, accion) {
    const aviso = AVISO_TURNO[accion] || {};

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
        const res = await fetch(`/api/turnos/${id}/${accion}`, { method: 'POST' });
        if (!res.ok) throw new Error(await res.text());
        paginadorTurnos.recargar();
        Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: aviso.hecho || 'Turno actualizado.', showConfirmButton: false, timer: 1800 });
    } catch (error) {
        Swal.fire({ icon: 'error', title: 'Turno', text: error.message });
    }
}

function escaparTurno(texto) {
    return String(texto ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
