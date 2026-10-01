(() => {

    let rolesGlobal = [];
    let rolSeleccionadoId = null;
    let rolSeleccionado = null;
    let modalRol = null;

    async function initRoles() {
        modalRol = new bootstrap.Modal(document.getElementById("modalRol"));
        await cargarRoles();

        if (typeof aplicarPermisosEnVista === "function") {
            aplicarPermisosEnVista();
        }
    }

    async function cargarRoles() {
        const res = await fetch("/api/roles", { credentials: "include" });

        if (!res.ok) {
            mostrarErrorRol(await leerMensajeErrorRol(res) || "No se pudieron cargar los roles.");
            return;
        }

        rolesGlobal = await res.json();
        renderListaRoles();
    }

    function renderListaRoles() {
        const cont = document.getElementById("listaRoles");
        if (!cont) return;

        cont.innerHTML = "";

        if (!rolesGlobal.length) {
            cont.innerHTML = `<div class="dashboard-empty-row">No hay roles disponibles.</div>`;
            return;
        }

        rolesGlobal.forEach(r => {
            const btn = document.createElement("button");
            btn.type = "button";
            btn.className = "role-item-btn";
            btn.innerHTML = `
                <div class="role-item-title">${escapeHtml(r.nombre || "Rol")}</div>
                <div class="role-item-meta">
                    ${(r.descripcion && escapeHtml(r.descripcion)) || "Rol configurable"}
                </div>
            `;

            btn.addEventListener("click", () => seleccionarRol(r, btn));
            cont.appendChild(btn);
        });
    }

    async function seleccionarRol(rol, el) {
        rolSeleccionadoId = rol.id;
        rolSeleccionado = rol;

        document.querySelectorAll(".role-item-btn").forEach(i => i.classList.remove("active"));
        el.classList.add("active");

        const subtitulo = document.getElementById("rolesSubtitulo");
        if (subtitulo) {
            subtitulo.textContent = `Configurando permisos para el rol ${rol.nombre}.`;
        }

        const bloqueNombre = document.getElementById("bloqueNombreRol");
        const nombreInput = document.getElementById("nombreRolInput");
        const hint = document.getElementById("rolesNombreHint");
        const btnGuardarPermisos = document.getElementById("btnGuardarPermisosRol");

        if (bloqueNombre) bloqueNombre.classList.remove("d-none");
        if (nombreInput) nombreInput.value = rol.nombre || "";

		const esRolProtegido = ["ADMINISTRADOR"].includes(String(rol.nombre || "").toUpperCase());

		if (hint) {
		    hint.textContent = esRolProtegido
		        ? "Este rol tiene acceso total del sistema. Puedes cambiar el nombre, pero no modificar sus permisos."
		        : "Puedes cambiar el nombre y configurar los permisos de este rol.";
		}

		if (btnGuardarPermisos) {
		    btnGuardarPermisos.disabled = esRolProtegido;
		    btnGuardarPermisos.classList.toggle("disabled", esRolProtegido);
		}

		await cargarPermisosPorRol(rol.id, esRolProtegido);

        if (typeof aplicarPermisosEnVista === "function") {
            aplicarPermisosEnVista();
        }
    }

    async function cargarPermisosPorRol(rolId, deshabilitado = false) {
        const res = await fetch(`/api/permisos/rol/${rolId}`, {
            credentials: "include"
        });

        if (!res.ok) {
            mostrarErrorRol("No se pudieron cargar los permisos del rol.");
            return;
        }

        const data = await res.json();
        renderPermisos(data, deshabilitado);
    }

    function renderPermisos(lista, deshabilitado = false) {
        const cont = document.getElementById("contenedorPermisos");
        if (!cont) return;

        cont.innerHTML = "";

        if (!lista.length) {
            cont.innerHTML = `<div class="dashboard-empty-row">No hay permisos configurados.</div>`;
            return;
        }

        const agrupados = {};

        lista.forEach(p => {
            if (!agrupados[p.modulo]) {
                agrupados[p.modulo] = [];
            }
            agrupados[p.modulo].push(p);
        });

        Object.keys(agrupados).forEach(modulo => {
            const permisos = agrupados[modulo];

            const card = document.createElement("div");
            card.className = "roles-modulo-card";

            card.innerHTML = `
                <div class="roles-modulo-head">
                    <h6 class="roles-modulo-title">${escapeHtml(modulo)}</h6>
                    <span class="roles-modulo-count">${permisos.length} permiso(s)</span>
                </div>

                <div class="roles-check-list">
                    ${permisos.map(p => `
                        <div class="roles-check-item ${deshabilitado ? "disabled-role" : ""}">
                            <div class="roles-check-label">
                                <span class="roles-check-title">${escapeHtml(p.accion)}</span>
                                <span class="roles-check-meta">${escapeHtml(p.codigo || "")}</span>
                            </div>

                            <input
                                class="form-check-input roles-switch permiso-check"
                                type="checkbox"
                                value="${p.id}"
                                ${p.asignado ? "checked" : ""}
                                ${deshabilitado ? "disabled" : ""}>
                        </div>
                    `).join("")}
                </div>
            `;

            cont.appendChild(card);
        });
    }

    async function guardarPermisosRol() {
        if (!rolSeleccionadoId || !rolSeleccionado) {
            mostrarInfoRol("Selecciona un rol primero.");
            return;
        }

		const esRolProtegido = ["ADMINISTRADOR"].includes(String(rolSeleccionado.nombre || "").toUpperCase());
		if (esRolProtegido) {
		    mostrarInfoRol("No se pueden modificar los permisos de este rol.");
		    return;
		}

        const checks = document.querySelectorAll(".permiso-check:checked");
        const ids = [...checks].map(c => Number(c.value));

        // Cambiar permisos afecta a todos los que tengan el rol, no solo a uno
        const ok = await confirmarSwalRol(
            "¿Guardar los permisos?",
            ids.length === 0
                ? `El rol ${rolSeleccionado.nombre} se quedará sin ningún permiso: quien lo tenga no podrá entrar a ninguna sección.`
                : `El rol ${rolSeleccionado.nombre} quedará con ${ids.length} permiso(s). El cambio afecta a todos los usuarios que lo tengan asignado.`,
            "Sí, guardar");

        if (!ok) return;

        try {
            mostrarCargandoRol("Guardando permisos...");

            const res = await fetch(`/api/permisos/rol/${rolSeleccionadoId}`, {
                method: "PUT",
                headers: { "Content-Type": "application/json" },
                credentials: "include",
                body: JSON.stringify({
                    permisoIds: ids
                })
            });

            if (!res.ok) {
                throw new Error(await leerMensajeErrorRol(res) || "No se pudo guardar.");
            }

            await cargarPermisosPorRol(rolSeleccionadoId, false);
            mostrarExitoRol("Permisos actualizados correctamente.");
        } catch (error) {
            cerrarCargandoRol();
            mostrarErrorRol(error.message || "No se pudo guardar.");
        }
    }

    async function guardarNombreRol() {
        if (!rolSeleccionadoId || !rolSeleccionado) {
            mostrarInfoRol("Selecciona un rol primero.");
            return;
        }

        const nombre = document.getElementById("nombreRolInput")?.value?.trim();

        if (!nombre) {
            mostrarInfoRol("Ingresa un nombre válido.");
            return;
        }

        if (nombre === rolSeleccionado.nombre) {
            mostrarInfoRol("El nombre no ha cambiado.");
            return;
        }

        const ok = await confirmarSwalRol(
            "¿Renombrar el rol?",
            `"${rolSeleccionado.nombre}" pasará a llamarse "${nombre}".`,
            "Sí, renombrar");

        if (!ok) return;

        let res;
        try {
            mostrarCargandoRol("Renombrando el rol...");

            res = await fetch(`/api/roles/${rolSeleccionadoId}/nombre`, {
                method: "PATCH",
                headers: { "Content-Type": "application/json" },
                credentials: "include",
                body: JSON.stringify({ nombre })
            });

            if (!res.ok) {
                throw new Error(await leerMensajeErrorRol(res) || "No se pudo actualizar el nombre del rol.");
            }
        } catch (error) {
            cerrarCargandoRol();
            mostrarErrorRol(error.message || "No se pudo actualizar el nombre del rol.");
            return;
        }

        const actualizado = await res.json();
        rolSeleccionado = actualizado;

        await cargarRoles();

        const nuevoBtn = [...document.querySelectorAll(".role-item-btn")]
            .find(btn => btn.querySelector(".role-item-title")?.textContent?.trim() === actualizado.nombre);

        if (nuevoBtn) {
            nuevoBtn.classList.add("active");
        }

        const subtitulo = document.getElementById("rolesSubtitulo");
        if (subtitulo) {
            subtitulo.textContent = `Configurando permisos para el rol ${actualizado.nombre}.`;
        }

        mostrarExitoRol("Nombre del rol actualizado correctamente.");
    }

    function abrirModalRol() {
        document.getElementById("nuevoRolNombre").value = "";
        document.getElementById("nuevoRolDescripcion").value = "";
        ocultarAlertaRol();
        modalRol.show();
    }

    async function guardarNuevoRol() {
        const nombre = document.getElementById("nuevoRolNombre")?.value?.trim();
        const descripcion = document.getElementById("nuevoRolDescripcion")?.value?.trim();

        if (!nombre) {
            mostrarAlertaRol("Ingresa un nombre para el rol.");
            return;
        }

        const res = await fetch("/api/roles", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            credentials: "include",
            body: JSON.stringify({
                nombre,
                descripcion
            })
        });

        const text = await res.text();
        let data = null;

        try {
            data = text ? JSON.parse(text) : null;
        } catch {
            data = null;
        }

        if (!res.ok) {
            mostrarAlertaRol(data?.message || text || "No se pudo crear el rol.");
            return;
        }

        modalRol.hide();
        await cargarRoles();

        const btn = [...document.querySelectorAll(".role-item-btn")]
            .find(b => b.querySelector(".role-item-title")?.textContent?.trim() === data.nombre);

        if (btn) {
            btn.click();
        }

        mostrarExitoRol(`Rol "${data.nombre}" creado correctamente.`);
    }

    /* -----------------------------------------------------------------
     *  Avisos
     *  Lo que se escribe en el modal de "nuevo rol" se avisa dentro del
     *  propio modal; el resto usa SweetAlert como todo el sistema.
     * --------------------------------------------------------------- */

    function mostrarCargandoRol(titulo = "Procesando...") {
        Swal.fire({
            title: titulo,
            text: "Por favor espera",
            allowOutsideClick: false,
            allowEscapeKey: false,
            showConfirmButton: false,
            didOpen: () => Swal.showLoading()
        });
    }

    function cerrarCargandoRol() {
        Swal.close();
    }

    function mostrarExitoRol(mensaje = "Operación realizada correctamente") {
        Swal.fire({
            title: "¡Buen trabajo!",
            text: mensaje,
            icon: "success",
            timer: 1800,
            showConfirmButton: false
        });
    }

    function mostrarErrorRol(mensaje = "Ocurrió un error") {
        Swal.fire({
            title: "Error",
            text: mensaje,
            icon: "error",
            confirmButtonText: "Entendido"
        });
    }

    function mostrarInfoRol(mensaje = "Verifica la información") {
        Swal.fire({
            title: "Atención",
            text: mensaje,
            icon: "warning",
            confirmButtonText: "Entendido"
        });
    }

    async function confirmarSwalRol(titulo, texto, confirmText = "Sí, continuar") {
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
    async function leerMensajeErrorRol(response) {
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

    function mostrarAlertaRol(msg) {
        const box = document.getElementById("alertRol");
        if (!box) return;
        box.textContent = msg;
        box.classList.remove("d-none");
    }

    function ocultarAlertaRol() {
        const box = document.getElementById("alertRol");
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

    window.initRoles = initRoles;
    window.guardarPermisosRol = guardarPermisosRol;
    window.guardarNombreRol = guardarNombreRol;
    window.abrirModalRol = abrirModalRol;
    window.guardarNuevoRol = guardarNuevoRol;

})();