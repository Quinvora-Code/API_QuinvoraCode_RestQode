/* =====================================================================
 *  Sesiones activas y cuentas bloqueadas
 * ===================================================================== */

function initSesiones() {
    if (!document.getElementById('tablaSesionesActivas')) return;
    cargarSesiones();
}

async function cargarSesiones() {
    try {
        const [activas, bloqueados] = await Promise.all([
            fetch('/api/sesiones/activas').then(r => r.json()),
            fetch('/api/sesiones/bloqueados').then(r => r.json())
        ]);

        const fecha = (v) => v ? new Date(v).toLocaleString('es-PE') : '-';
        document.getElementById('tablaSesionesActivas').innerHTML = activas.length ? activas.map(s => `
            <tr>
                <td class="fw-semibold">${escaparSesion(s.usuarioNombre)} <small class="text-muted">@${escaparSesion(s.username)}</small>
                    ${s.esSesionActual ? '<span class="badge badge-soft-success ms-1">Esta sesión</span>' : ''}</td>
                <td>${escaparSesion(s.ip || '-')}</td>
                <td class="text-start small" title="${escaparSesion(s.userAgent || '')}">${escaparSesion(resumirNavegador(s.userAgent))}</td>
                <td>${fecha(s.fechaInicio)}</td>
                <td>${fecha(s.ultimaActividad)}</td>
                <td>${s.esSesionActual ? '' : `<button class="btn btn-sm btn-outline-danger" onclick="cerrarSesionRemota(${s.id})"><i class="bi bi-box-arrow-right me-1"></i>Cerrar</button>`}</td>
            </tr>`).join('') : '<tr><td colspan="6" class="text-muted">No hay sesiones activas.</td></tr>';

        document.getElementById('tablaBloqueados').innerHTML = bloqueados.length ? bloqueados.map(u => `
            <tr>
                <td class="fw-semibold">${escaparSesion(u.nombre)} <small class="text-muted">@${escaparSesion(u.username)}</small></td>
                <td>${u.intentosFallidos}</td>
                <td>${fecha(u.bloqueadoHasta)}</td>
                <td><button class="btn btn-sm btn-outline-success" onclick="desbloquearUsuario(${u.id})"><i class="bi bi-unlock me-1"></i>Desbloquear</button></td>
            </tr>`).join('') : '<tr><td colspan="4" class="text-muted">No hay cuentas bloqueadas.</td></tr>';
    } catch (error) {
        Swal.fire({ icon: 'error', title: 'No se pudieron cargar las sesiones', text: error.message });
    }
}

async function cerrarSesionRemota(id) {
    const ok = await Swal.fire({ title: '¿Cerrar esta sesión?', text: 'El usuario deberá volver a iniciar sesión.', icon: 'warning',
        showCancelButton: true, confirmButtonText: 'Cerrar sesión', cancelButtonText: 'Cancelar', confirmButtonColor: '#dc2626' });
    if (!ok.isConfirmed) return;
    const res = await fetch(`/api/sesiones/${id}/cerrar`, { method: 'POST' });
    if (!res.ok) Swal.fire({ icon: 'error', title: 'Sesión', text: await res.text() });
    else Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: 'Sesión cerrada', showConfirmButton: false, timer: 1400 });
    cargarSesiones();
}

async function desbloquearUsuario(usuarioId) {
    const res = await fetch(`/api/sesiones/desbloquear/${usuarioId}`, { method: 'POST' });
    if (!res.ok) Swal.fire({ icon: 'error', title: 'Desbloqueo', text: await res.text() });
    else Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: 'Cuenta desbloqueada', showConfirmButton: false, timer: 1400 });
    cargarSesiones();
}

function resumirNavegador(ua) {
    if (!ua) return '-';
    const navegador = /Edg\//.test(ua) ? 'Edge' : /Chrome\//.test(ua) ? 'Chrome' : /Firefox\//.test(ua) ? 'Firefox' : /Safari\//.test(ua) ? 'Safari' : 'Navegador';
    const sistema = /Windows/.test(ua) ? 'Windows' : /Mac OS/.test(ua) ? 'macOS' : /Android/.test(ua) ? 'Android' : /iPhone|iPad/.test(ua) ? 'iOS' : /Linux/.test(ua) ? 'Linux' : '';
    return `${navegador}${sistema ? ' en ' + sistema : ''}`;
}

function escaparSesion(texto) {
    return String(texto ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
