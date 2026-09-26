let almacenesAuditoriaGlobal = [];
let proveedoresAuditoriaGlobal = [];
let auditoriaProductosGlobal = [];        // solo la pagina visible
let paginadorAuditoria = null;

/**
 * La tabla esta paginada, asi que los cambios no pueden vivir en la fila:
 * aqui se acumulan los productos que el usuario marco/desmarco en cualquier
 * pagina, y al guardar se envian solo esos.
 */
let cambiosAuditoria = new Map();

async function initStockAuditoria() {
    await cargarCatalogosAuditoriaStock();
    configurarEventosAuditoriaStock();
}

async function cargarCatalogosAuditoriaStock() {
    try {
        const [resAlmacenes, resProveedores] = await Promise.all([
            fetch("/api/almacenes/mis-almacenes", { credentials: "include" }),
            fetch("/api/proveedores", { credentials: "include" })
        ]);

        almacenesAuditoriaGlobal = resAlmacenes.ok ? await resAlmacenes.json() : [];
        proveedoresAuditoriaGlobal = resProveedores.ok ? await resProveedores.json() : [];

        const select = document.getElementById("auditoriaAlmacenId");
        if (select) {
            select.innerHTML = `<option value="">Seleccione almacén</option>`;
            almacenesAuditoriaGlobal
                .filter(a => a.activo !== false)
                .forEach(a => {
                    select.innerHTML += `<option value="${a.id}">${escapeHtmlAuditoria(a.nombre)}</option>`;
                });
        }

        const selectProveedor = document.getElementById("auditoriaProveedorId");
        if (selectProveedor) {
            selectProveedor.innerHTML = `<option value="">Todos los proveedores</option><option value="__SIN_PROVEEDOR__">Sin proveedor</option>`;
            proveedoresAuditoriaGlobal
                .filter(p => p.activo !== false)
                .forEach(p => {
                    selectProveedor.innerHTML += `<option value="${p.id}">${escapeHtmlAuditoria(p.nombre)}</option>`;
                });
        }
    } catch (error) {
        console.error(error);
        mostrarErrorAuditoriaStock("No se pudieron cargar los catálogos.");
    }
}

function configurarEventosAuditoriaStock() {
    document.getElementById("auditoriaAlmacenId")?.addEventListener("change", function () {
        actualizarFlujoAuditoriaStock();
        cambiosAuditoria.clear();

        const almacenId = this.value;
        if (!almacenId) {
            auditoriaProductosGlobal = [];
            document.querySelector("#tablaAuditoriaStock tbody").innerHTML = `
                <tr class="tabla-paginada-vacia">
                    <td colspan="7">
                        <div class="tabla-paginada-vacia-contenido">
                            <i class="bi bi-building"></i>
                            <span>Selecciona un almacén para auditar sus productos.</span>
                        </div>
                    </td>
                </tr>`;
            actualizarResumenAuditoriaStock(0);
            return;
        }

        cargarAuditoriaStockPorAlmacen(almacenId);
    });

    document.getElementById("buscadorAuditoriaStock")?.addEventListener("input", filtrarAuditoriaStock);
    document.getElementById("auditoriaProveedorId")?.addEventListener("change", function () {
        const almacenId = document.getElementById("auditoriaAlmacenId")?.value;
        if (!almacenId) return;
        if (!paginadorAuditoria) {
            cargarAuditoriaStockPorAlmacen(almacenId);
            return;
        }
        const proveedorId = this.value === "__SIN_PROVEEDOR__" ? "" : this.value;
        paginadorAuditoria.filtrar({
            almacenId,
            proveedorId: proveedorId || "",
            sinProveedor: this.value === "__SIN_PROVEEDOR__"
        });
    });
}

function cargarAuditoriaStockPorAlmacen(almacenId) {
    const proveedorSeleccionado = document.getElementById("auditoriaProveedorId")?.value || "";
    const sinProveedor = proveedorSeleccionado === "__SIN_PROVEEDOR__";
    const proveedorId = sinProveedor ? "" : proveedorSeleccionado;

    if (!paginadorAuditoria) {
        paginadorAuditoria = TablaPaginada.crear({
            tabla: 'tablaAuditoriaStock',
            etiqueta: 'productos',
            mensajeVacio: 'No hay productos que coincidan con la búsqueda.',
            iconoVacio: 'bi-box-seam',
            filasFijas: 10,
            url: ({ page, size, busqueda, almacenId, proveedorId, sinProveedor }) => {
                let url = `/api/stock/auditoria-paginada/${almacenId}?page=${page}&size=${size}&busqueda=${busqueda}`;
                if (proveedorId) url += `&proveedorId=${encodeURIComponent(proveedorId)}`;
                if (sinProveedor) url += '&sinProveedor=true';
                return url;
            },
            filtros: { almacenId, proveedorId, sinProveedor },
            render: filaAuditoria,
            transformar: aplicarCambioPendiente,
            onDatos: (data) => {
                auditoriaProductosGlobal = paginadorAuditoria.contenido;
                actualizarResumenAuditoriaStock(data.totalElements);
            }
        });
        paginadorAuditoria.cargar();
        return;
    }

    paginadorAuditoria.filtrar({ almacenId, proveedorId, sinProveedor });
}

