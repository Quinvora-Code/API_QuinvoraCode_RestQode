let localesGlobal = [];          // solo la pagina visible
let paginadorLocales = null;
let almacenesLocalesGlobal = [];
let modalLocalInstance = null;
let areasTemporalesCrud = [];


async function initLocales() {
    inicializarModalLocal();
    await cargarAlmacenesLocalesCrud();
    configurarBuscadorLocal();
    initTablaLocales();
}

function initTablaLocales() {
    paginadorLocales = TablaPaginada.crear({
        tabla: 'tablaLocales',
        etiqueta: 'locales',
        mensajeVacio: 'No hay locales registrados con ese criterio.',
        iconoVacio: 'bi-shop',
        url: ({ page, size, busqueda }) =>
            `/api/locales/paginado?page=${page}&size=${size}&busqueda=${busqueda}`,
        render: filaLocal,
        onDatos: (data) => { localesGlobal = data.content || []; }
    });

    paginadorLocales.cargar();
}

function inicializarModalLocal() {
    const modal = document.getElementById("modalLocal");
    if (!modal) return;
    modalLocalInstance = new bootstrap.Modal(modal);
}

async function cargarLocalesCrud() {
    if (paginadorLocales) await paginadorLocales.recargar();
}

function filaLocal(l) {
    return `
        <tr>
            <td>${l.id ?? "-"}</td>
            <td class="fw-semibold" title="${escapeHtmlLocal(l.nombre || "")}">${escapeHtmlLocal(l.nombre || "-")}</td>
            <td title="${escapeHtmlLocal(l.ubicacion || "")}">${escapeHtmlLocal(l.ubicacion || "-")}</td>
            <td title="${escapeHtmlLocal(l.almacenNombre || "")}">${escapeHtmlLocal(l.almacenNombre || "Sin almacén")}</td>
            <td class="td-ancho-auto">
                <span class="badge ${l.activo ? 'badge-soft-success' : 'badge-soft-danger'}">
                    ${l.activo ? 'Activo' : 'Inactivo'}
                </span>
            </td>
            <td>${formatearFechaLocal(l.fechaCreacion)}</td>
            <td class="td-acciones">
                <div class="d-flex justify-content-center gap-2 flex-nowrap">
                    <button class="btn btn-sm btn-outline-primary" title="Editar" onclick="editarLocal(${l.id})">
                        <i class="bi bi-pencil-square"></i>
                    </button>
                    <button class="btn btn-sm btn-outline-danger" title="Desactivar"
                            onclick='desactivarLocalCrud(${l.id}, ${JSON.stringify(l.nombre || "")})'>
                        <i class="bi bi-x-circle"></i>
                    </button>
                </div>
            </td>
        </tr>
    `;
}

async function cargarAlmacenesLocalesCrud() {
    try {
        const res = await fetch("/api/almacenes");
        if (!res.ok) throw new Error("No se pudieron cargar los almacenes.");

        almacenesLocalesGlobal = await res.json();

        const select = document.getElementById("localAlmacenId");
        if (!select) return;

        select.innerHTML = `<option value="">Seleccione almacén</option>`;

        almacenesLocalesGlobal
            .filter(a => a.activo !== false)
            .forEach(a => {
                select.innerHTML += `<option value="${a.id}">${escapeHtmlLocal(a.nombre || "")}</option>`;
            });
    } catch (error) {
        console.error(error);
        mostrarErrorLocal(error.message || "No se pudieron cargar los almacenes.");
    }
}

function configurarBuscadorLocal() {
    const input = document.getElementById("buscadorLocal");
    const btnLimpiar = document.getElementById("limpiarBuscadorLocal");
    if (!input) return;

    input.addEventListener("input", function () {
        const texto = this.value.trim();
        if (btnLimpiar) btnLimpiar.classList.toggle("d-none", !texto);
        buscarLocalesEnServidor(texto);
    });
}

const buscarLocalesEnServidor = conRetardo((texto) => {
    paginadorLocales?.buscar(texto);
});

function limpiarBuscadorLocal() {
    const input = document.getElementById("buscadorLocal");
    const btnLimpiar = document.getElementById("limpiarBuscadorLocal");

    if (input) input.value = "";
    if (btnLimpiar) btnLimpiar.classList.add("d-none");

    paginadorLocales?.buscar("");
}

