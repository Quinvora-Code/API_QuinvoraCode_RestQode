let proveedoresGlobal = [];      // solo la pagina visible
let paginadorProveedores = null;
let modalProveedorInstance = null;

async function initProveedores() {
    inicializarModalProveedor();
    configurarBuscadorProveedor();
    initTablaProveedores();
}

function initTablaProveedores() {
    paginadorProveedores = TablaPaginada.crear({
        tabla: 'tablaProveedores',
        etiqueta: 'proveedores',
        mensajeVacio: 'No hay proveedores que coincidan con la búsqueda.',
        iconoVacio: 'bi-truck',
        url: ({ page, size, busqueda }) =>
            `/api/proveedores/paginado?page=${page}&size=${size}&busqueda=${busqueda}`,
        render: filaProveedor,
        onDatos: (data) => { proveedoresGlobal = data.content || []; }
    });

    paginadorProveedores.cargar();
}

function inicializarModalProveedor() {
    const modal = document.getElementById("modalProveedor");
    if (!modal) return;
    modalProveedorInstance = new bootstrap.Modal(modal);
}

async function cargarProveedoresCrud() {
    if (paginadorProveedores) await paginadorProveedores.recargar();
}

function filaProveedor(p) {
    return `
        <tr>
            <td>${p.id ?? "-"}</td>
            <td class="fw-semibold" title="${escapeHtmlProveedor(p.nombre || "")}">${escapeHtmlProveedor(p.nombre || "-")}</td>
            <td>${escapeHtmlProveedor(p.ruc || "-")}</td>
            <td>${escapeHtmlProveedor(p.telefono || "-")}</td>
            <td title="${escapeHtmlProveedor(p.correo || "")}">${escapeHtmlProveedor(p.correo || "-")}</td>
            <td title="${escapeHtmlProveedor(p.direccion || "")}">${escapeHtmlProveedor(p.direccion || "-")}</td>
            <td class="td-ancho-auto">
                <span class="badge ${p.activo ? 'badge-soft-success' : 'badge-soft-danger'}">
                    ${p.activo ? 'Activo' : 'Inactivo'}
                </span>
            </td>
            <td>${formatearFechaProveedor(p.fechaCreacion)}</td>
            <td class="td-acciones">
                <div class="d-flex justify-content-center gap-2 flex-wrap">
                    <button class="btn btn-sm btn-outline-secondary" title="Productos que ofrece"
                            onclick='abrirProductosProveedor(${p.id}, ${JSON.stringify(p.nombre || "")})'>
                        <i class="bi bi-box-seam"></i>
                    </button>
                    <button class="btn btn-sm btn-outline-primary" title="Editar" onclick="editarProveedor(${p.id})">
                        <i class="bi bi-pencil-square"></i>
                    </button>
                    <button class="btn btn-sm btn-outline-danger" title="Desactivar"
                            onclick='eliminarProveedorCrud(${p.id}, ${JSON.stringify(p.nombre || "")})'>
                        <i class="bi bi-x-circle"></i>
                    </button>
                </div>
            </td>
        </tr>
    `;
}

function configurarBuscadorProveedor() {
    const input = document.getElementById("buscadorProveedor");
    const btnLimpiar = document.getElementById("limpiarBuscadorProveedor");
    if (!input) return;

    input.addEventListener("input", function () {
        const texto = this.value.trim();
        if (btnLimpiar) btnLimpiar.classList.toggle("d-none", !texto);
        buscarProveedoresEnServidor(texto);
    });
}

const buscarProveedoresEnServidor = conRetardo((texto) => {
    paginadorProveedores?.buscar(texto);
});

function limpiarBuscadorProveedor() {
    const input = document.getElementById("buscadorProveedor");
    const btnLimpiar = document.getElementById("limpiarBuscadorProveedor");

    if (input) input.value = "";
    if (btnLimpiar) btnLimpiar.classList.add("d-none");

    paginadorProveedores?.buscar("");
}

