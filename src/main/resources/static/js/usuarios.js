let modalUsuario = null;
let usuariosGlobal = [];         // solo la pagina visible
let paginadorUsuarios = null;
let rolesGlobal = [];
window.almacenesGlobal = window.almacenesGlobal || [];

async function initUsuarios() {
    modalUsuario = new bootstrap.Modal(document.getElementById("modalUsuario"));
    await cargarRolesUsuarios();
    initTablaUsuarios();
    configurarBuscadorUsuarios();

    if (typeof aplicarPermisosEnVista === "function") {
        aplicarPermisosEnVista();
    }
}

function initTablaUsuarios() {
    paginadorUsuarios = TablaPaginada.crear({
        tabla: 'tablaUsuarios',
        etiqueta: 'usuarios',
        mensajeVacio: 'No hay usuarios que coincidan con la búsqueda.',
        iconoVacio: 'bi-people',
        url: ({ page, size, busqueda }) =>
            `/api/usuarios/paginado?page=${page}&size=${size}&busqueda=${busqueda}`,
        render: filaUsuario,
        onDatos: (data) => {
            usuariosGlobal = data.content || [];
            if (typeof aplicarPermisosEnVista === "function") aplicarPermisosEnVista();
        }
    });

    paginadorUsuarios.cargar();
}

/** Recarga manteniendo la pagina actual. */
async function cargarUsuarios() {
    if (paginadorUsuarios) await paginadorUsuarios.recargar();
}

async function cargarAlmacenesParaUsuario() {
    try {
        const res = await fetch("/api/almacenes", { credentials: "include" });
        if (!res.ok) throw new Error();

        almacenesGlobal = await res.json();

        const contenedor = document.getElementById("contenedorAlmacenesCheckboxes");
        if (!contenedor) return;

        contenedor.innerHTML = "";

        if (almacenesGlobal.length === 0) {
            contenedor.innerHTML = '<span class="text-muted small">No hay almacenes registrados.</span>';
            return;
        }

        almacenesGlobal.forEach(a => {
            const div = document.createElement("div");
            div.className = "form-check mb-2";
            div.innerHTML = `
                <input class="form-check-input checkbox-almacen" type="checkbox" value="${a.id}" id="chkAlmacen_${a.id}">
                <label class="form-check-label user-select-none cursor-pointer" for="chkAlmacen_${a.id}">
                    ${escapeHtml(a.nombre)}
                </label>
            `;
            contenedor.appendChild(div);
        });

    } catch (e) {
        console.error("Error cargando almacenes", e);
    }
}

async function cargarRolesUsuarios() {
    const res = await fetch("/api/roles", { credentials: "include" });
    if (!res.ok) throw new Error("No se pudieron cargar los roles.");

    rolesGlobal = await res.json();

    const select = document.getElementById("usuarioRol");
    if (!select) return;

    select.innerHTML = `<option value="">Seleccione rol</option>`;
    rolesGlobal.forEach(r => {
        select.innerHTML += `<option value="${r.id}">${escapeHtml(r.nombre)}</option>`;
    });
}

function filaUsuario(u) {
    const nombreCompleto = `${u.nombre || ""} ${u.apellido || ""}`.trim();

    return `
        <tr>
            <td class="fw-semibold" title="${escapeHtml(nombreCompleto)}">${escapeHtml(nombreCompleto || "-")}</td>
            <td>${escapeHtml(u.username || "-")}</td>
            <td>${escapeHtml(u.rolNombre || "-")}</td>
            <td title="${escapeHtml(u.correo || "")}">${escapeHtml(u.correo || "-")}</td>
            <td>${escapeHtml(u.dni || "-")}</td>
            <td>${escapeHtml(u.telefono || "-")}</td>
            <td class="td-ancho-auto">
                <span class="badge ${u.activo ? 'badge-soft-success' : 'badge-soft-danger'}">
                    ${u.activo ? 'Activo' : 'Inactivo'}
                </span>
            </td>
            <td class="td-acciones">
                <div class="d-flex gap-2 justify-content-center">
                    <button class="btn btn-sm btn-outline-primary" title="Editar"
                            onclick="editarUsuario(${u.id})" data-permiso="USUARIOS_EDITAR">
                        <i class="bi bi-pencil-square"></i>
                    </button>
                    <button class="btn btn-sm ${u.activo ? 'btn-outline-danger' : 'btn-outline-success'}"
                            onclick="cambiarEstadoUsuario(${u.id}, ${!u.activo})"
                            data-permiso="USUARIOS_DESACTIVAR"
                            title="${u.activo ? 'Desactivar' : 'Activar'}">
                        <i class="bi ${u.activo ? 'bi-person-x' : 'bi-person-check'}"></i>
                    </button>
                </div>
            </td>
        </tr>
    `;
}