function abrirModalLocal() {
    limpiarFormularioLocal();
    setTituloModalLocal("Nuevo Local", "Completa la información del local.");
    modalLocalInstance?.show();
}

async function editarLocal(id) {
    let local;
    try {
        // El listado paginado trae los campos aplanados; para editar se pide el registro completo
        const res = await fetch(`/api/locales/${id}`);
        if (!res.ok) throw new Error();
        local = await res.json();
    } catch (error) {
        mostrarErrorLocal("No se encontró el local seleccionado.");
        return;
    }

    limpiarFormularioLocal();
    setTituloModalLocal("Editar Local", "Actualiza la información del local.");

    document.getElementById("localId").value = local.id ?? "";
    document.getElementById("localNombre").value = local.nombre ?? "";
    document.getElementById("localUbicacion").value = local.ubicacion ?? "";
    document.getElementById("localActivo").value = String(Boolean(local.activo));
    document.getElementById("localAlmacenId").value = local.almacen?.id ? String(local.almacen.id) : "";

    const check = document.getElementById("localTieneAreas");
    if (check) {
        check.checked = !!local.tieneAreas;
        toggleSeccionAreasCrud();
    }

    if (local.areas && local.areas.length > 0) {
        areasTemporalesCrud = local.areas.map(a => ({ id: a.id, nombre: a.nombre }));
        renderListaAreasCrud();
    }

    modalLocalInstance?.show();
}