async function abrirModalProveedor() {
    limpiarFormularioProveedor();
    setTituloModalProveedor("Nuevo Proveedor", "Completa la información del proveedor.");

    const seleccion = await Swal.fire({
        title: 'Registro de Proveedor',
        text: '¿Cómo deseas registrar al proveedor?',
        icon: 'question',
        showCancelButton: true,
        confirmButtonText: 'Rellenar con RUC (Automático)',
        cancelButtonText: 'Registrar manualmente',
        confirmButtonColor: '#198754',
        cancelButtonColor: '#6c757d',
        reverseButtons: true
    });

    if (seleccion.isConfirmed) {
        solicitarRucInicial();
    } else if (seleccion.dismiss === Swal.DismissReason.cancel) {
        modalProveedorInstance?.show();
    }
}

async function solicitarRucInicial() {
    const { value: rucInput } = await Swal.fire({
        title: 'Consulta RUC Automática',
        input: 'text',
        inputLabel: 'Ingresa los 11 dígitos del RUC:',
        inputPlaceholder: '20601030013',
        showCancelButton: true,
        cancelButtonText: 'Cancelar',
        confirmButtonText: 'Consultar',
        inputValidator: (value) => {
            if (!/^\d{11}$/.test(value.trim())) {
                return '¡Debes ingresar un RUC válido de 11 números!';
            }
        }
    });

    if (rucInput) {
        await ejecutarConsultaRucProceso(rucInput.trim());
    }
}

async function ejecutarConsultaRucProceso(ruc) {
    try {
        Swal.fire({
            title: 'Consultando SUNAT...',
            text: 'Obteniendo datos de la empresa',
            allowOutsideClick: false,
            didOpen: () => {
                Swal.showLoading();
            }
        });

        const response = await fetch(`/api/proveedores/consultar-ruc/${ruc}`);

        if (!response.ok) {
            const errorMsg = await leerMensajeErrorProveedor(response);
            throw new Error(errorMsg || "No se pudo obtener la información del RUC.");
        }

        const data = await response.json();

        // Corrección: Leemos razon_social o razonSocial por si cambia el backend
        const razonSocial = data.razon_social || data.razonSocial || "";

        // Rellenamos los campos del modal en memoria
        document.getElementById("proveedorRuc").value = ruc;
        document.getElementById("proveedorNombre").value = razonSocial;

        let direccionCompleta = data.direccion || "";
        if (data.distrito && data.provincia) {
            // Limpiamos los guiones vacíos que a veces manda la SUNAT
            if (direccionCompleta === "-") direccionCompleta = "";
            direccionCompleta += ` ${data.distrito}, ${data.provincia}`;
        }
        document.getElementById("proveedorDireccion").value = direccionCompleta.trim();

        // Rellenamos los nuevos campos de SUNAT
        document.getElementById("proveedorEstadoSunat").value = data.estado || "No especificado";
        document.getElementById("proveedorCondicionSunat").value = data.condicion || "No especificado";

        document.getElementById("proveedorTelefono").value = "";
        document.getElementById("proveedorCorreo").value = "";

        await Swal.fire({
            title: '¡Consulta Exitosa!',
            text: `Se encontraron datos para: ${razonSocial}`,
            icon: 'success',
            timer: 2000,
            showConfirmButton: false
        });

        modalProveedorInstance?.show();

    } catch (error) {
        // Si falla la consulta, informamos y permitimos reintentar o ir a manual
        const reintentar = await Swal.fire({
            title: 'Error de consulta',
            text: error.message,
            icon: 'error',
            showCancelButton: true,
            confirmButtonText: 'Intentar de nuevo',
            cancelButtonText: 'Ir a registro manual'
        });

        if (reintentar.isConfirmed) {
            solicitarRucInicial();
        } else {
            modalProveedorInstance?.show();
        }
    }
}