function abrirModalUsuario() {
	
	cargarAlmacenesParaUsuario();

	document.getElementById("usuarioSalidaEntreAlmacenes").checked = true;
    limpiarFormularioUsuario();
    modalUsuario.show();
}

function obtenerAlmacenesSeleccionados() {
    const checkboxes = document.querySelectorAll('.checkbox-almacen:checked');
    return Array.from(checkboxes).map(chk => Number(chk.value));
}

function limpiarFormularioUsuario() {
    document.getElementById("usuarioId").value = "";
    document.getElementById("usuarioNombre").value = "";
    document.getElementById("usuarioApellido").value = "";
    document.getElementById("usuarioUsername").value = "";
    document.getElementById("usuarioPassword").value = "";
    document.getElementById("usuarioCorreo").value = "";
    document.getElementById("usuarioDni").value = "";
    document.getElementById("usuarioTelefono").value = "";
    document.getElementById("usuarioRol").value = "";
    document.getElementById("usuarioActivo").value = "true";

    document.querySelectorAll('.checkbox-almacen').forEach(chk => {
        chk.checked = false;
    });

    document.getElementById("usuarioSalidaEntreAlmacenes").checked = true;
    ocultarAlertaUsuario();
}

async function editarUsuario(id) {
    await cargarAlmacenesParaUsuario();

    const res = await fetch(`/api/usuarios/${id}`, { credentials: "include" });
    if (!res.ok) {
        mostrarErrorUsuario(await leerMensajeErrorUsuario(res) || "No se pudo cargar el usuario.");
        return;
    }

    const u = await res.json();

    document.getElementById("usuarioId").value = u.id || "";
    document.getElementById("usuarioNombre").value = u.nombre || "";
    document.getElementById("usuarioApellido").value = u.apellido || "";
    document.getElementById("usuarioUsername").value = u.username || "";
    document.getElementById("usuarioPassword").value = "";
    document.getElementById("usuarioCorreo").value = u.correo || "";
    document.getElementById("usuarioDni").value = u.dni || "";
    document.getElementById("usuarioTelefono").value = u.telefono || "";
    document.getElementById("usuarioActivo").value = String(u.activo);

    const rol = rolesGlobal.find(r => r.nombre === u.rolNombre);
    document.getElementById("usuarioRol").value = rol ? rol.id : "";

    const select = document.getElementById("usuarioAlmacenes");
    if (u.almacenIds) {
        document.querySelectorAll('.checkbox-almacen').forEach(chk => {
            chk.checked = u.almacenIds.includes(Number(chk.value));
        });
    }

    document.getElementById("usuarioSalidaEntreAlmacenes").checked =
        u.puedeSalidaEntreAlmacenes ?? true;

    ocultarAlertaUsuario();
    modalUsuario.show();
}

async function guardarUsuario() {
    const id = document.getElementById("usuarioId").value;
	const payload = {
	    nombre: document.getElementById("usuarioNombre").value.trim(),
	    apellido: document.getElementById("usuarioApellido").value.trim(),
	    username: document.getElementById("usuarioUsername").value.trim(),
	    password: document.getElementById("usuarioPassword").value,
	    correo: document.getElementById("usuarioCorreo").value.trim() || null,
	    dni: document.getElementById("usuarioDni").value.trim() || null,
	    telefono: document.getElementById("usuarioTelefono").value.trim() || null,
	    rolId: Number(document.getElementById("usuarioRol").value || 0),
	    activo: document.getElementById("usuarioActivo").value === "true",

	    
	    puedeSalidaEntreAlmacenes: document.getElementById("usuarioSalidaEntreAlmacenes").checked,
	    almacenIds: obtenerAlmacenesSeleccionados()
	};

    try {
        ocultarAlertaUsuario();
        mostrarCargandoUsuario(id ? "Guardando cambios..." : "Creando usuario...");

        let res;

        if (!id) {
            res = await fetch("/api/usuarios", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                credentials: "include",
                body: JSON.stringify(payload)
            });
        } else {
            res = await fetch(`/api/usuarios/${id}/admin`, {
                method: "PUT",
                headers: { "Content-Type": "application/json" },
                credentials: "include",
                body: JSON.stringify(payload)
            });
        }

        if (!res.ok) {
            throw new Error(await leerMensajeErrorUsuario(res) || "No se pudo guardar el usuario.");
        }

        const cambioClave = Boolean(payload.password);
        modalUsuario.hide();
        await cargarUsuarios();

        mostrarExitoUsuario(id
            ? (cambioClave ? "Usuario actualizado y contraseña cambiada." : "Usuario actualizado correctamente.")
            : "Usuario creado correctamente.");
    } catch (error) {
        cerrarCargandoUsuario();
        // El mensaje se deja dentro del modal, que sigue abierto con los datos escritos
        mostrarAlertaUsuario(error.message || "No se pudo guardar el usuario.");
    }
}

