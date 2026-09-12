/* =====================================================================
 *  Auditoria de cambios (auditoria_log)
 * ===================================================================== */

let paginadorAuditoria = null;

const ACCION_AUDITORIA = {
    CREAR: ['badge-soft-success', 'Creación'],
    ACTUALIZAR: ['badge-tipo-bebida', 'Modificación'],
    ELIMINAR: ['badge-soft-danger', 'Eliminación']
};

function initAuditoria() {
    if (!document.getElementById('tablaAuditoria')) return;

    const hoy = new Date();
    const hace7 = new Date(); hace7.setDate(hoy.getDate() - 7);
    document.getElementById('auditoriaDesde').value = hace7.toISOString().slice(0, 10);
    document.getElementById('auditoriaHasta').value = hoy.toISOString().slice(0, 10);

    paginadorAuditoria = TablaPaginada.crear({
        tabla: 'tablaAuditoria',
        etiqueta: 'cambios',
        mensajeVacio: 'No hay cambios registrados con esos filtros.',
        iconoVacio: 'bi-shield-check',
        url: ({ page, size, busqueda }) => `/api/auditoria/paginado?page=${page}&size=${size}&busqueda=${busqueda}`
            + `&desde=${document.getElementById('auditoriaDesde').value}&hasta=${document.getElementById('auditoriaHasta').value}`
            + `&accion=${document.getElementById('auditoriaAccion').value}`,
        render: filaAuditoriaLog
    });
    paginadorAuditoria.cargar();

    ['auditoriaDesde', 'auditoriaHasta', 'auditoriaAccion'].forEach(id =>
        document.getElementById(id).addEventListener('change', () => paginadorAuditoria.reiniciar()));
    document.getElementById('auditoriaBuscador').addEventListener('input', conRetardo(e => paginadorAuditoria.buscar(e.target.value)));
}

function filaAuditoriaLog(a) {
    const [clase, etiqueta] = ACCION_AUDITORIA[a.accion] || ['', a.accion];
    return `
        <tr>
            <td>${new Date(a.fecha).toLocaleString('es-PE')}</td>
            <td title="${escaparAuditoria(a.usuarioNombre || '')}">${escaparAuditoria(a.usuarioNombre || 'Sistema')}</td>
            <td class="td-ancho-auto"><span class="badge ${clase}">${etiqueta}</span></td>
            <td><span class="fw-semibold">${escaparAuditoria(a.tabla)}</span> <span class="text-muted">#${escaparAuditoria(a.registroId || '-')}</span></td>
            <td class="text-start text-muted" title="${escaparAuditoria(a.camposModificados || '')}">${escaparAuditoria(a.camposModificados || (a.accion === 'CREAR' ? 'Registro nuevo' : '-'))}</td>
            <td class="td-acciones"><button class="btn btn-sm btn-outline-primary" onclick="verDetalleAuditoria(${a.id})"><i class="bi bi-eye"></i></button></td>
        </tr>`;
}

async function verDetalleAuditoria(id) {
    try {
        const a = await (await fetch(`/api/auditoria/${id}`)).json();
        const antes = parsearJson(a.datosAnteriores);
        const despues = parsearJson(a.datosNuevos);
        const modificados = new Set((a.camposModificados || '').split(',').map(c => c.trim()).filter(Boolean));
        const campos = [...new Set([...Object.keys(antes), ...Object.keys(despues)])].sort();

        document.getElementById('auditoriaDetalleTitulo').textContent = `${a.tabla} #${a.registroId || '-'}`;
        document.getElementById('auditoriaDetalleSubtitulo').textContent =
            `${(ACCION_AUDITORIA[a.accion] || [,''])[1]} · ${a.usuarioNombre || 'Sistema'} · ${new Date(a.fecha).toLocaleString('es-PE')}${a.ip ? ' · IP ' + a.ip : ''}`;

        document.getElementById('auditoriaDetalleCuerpo').innerHTML = campos.map(campo => {
            const cambiado = modificados.has(campo);
            return `<tr class="${cambiado ? 'table-warning' : ''}">
                <td class="fw-semibold">${escaparAuditoria(campo)}</td>
                <td class="text-muted">${formatearValorAuditoria(antes[campo])}</td>
                <td>${formatearValorAuditoria(despues[campo])}</td>
            </tr>`;
        }).join('') || '<tr><td colspan="3" class="text-muted text-center">Sin datos.</td></tr>';

        bootstrap.Modal.getOrCreateInstance(document.getElementById('modalAuditoriaDetalle')).show();
    } catch (error) {
        Swal.fire({ icon: 'error', title: 'No se pudo cargar el detalle', text: error.message });
    }
}

function parsearJson(valor) {
    if (!valor) return {};
    if (typeof valor === 'object') return valor;
    try { return JSON.parse(valor); } catch (e) { return {}; }
}

function formatearValorAuditoria(valor) {
    if (valor === undefined) return '<span class="text-muted">—</span>';
    if (valor === null) return '<span class="text-muted">vacío</span>';
    return escaparAuditoria(typeof valor === 'object' ? JSON.stringify(valor) : String(valor));
}

function escaparAuditoria(texto) {
    return String(texto ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