// 4. FUNCIÓN PARA EL BOTÓN INLINE (Si se equivoca dentro del modal o entró por manual)
async function consultarRucDesdeModal() {
    const rucInput = document.getElementById("proveedorRuc").value.trim();
    const btnInline = document.getElementById("btnConsultarRucInline");

    if (!/^\d{11}$/.test(rucInput)) {
        mostrarInfoProveedor("Ingresa 11 números en el campo RUC antes de consultar.");
        return;
    }

    try {
        // Estado de carga en el botón pequeño
        btnInline.disabled = true;
        btnInline.innerHTML = '<span class="spinner-border spinner-border-sm" aria-hidden="true"></span>...';

        const response = await fetch(`/api/proveedores/consultar-ruc/${rucInput}`);

        if (!response.ok) {
            const errorMsg = await leerMensajeErrorProveedor(response);
            throw new Error(errorMsg || "RUC no encontrado.");
        }

        const data = await response.json();
        const razonSocial = data.razon_social || data.razonSocial || "";

        // Volvemos a rellenar o corregir los campos del formulario abierto
        document.getElementById("proveedorNombre").value = razonSocial;

        let direccionCompleta = data.direccion || "";
        if (data.distrito && data.provincia) {
            if (direccionCompleta === "-") direccionCompleta = "";
            direccionCompleta += ` ${data.distrito}, ${data.provincia}`;
        }
        document.getElementById("proveedorDireccion").value = direccionCompleta.trim();

        document.getElementById("proveedorEstadoSunat").value = data.estado || "No especificado";
        document.getElementById("proveedorCondicionSunat").value = data.condicion || "No especificado";

        mostrarExitoProveedor("Datos del proveedor actualizados desde SUNAT.");

    } catch (error) {
        mostrarErrorProveedor(error.message);
    } finally {
        // Restauramos el botón inline
        btnInline.disabled = false;
        btnInline.innerHTML = '<i class="bi bi-search me-1"></i> SUNAT';
    }
}

function editarProveedor(id) {
    const proveedor = proveedoresGlobal.find(p => Number(p.id) === Number(id));
    if (!proveedor) {
        mostrarErrorProveedor("No se encontró el proveedor seleccionado.");
        return;
    }

    limpiarFormularioProveedor();
    setTituloModalProveedor("Editar Proveedor", "Actualiza la información del proveedor.");

    document.getElementById("proveedorId").value = proveedor.id ?? "";
    document.getElementById("proveedorNombre").value = proveedor.nombre ?? "";
    document.getElementById("proveedorRuc").value = proveedor.ruc ?? "";
    document.getElementById("proveedorTelefono").value = proveedor.telefono ?? "";
    document.getElementById("proveedorCorreo").value = proveedor.correo ?? "";
    document.getElementById("proveedorDireccion").value = proveedor.direccion ?? "";
    document.getElementById("proveedorActivo").value = String(Boolean(proveedor.activo));
    document.getElementById("proveedorEstadoSunat").value = proveedor.estadoSunat ?? "";
    document.getElementById("proveedorCondicionSunat").value = proveedor.condicionSunat ?? "";

    modalProveedorInstance?.show();
}