async function cambiarEstadoUsuario(id, activo) {
    const usuario = usuariosGlobal.find(u => String(u.id) === String(id));
    const nombre = usuario ? `${usuario.nombre || ""} ${usuario.apellido || ""}`.trim() : "este usuario";

    const ok = await confirmarSwalUsuario(
        activo ? "¿Activar el usuario?" : "¿Desactivar el usuario?",
        activo
            ? `${nombre} volverá a poder iniciar sesión.`
            : `${nombre} no podrá iniciar sesión hasta que lo actives de nuevo.`,
        activo ? "Sí, activar" : "Sí, desactivar");

    if (!ok) return;

    try {
        mostrarCargandoUsuario(activo ? "Activando usuario..." : "Desactivando usuario...");

        const res = await fetch(`/api/usuarios/${id}/estado?activo=${activo}`, {
            method: "PATCH",
            credentials: "include"
        });

        if (!res.ok) {
            throw new Error(await leerMensajeErrorUsuario(res) || "No se pudo actualizar el estado.");
        }

        await cargarUsuarios();
        mostrarExitoUsuario(activo ? "Usuario activado." : "Usuario desactivado.");
    } catch (error) {
        cerrarCargandoUsuario();
        mostrarErrorUsuario(error.message || "No se pudo actualizar el estado.");
    }
}

function configurarBuscadorUsuarios() {
    const input = document.getElementById("buscadorUsuario");
    if (!input) return;

    input.addEventListener("input", function () {
        buscarUsuariosEnServidor(this.value.trim());
    });
}

const buscarUsuariosEnServidor = conRetardo((texto) => {
    paginadorUsuarios?.buscar(texto);
});

/* ---------------------------------------------------------------------
 *  Avisos
 *  Los errores de validacion del formulario se quedan dentro del modal,
 *  para no tapar lo que el usuario acaba de escribir. Todo lo demas usa
 *  SweetAlert, igual que el resto del sistema.
 * ------------------------------------------------------------------- */

function mostrarCargandoUsuario(titulo = "Procesando...") {
    Swal.fire({
        title: titulo,
        text: "Por favor espera",
        allowOutsideClick: false,
        allowEscapeKey: false,
        showConfirmButton: false,
        didOpen: () => Swal.showLoading()
    });
}

function cerrarCargandoUsuario() {
    Swal.close();
}

function mostrarExitoUsuario(mensaje = "Operación realizada correctamente") {
    Swal.fire({
        title: "¡Buen trabajo!",
        text: mensaje,
        icon: "success",
        timer: 1800,
        showConfirmButton: false
    });
}

function mostrarErrorUsuario(mensaje = "Ocurrió un error") {
    Swal.fire({
        title: "Error",
        text: mensaje,
        icon: "error",
        confirmButtonText: "Entendido"
    });
}

async function confirmarSwalUsuario(titulo, texto, confirmText = "Sí, continuar") {
    const result = await Swal.fire({
        title: titulo,
        text: texto,
        icon: "question",
        showCancelButton: true,
        confirmButtonText: confirmText,
        cancelButtonText: "Volver",
        reverseButtons: true,
        focusCancel: true
    });

    return result.isConfirmed;
}

/** El servidor responde el error en texto plano, no en JSON. */
async function leerMensajeErrorUsuario(response) {
    try {
        const texto = await response.text();
        if (!texto) return null;
        try {
            const data = JSON.parse(texto);
            return data?.message || data?.error || texto;
        } catch {
            return texto;
        }
    } catch {
        return null;
    }
}

function mostrarAlertaUsuario(msg) {
    const box = document.getElementById("usuarioAlert");
    if (!box) return;
    box.textContent = msg;
    box.classList.remove("d-none");
}

function ocultarAlertaUsuario() {
    const box = document.getElementById("usuarioAlert");
    if (!box) return;
    box.textContent = "";
    box.classList.add("d-none");
}

function escapeHtml(texto) {
    return String(texto || "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

window.abrirModalUsuario = abrirModalUsuario;
window.editarUsuario = editarUsuario;
window.guardarUsuario = guardarUsuario;
window.cambiarEstadoUsuario = cambiarEstadoUsuario;