async function guardarLocal() {
    if (!validarFormularioLocal()) return;

    const id = document.getElementById("localId").value;
    const tieneAreas = document.getElementById("localTieneAreas")?.checked || false;

    if (tieneAreas && areasTemporalesCrud.length === 0) {
        mostrarInfoLocal("Si activas el manejo de áreas, debes registrar al menos una.");
        return;
    }

    const payload = {
        nombre: document.getElementById("localNombre").value.trim(),
        ubicacion: document.getElementById("localUbicacion").value.trim(),
        activo: document.getElementById("localActivo").value === "true",
        almacen: {
            id: Number(document.getElementById("localAlmacenId").value)
        },
        tieneAreas: tieneAreas,
        areas: tieneAreas ? areasTemporalesCrud : []
    };

    try {
        mostrarCargandoLocal(id ? "Guardando cambios..." : "Creando local...");

        const res = await fetch(id ? `/api/locales/${id}` : "/api/locales", {
            method: id ? "PUT" : "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });

        if (!res.ok) {
            const msg = await leerMensajeErrorLocal(res);
            throw new Error(msg || "No se pudo guardar el local.");
        }

        cerrarCargandoLocal();
        modalLocalInstance?.hide();
        await cargarLocalesCrud();
        mostrarExitoLocal(id ? "Local actualizado correctamente." : "Local creado correctamente.");
    } catch (error) {
        console.error(error);
        cerrarCargandoLocal();
        mostrarErrorLocal(error.message || "No se pudo guardar el local.");
    }
}
async function desactivarLocalCrud(id, nombre) {
    const ok = await confirmarSwalLocal(
        "Desactivar local",
        `Se desactivará "${nombre || "este local"}".`,
        "Sí, desactivar"
    );

    if (!ok) return;

    try {
        mostrarCargandoLocal("Desactivando local...");

        const res = await fetch(`/api/locales/${id}`, {
            method: "DELETE"
        });

        if (!res.ok) {
            const msg = await leerMensajeErrorLocal(res);
            throw new Error(msg || "No se pudo desactivar el local.");
        }

        cerrarCargandoLocal();
        await cargarLocalesCrud();
        mostrarExitoLocal("Local desactivado correctamente.");
    } catch (error) {
        console.error(error);
        cerrarCargandoLocal();
        mostrarErrorLocal(error.message || "No se pudo desactivar el local.");
    }
}

function validarFormularioLocal() {
    const nombre = document.getElementById("localNombre")?.value.trim() || "";
    const ubicacion = document.getElementById("localUbicacion")?.value.trim() || "";
    const almacenId = document.getElementById("localAlmacenId")?.value || "";

    if (nombre.length < 2) {
        mostrarInfoLocal("El nombre del local debe tener al menos 2 caracteres.");
        return false;
    }

    if (ubicacion.length < 2) {
        mostrarInfoLocal("La ubicación debe tener al menos 2 caracteres.");
        return false;
    }

    if (!almacenId) {
        mostrarInfoLocal("Selecciona el almacén asociado al local.");
        return false;
    }

    return true;
}

function limpiarFormularioLocal() {
    document.getElementById("localId").value = "";
    document.getElementById("localNombre").value = "";
    document.getElementById("localUbicacion").value = "";
    document.getElementById("localActivo").value = "true";
    document.getElementById("localAlmacenId").value = "";

    const check = document.getElementById("localTieneAreas");
    if (check) check.checked = false;
    areasTemporalesCrud = [];
    toggleSeccionAreasCrud();
}

function setTituloModalLocal(titulo, subtitulo) {
    const modal = document.getElementById("modalLocal");
    if (!modal) return;

    const tituloEl = modal.querySelector(".modal-title");
    const subEl = modal.querySelector(".modal-header small");

    if (tituloEl) tituloEl.textContent = titulo;
    if (subEl) subEl.textContent = subtitulo;
}

function formatearFechaLocal(valor) {
    if (!valor) return "-";

    const fecha = new Date(valor);
    return fecha.toLocaleString("es-PE", {
        day: "2-digit",
        month: "2-digit",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit"
    });
}

function escapeHtmlLocal(texto) {
    return String(texto || "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

function mostrarCargandoLocal(titulo = "Procesando...") {
    Swal.fire({
        title: titulo,
        text: "Por favor espera",
        allowOutsideClick: false,
        allowEscapeKey: false,
        showConfirmButton: false,
        didOpen: () => Swal.showLoading()
    });
}

function cerrarCargandoLocal() {
    Swal.close();
}

function mostrarExitoLocal(mensaje = "Operación realizada correctamente") {
    Swal.fire({
        title: "¡Buen trabajo!",
        text: mensaje,
        icon: "success",
        timer: 1800,
        showConfirmButton: false
    });
}

function mostrarErrorLocal(mensaje = "Ocurrió un error") {
    Swal.fire({
        title: "Error",
        text: mensaje,
        icon: "error",
        confirmButtonText: "Entendido"
    });
}

function mostrarInfoLocal(mensaje = "Verifica la información") {
    Swal.fire({
        title: "Atención",
        text: mensaje,
        icon: "warning",
        confirmButtonText: "Entendido"
    });
}

async function confirmarSwalLocal(titulo, texto, confirmText = "Sí, continuar") {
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

async function leerMensajeErrorLocal(response) {
    try {
        const text = await response.text();
        return text || null;
    } catch {
        return null;
    }
}

function toggleSeccionAreasCrud() {
    const check = document.getElementById("localTieneAreas");
    const seccion = document.getElementById("seccionAreasCrud");
    if (check && seccion) {
        seccion.classList.toggle("d-none", !check.checked);
        if (!check.checked) {
            areasTemporalesCrud = [];
            renderListaAreasCrud();
        }
    }
}

function agregarAreaAListaCrud() {
    const input = document.getElementById("inputNuevaAreaCrud");
    const nombre = input?.value.trim();
    if (!nombre) return;

    if (areasTemporalesCrud.some(a => a.nombre.toLowerCase() === nombre.toLowerCase())) {
        mostrarInfoLocal("Esta área ya ha sido agregada.");
        return;
    }

    areasTemporalesCrud.push({ id: null, nombre: nombre });
    input.value = "";
    renderListaAreasCrud();
}

function eliminarAreaDeListaCrud(index) {
    areasTemporalesCrud.splice(index, 1);
    renderListaAreasCrud();
}

function renderListaAreasCrud() {
    const lista = document.getElementById("listaAreasCrud");
    if (!lista) return;
    lista.innerHTML = "";

    if (areasTemporalesCrud.length === 0) {
        lista.innerHTML = `<li class="list-group-item text-muted small text-center py-2">No hay áreas agregadas todavía.</li>`;
        return;
    }

    areasTemporalesCrud.forEach((area, index) => {
        lista.innerHTML += `
            <li class="list-group-item d-flex justify-content-between align-items-center py-1 px-3 small">
                <span><i class="bi bi-geo-alt text-secondary me-2"></i>${escapeHtmlLocal(area.nombre)}</span>
                <button type="button" class="btn btn-link text-danger p-0 border-0" onclick="eliminarAreaDeListaCrud(${index})">
                    <i class="bi bi-trash-fill"></i>
                </button>
            </li>
        `;
    });
}