/** Sobrepone al dato del servidor lo que el usuario ya cambio en esta sesion. */
function aplicarCambioPendiente(item) {
    const pendiente = cambiosAuditoria.get(Number(item.productoId));
    return {
        ...item,
        asignado: pendiente ? pendiente.asignado : Boolean(item.asignado),
        proveedorId: pendiente ? (pendiente.proveedorId ?? "") : (item.proveedorId ?? "")
    };
}

function filaAuditoria(item) {
    const proveedoresOptions = [
        `<option value="">Sin proveedor</option>`,
        ...proveedoresAuditoriaGlobal
            .filter(p => p.activo !== false)
            .map(p => `<option value="${p.id}" ${String(item.proveedorId) === String(p.id) ? "selected" : ""}>${escapeHtmlAuditoria(p.nombre)}</option>`)
    ].join("");

    const cantidad = Number(item.cantidad || 0);

    return `
        <tr>
            <td>
                <div class="form-check d-flex justify-content-center">
                    <input
                        class="form-check-input auditoria-check"
                        type="checkbox"
                        ${item.asignado ? "checked" : ""}
                        onchange="toggleAsignacionAuditoria(${item.productoId}, this.checked)"
                    >
                </div>
            </td>
            <td class="fw-semibold text-start" title="${escapeHtmlAuditoria(item.productoNombre || "")}">${escapeHtmlAuditoria(item.productoNombre || "-")}</td>
            <td class="text-start" title="${escapeHtmlAuditoria(item.productoDescripcion || "")}">${escapeHtmlAuditoria(item.productoDescripcion || "-")}</td>
            <td>${escapeHtmlAuditoria(item.categoriaNombre || "-")}</td>
            <td>${escapeHtmlAuditoria(item.unidadMedida || "-")}</td>
            <td class="td-ancho-auto">
                <select
                    class="form-select form-select-sm"
                    onchange="cambiarProveedorAuditoria(${item.productoId}, this.value)"
                    ${!item.asignado ? "disabled" : ""}
                >
                    ${proveedoresOptions}
                </select>
            </td>
            <td class="td-ancho-auto">
                <span class="auditoria-stock-chip ${cantidad > 0 ? 'auditoria-stock-chip-ok' : 'auditoria-stock-chip-zero'}">
                    ${cantidad}
                </span>
            </td>
        </tr>
    `;
}

function toggleAsignacionAuditoria(productoId, checked) {
    const item = auditoriaProductosGlobal.find(x => Number(x.productoId) === Number(productoId));
    if (!item) return;

    item.asignado = checked;
    if (!checked) item.proveedorId = "";

    registrarCambioAuditoria(item);
    paginadorAuditoria?.pintar();
    actualizarResumenAuditoriaStock();
}

function cambiarProveedorAuditoria(productoId, proveedorId) {
    const item = auditoriaProductosGlobal.find(x => Number(x.productoId) === Number(productoId));
    if (!item) return;

    item.proveedorId = proveedorId || "";
    registrarCambioAuditoria(item);
    actualizarResumenAuditoriaStock();
}

function registrarCambioAuditoria(item) {
    cambiosAuditoria.set(Number(item.productoId), {
        productoId: Number(item.productoId),
        asignado: !!item.asignado,
        proveedorId: item.proveedorId || ""
    });
}

function filtrarAuditoriaStock() {
    buscarAuditoriaEnServidor(document.getElementById("buscadorAuditoriaStock")?.value || "");
}

const buscarAuditoriaEnServidor = conRetardo((texto) => {
    paginadorAuditoria?.buscar(texto);
});

function actualizarFlujoAuditoriaStock() {
    const select = document.getElementById("auditoriaAlmacenId");
    const box = document.getElementById("auditoriaAlmacenNombre");

    if (!box || !select) return;

    const texto = select.options[select.selectedIndex]?.text || "Selecciona un almacén para comenzar";
    box.textContent = select.value ? texto : "Selecciona un almacén para comenzar";
}