async function guardarProveedor() {
    if (!validarFormularioProveedor()) return;

    const id = document.getElementById("proveedorId").value;

    const payload = {
        nombre: document.getElementById("proveedorNombre").value.trim(),
        ruc: normalizarCampoProveedor(document.getElementById("proveedorRuc").value),
        telefono: normalizarCampoProveedor(document.getElementById("proveedorTelefono").value),
        correo: normalizarCampoProveedor(document.getElementById("proveedorCorreo").value),
        direccion: normalizarCampoProveedor(document.getElementById("proveedorDireccion").value),

        estadoSunat: normalizarCampoProveedor(document.getElementById("proveedorEstadoSunat").value),
        condicionSunat: normalizarCampoProveedor(document.getElementById("proveedorCondicionSunat").value),

        activo: document.getElementById("proveedorActivo").value === "true"
    };

    try {
        mostrarCargandoProveedor(id ? "Guardando cambios..." : "Creando proveedor...");

        const res = await fetch(id ? `/api/proveedores/${id}` : "/api/proveedores", {
            method: id ? "PUT" : "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });

        if (!res.ok) {
            const msg = await leerMensajeErrorProveedor(res);
            throw new Error(msg || "No se pudo guardar el proveedor.");
        }

        cerrarCargandoProveedor();
        modalProveedorInstance?.hide();
        await cargarProveedoresCrud();
        mostrarExitoProveedor(id ? "Proveedor actualizado correctamente." : "Proveedor creado correctamente.");
    } catch (error) {
        console.error(error);
        cerrarCargandoProveedor();
        mostrarErrorProveedor(error.message || "No se pudo guardar el proveedor.");
    }
}

async function eliminarProveedorCrud(id, nombre) {
    const ok = await confirmarSwalProveedor(
        "Desactivar proveedor",
        `Se desactivará "${nombre || "este proveedor"}".`,
        "Sí, desactivar"
    );

    if (!ok) return;

    try {
        mostrarCargandoProveedor("Desactivando proveedor...");

        const res = await fetch(`/api/proveedores/${id}`, {
            method: "DELETE"
        });

        if (!res.ok) {
            const msg = await leerMensajeErrorProveedor(res);
            throw new Error(msg || "No se pudo desactivar el proveedor.");
        }

        cerrarCargandoProveedor();
        await cargarProveedoresCrud();
        mostrarExitoProveedor("Proveedor desactivado correctamente.");
    } catch (error) {
        console.error(error);
        cerrarCargandoProveedor();
        mostrarErrorProveedor(error.message || "No se pudo desactivar el proveedor.");
    }
}

function validarFormularioProveedor() {
    const nombre = document.getElementById("proveedorNombre")?.value.trim() || "";
    const correo = document.getElementById("proveedorCorreo")?.value.trim() || "";

    if (nombre.length < 2) {
        mostrarInfoProveedor("El nombre del proveedor debe tener al menos 2 caracteres.");
        return false;
    }

    if (correo && !validarCorreoProveedor(correo)) {
        mostrarInfoProveedor("Ingresa un correo válido.");
        return false;
    }

    return true;
}

function validarCorreoProveedor(correo) {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(correo);
}

function normalizarCampoProveedor(valor) {
    const limpio = String(valor || "").trim();
    return limpio.length ? limpio : null;
}

function limpiarFormularioProveedor() {
    document.getElementById("proveedorId").value = "";
    document.getElementById("proveedorNombre").value = "";
    document.getElementById("proveedorRuc").value = "";
    document.getElementById("proveedorTelefono").value = "";
    document.getElementById("proveedorCorreo").value = "";
    document.getElementById("proveedorDireccion").value = "";
    document.getElementById("proveedorActivo").value = "true";
    document.getElementById("proveedorEstadoSunat").value = "";
    document.getElementById("proveedorCondicionSunat").value = "";
}

function setTituloModalProveedor(titulo, subtitulo) {
    const modal = document.getElementById("modalProveedor");
    if (!modal) return;

    const tituloEl = modal.querySelector(".modal-title");
    const subEl = modal.querySelector(".modal-header small");

    if (tituloEl) tituloEl.textContent = titulo;
    if (subEl) subEl.textContent = subtitulo;
}

function formatearFechaProveedor(valor) {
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

function escapeHtmlProveedor(texto) {
    return String(texto || "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

function mostrarCargandoProveedor(titulo = "Procesando...") {
    Swal.fire({
        title: titulo,
        text: "Por favor espera",
        allowOutsideClick: false,
        allowEscapeKey: false,
        showConfirmButton: false,
        didOpen: () => Swal.showLoading()
    });
}

function cerrarCargandoProveedor() {
    Swal.close();
}

function mostrarExitoProveedor(mensaje = "Operación realizada correctamente") {
    Swal.fire({
        title: "¡Buen trabajo!",
        text: mensaje,
        icon: "success",
        timer: 1800,
        showConfirmButton: false
    });
}

function mostrarErrorProveedor(mensaje = "Ocurrió un error") {
    Swal.fire({
        title: "Error",
        text: mensaje,
        icon: "error",
        confirmButtonText: "Entendido"
    });
}

function mostrarInfoProveedor(mensaje = "Verifica la información") {
    Swal.fire({
        title: "Atención",
        text: mensaje,
        icon: "warning",
        confirmButtonText: "Entendido"
    });
}

async function confirmarSwalProveedor(titulo, texto, confirmText = "Sí, continuar") {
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

async function leerMensajeErrorProveedor(response) {
    try {
        const text = await response.text();
        return text || null;
    } catch {
        return null;
    }
}

// ---------------- Productos por proveedor ----------------

let proveedorProductosId = null;
let catalogoProductosProveedor = [];

async function abrirProductosProveedor(proveedorId, nombre) {
    proveedorProductosId = proveedorId;
    document.getElementById("proveedorProductosNombre").textContent = nombre;
    limpiarFormProductoProveedor();

    if (!catalogoProductosProveedor.length) {
        catalogoProductosProveedor = await fetch("/api/productos").then(r => r.ok ? r.json() : []).catch(() => []);
    }
    document.getElementById("ppProducto").innerHTML = '<option value="">Seleccione producto</option>' +
        catalogoProductosProveedor.filter(x => x.activo !== false)
            .map(x => `<option value="${x.id}">${escapeHtmlProveedor(x.nombre)}</option>`).join("");

    await cargarProductosProveedor();
    bootstrap.Modal.getOrCreateInstance(document.getElementById("modalProductosProveedor")).show();
}

async function cargarProductosProveedor() {
    const filas = await (await fetch(`/api/proveedores/${proveedorProductosId}/productos`)).json();
    document.getElementById("tablaProductosProveedor").innerHTML = filas.length ? filas.map(f => `
        <tr>
            <td class="fw-semibold">${escapeHtmlProveedor(f.productoNombre)} ${f.preferido ? '<span class="badge badge-soft-success ms-1">Preferido</span>' : ''}</td>
            <td>${escapeHtmlProveedor(f.codigoProveedor || "-")}</td>
            <td class="text-end">${f.precioReferencial == null ? "-" : "S/ " + Number(f.precioReferencial).toFixed(2)}</td>
            <td class="text-end">${f.precioActual == null ? "-" : "S/ " + Number(f.precioActual).toFixed(2)}</td>
            <td class="text-center">${f.tiempoEntregaDias ?? "-"}</td>
            <td class="text-center">
                <button class="btn btn-sm btn-outline-primary" onclick='editarProductoProveedor(${JSON.stringify(f)})'><i class="bi bi-pencil-square"></i></button>
                <button class="btn btn-sm btn-outline-danger" onclick="quitarProductoProveedor(${f.id})"><i class="bi bi-x-lg"></i></button>
            </td>
        </tr>`).join("") : '<tr><td colspan="6" class="text-center text-muted">Este proveedor aún no tiene productos asociados.</td></tr>';
}

function limpiarFormProductoProveedor() {
    ["ppId", "ppPrecio", "ppDias", "ppCodigo"].forEach(id => document.getElementById(id).value = "");
    document.getElementById("ppProducto").value = "";
    document.getElementById("ppProducto").disabled = false;
    document.getElementById("ppPreferido").checked = false;
}

function editarProductoProveedor(f) {
    document.getElementById("ppId").value = f.id;
    document.getElementById("ppProducto").value = f.productoId;
    document.getElementById("ppProducto").disabled = true;
    document.getElementById("ppPrecio").value = f.precioReferencial ?? "";
    document.getElementById("ppDias").value = f.tiempoEntregaDias ?? "";
    document.getElementById("ppCodigo").value = f.codigoProveedor || "";
    document.getElementById("ppPreferido").checked = !!f.preferido;
}

async function guardarProductoProveedor() {
    const id = document.getElementById("ppId").value;
    try {
        const res = await fetch(`/api/proveedores/${proveedorProductosId}/productos`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                id: id ? Number(id) : null,
                productoId: document.getElementById("ppProducto").value,
                precioReferencial: document.getElementById("ppPrecio").value,
                tiempoEntregaDias: document.getElementById("ppDias").value,
                codigoProveedor: document.getElementById("ppCodigo").value,
                preferido: document.getElementById("ppPreferido").checked
            })
        });
        const texto = await res.text();
        if (!res.ok) throw new Error(texto);
        limpiarFormProductoProveedor();
        cargarProductosProveedor();
    } catch (error) {
        mostrarErrorProveedor(error.message);
    }
}

async function quitarProductoProveedor(id) {
    const ok = await Swal.fire({ title: "¿Desvincular el producto?", icon: "warning", showCancelButton: true, confirmButtonText: "Sí", cancelButtonText: "No", confirmButtonColor: "#dc2626" });
    if (!ok.isConfirmed) return;
    await fetch(`/api/proveedores/${proveedorProductosId}/productos/${id}`, { method: "DELETE" });
    cargarProductosProveedor();
}