function actualizarResumenAuditoriaStock(totalProductos) {
    const resumen = document.getElementById("resumenAuditoriaStock");
    if (!resumen) return;

    const total = totalProductos ?? paginadorAuditoria?.totalElements ?? 0;
    const pendientes = cambiosAuditoria.size;
    const asignar = [...cambiosAuditoria.values()].filter(c => c.asignado).length;

    resumen.innerHTML = `
        <strong>${total}</strong> producto(s) en el almacén ·
        Cambios sin guardar: <strong class="${pendientes ? 'text-danger' : ''}">${pendientes}</strong>
        ${pendientes ? `(${asignar} para asignar, ${pendientes - asignar} para quitar)` : ''}
    `;
}

function restaurarAuditoriaStock() {
    cambiosAuditoria.clear();
    paginadorAuditoria?.recargar();
    actualizarResumenAuditoriaStock();
}

async function abrirConfirmacionGuardarAuditoriaStock() {
    const almacenId = document.getElementById("auditoriaAlmacenId")?.value;
    if (!almacenId) {
        mostrarInfoAuditoriaStock("Selecciona un almacén para guardar la auditoría.");
        return;
    }

    if (cambiosAuditoria.size === 0) {
        mostrarInfoAuditoriaStock("No hay cambios pendientes por guardar.");
        return;
    }

    const ok = await Swal.fire({
        title: "Guardar auditoría",
        text: "Se aplicarán los cambios de asignación y proveedor para este almacén.",
        icon: "question",
        showCancelButton: true,
        confirmButtonText: "Continuar",
        cancelButtonText: "Volver",
        reverseButtons: true
    });

    if (!ok.isConfirmed) return;

    const ok2 = await Swal.fire({
        title: "Confirmación final",
        text: "¿Deseas guardar definitivamente los cambios realizados?",
        icon: "warning",
        showCancelButton: true,
        confirmButtonText: "Sí, guardar",
        cancelButtonText: "Cancelar",
        reverseButtons: true
    });

    if (!ok2.isConfirmed) return;

    await guardarAuditoriaStock();
}

async function guardarAuditoriaStock() {
    const almacenId = document.getElementById("auditoriaAlmacenId")?.value;

    try {
        mostrarCargandoAuditoriaStock("Guardando auditoría...");

        // Solo se envian los productos que el usuario cambio en esta sesion
        const payload = {
            almacenId: Number(almacenId),
            items: [...cambiosAuditoria.values()].map(x => ({
                productoId: x.productoId,
                asignado: x.asignado,
                proveedorId: x.proveedorId ? Number(x.proveedorId) : null
            }))
        };

		const res = await fetch("/api/stock/auditoria/guardar", {
		    method: "POST",
		    headers: {
		        "Content-Type": "application/json"
		    },
		    credentials: "include",
		    body: JSON.stringify(payload)
		});

        if (!res.ok) {
            const msg = await res.text();
            throw new Error(msg || "No se pudo guardar la auditoría.");
        }

        cerrarCargandoAuditoriaStock();

        await Swal.fire({
            title: "¡Cambios guardados!",
            text: "La asignación del almacén fue actualizada correctamente.",
            icon: "success",
            timer: 1800,
            showConfirmButton: false
        });

        cambiosAuditoria.clear();
        await paginadorAuditoria?.recargar();
        actualizarResumenAuditoriaStock();
    } catch (error) {
        console.error(error);
        cerrarCargandoAuditoriaStock();
        mostrarErrorAuditoriaStock(error.message || "No se pudo guardar la auditoría.");
    }
}

function escapeHtmlAuditoria(texto) {
    return String(texto || "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

function mostrarCargandoAuditoriaStock(titulo = "Procesando...") {
    Swal.fire({
        title: titulo,
        text: "Por favor espera",
        allowOutsideClick: false,
        allowEscapeKey: false,
        showConfirmButton: false,
        didOpen: () => Swal.showLoading()
    });
}

function cerrarCargandoAuditoriaStock() {
    Swal.close();
}

function mostrarErrorAuditoriaStock(mensaje) {
    Swal.fire({
        title: "Error",
        text: mensaje,
        icon: "error",
        confirmButtonText: "Entendido"
    });
}

function mostrarInfoAuditoriaStock(mensaje) {
    Swal.fire({
        title: "Atención",
        text: mensaje,
        icon: "warning",
        confirmButtonText: "Entendido"
    });
}