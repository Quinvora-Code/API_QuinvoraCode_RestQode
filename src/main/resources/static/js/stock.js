let stockGlobal = [];            // solo la pagina visible
let paginadorStock = null;
let almacenesStockGlobal = [];
let productosStockGlobal = [];
let proveedoresStockGlobal = [];

let modalAsignacionStockInstance = null;
let modalProveedorStockInstance = null;

async function initStock() {
    inicializarModalesStock();
    await cargarCatalogosStock();
    initTablaStock();
    configurarFiltrosStock();
}

function initTablaStock() {
    paginadorStock = TablaPaginada.crear({
        tabla: 'tablaStock',
        etiqueta: 'asignaciones',
        mensajeVacio: 'No hay productos asignados a almacenes con ese criterio.',
        iconoVacio: 'bi-boxes',
        url: ({ page, size, busqueda, almacenId }) =>
            `/api/stock/paginado?page=${page}&size=${size}&busqueda=${busqueda}&almacenId=${almacenId || 0}`,
        filtros: { almacenId: 0 },
        render: filaStock,
        onDatos: (data) => { stockGlobal = data.content || []; }
    });

    paginadorStock.cargar();
}

function inicializarModalesStock() {
    const modalAsignacion = document.getElementById("modalAsignacionStock");
    const modalProveedor = document.getElementById("modalProveedorStock");

    if (modalAsignacion) {
        modalAsignacionStockInstance = new bootstrap.Modal(modalAsignacion);
    }

    if (modalProveedor) {
        modalProveedorStockInstance = new bootstrap.Modal(modalProveedor);
    }
}

async function cargarCatalogosStock() {
    try {
		const [resAlmacenes, resProductos, resProveedores] = await Promise.all([
		    fetch("/api/almacenes/mis-almacenes", { credentials: "include" }),
		    fetch("/api/productos", { credentials: "include" }),
		    fetch("/api/proveedores", { credentials: "include" })
		]);

        almacenesStockGlobal = resAlmacenes.ok ? await resAlmacenes.json() : [];
        const productosJson = resProductos.ok ? await resProductos.json() : [];
        productosStockGlobal = (productosJson.content || productosJson || []).filter(p => p.activo !== false);
        proveedoresStockGlobal = resProveedores.ok ? await resProveedores.json() : [];

        cargarAlmacenesFiltroStock();
        cargarSelectAlmacenesStock();
        cargarSelectProductosStock();
        cargarSelectProveedoresStock();
    } catch (error) {
        console.error(error);
        mostrarErrorStock("No se pudieron cargar los catálogos necesarios.");
    }
}

/** Recarga manteniendo la pagina actual. */
async function cargarStock() {
    if (paginadorStock) await paginadorStock.recargar();
}

function cargarAlmacenesFiltroStock() {
    const select = document.getElementById("filtroAlmacen");
    if (!select) return;

    select.innerHTML = `<option value="">Todos los almacenes</option>`;

    almacenesStockGlobal
        .filter(a => a.activo !== false)
        .forEach(a => {
            select.innerHTML += `<option value="${a.id}">${escapeHtmlStock(a.nombre)}</option>`;
        });
}

function cargarSelectAlmacenesStock() {
    const select = document.getElementById("stockAlmacenId");
    if (!select) return;

    select.innerHTML = `<option value="">Seleccione almacén</option>`;

    almacenesStockGlobal
        .filter(a => a.activo !== false)
        .forEach(a => {
            select.innerHTML += `<option value="${a.id}">${escapeHtmlStock(a.nombre)}</option>`;
        });
}

function cargarSelectProductosStock() {
    const select = document.getElementById("stockProductoId");
    if (!select) return;

    select.innerHTML = `<option value="">Seleccione producto</option>`;

    productosStockGlobal.forEach(p => {
        select.innerHTML += `<option value="${p.id}">${escapeHtmlStock(p.nombre)}</option>`;
    });
}

function cargarSelectProveedoresStock() {
    const selectAsignacion = document.getElementById("stockProveedorId");
    const selectEdicion = document.getElementById("editarStockProveedorId");

    if (selectAsignacion) {
        selectAsignacion.innerHTML = `<option value="">Sin proveedor</option>`;
        proveedoresStockGlobal
            .filter(p => p.activo !== false)
            .forEach(p => {
                selectAsignacion.innerHTML += `<option value="${p.id}">${escapeHtmlStock(p.nombre)}</option>`;
            });
    }

    if (selectEdicion) {
        selectEdicion.innerHTML = `<option value="">Sin proveedor</option>`;
        proveedoresStockGlobal
            .filter(p => p.activo !== false)
            .forEach(p => {
                selectEdicion.innerHTML += `<option value="${p.id}">${escapeHtmlStock(p.nombre)}</option>`;
            });
    }
}

function configurarFiltrosStock() {
    document.getElementById("buscadorStock")?.addEventListener("input", filtrarStock);
    document.getElementById("filtroAlmacen")?.addEventListener("change", () => {
        const almacenId = document.getElementById("filtroAlmacen")?.value || 0;
        paginadorStock?.filtrar({ almacenId });
    });
}

function filtrarStock() {
    buscarStockEnServidor(document.getElementById("buscadorStock")?.value || "");
}

const buscarStockEnServidor = conRetardo((texto) => {
    paginadorStock?.buscar(texto);
});

function obtenerEstadoStock(cantidad, stockMinimo) {
    const cant = Number(cantidad ?? 0);
    const min = Number(stockMinimo ?? 0);

    if (cant < min) {
        return {
            badgeClass: "stock-badge-low",
            rowClass: "stock-row-low",
            icon: "bi bi-exclamation-triangle-fill"
        };
    }

    if (cant === min) {
        return {
            badgeClass: "stock-badge-min",
            rowClass: "stock-row-min",
            icon: "bi bi-exclamation-circle-fill"
        };
    }

    return {
        badgeClass: "stock-badge-ok",
        rowClass: "",
        icon: "bi bi-check-circle-fill"
    };
}

function filaStock(s) {
    // Si el almacén tiene su propio mínimo (política), manda ese; si no, el del producto
    const stockMinimo = Number(s.politicaMinimo ?? s.stockMinimo ?? 0);
    const cantidad = Number(s.cantidad ?? 0);
    const estado = obtenerEstadoStock(cantidad, stockMinimo);

    return `
        <tr class="${estado.rowClass}">
            <td>${s.productoId ?? "N/A"}</td>
            <td class="fw-semibold" title="${escapeHtmlStock(s.productoNombre || "")}">${escapeHtmlStock(s.productoNombre || "N/A")}</td>
            <td title="${escapeHtmlStock(s.productoDescripcion || "")}">${escapeHtmlStock(s.productoDescripcion || "-")}</td>
            <td>${escapeHtmlStock(s.unidadMedida || "-")}</td>
            <td>${s.politicaMinimo ?? stockMinimo}</td>
            <td>
                ${s.politicaMaximo != null
                    ? `<span class="fw-semibold">${s.politicaMaximo}</span>`
                    : `<span class="text-muted" title="Lo calcula el sistema según el consumo">automático</span>`}
            </td>
            <td title="${escapeHtmlStock(s.almacenNombre || "")}">${escapeHtmlStock(s.almacenNombre || "N/A")}</td>
            <td title="${escapeHtmlStock(s.proveedorNombre || "")}">${escapeHtmlStock(s.proveedorNombre || "Sin proveedor")}</td>
            <td class="td-ancho-auto">
                <span class="stock-badge ${estado.badgeClass}">
                    <i class="${estado.icon} me-2"></i>
                    ${cantidad}
                </span>
            </td>
            <td class="td-acciones">
                <button
                    class="btn btn-sm btn-outline-primary"
                    title="Cambiar proveedor"
                    onclick="abrirModalEditarProveedor(${s.productoId}, ${s.almacenId}, ${s.proveedorId ?? 'null'})"
                >
                    <i class="bi bi-pencil-square"></i>
                </button>
                <button
                    class="btn btn-sm btn-outline-secondary"
                    title="Política de reposición (mínimo y máximo)"
                    onclick='abrirModalPoliticaStock(${JSON.stringify({
                        productoId: s.productoId,
                        almacenId: s.almacenId,
                        productoNombre: s.productoNombre || "",
                        almacenNombre: s.almacenNombre || "",
                        minimo: s.politicaMinimo ?? null,
                        maximo: s.politicaMaximo ?? null,
                        dias: s.diasCobertura ?? null,
                        automatica: s.politicaAutomatica !== false
                    })})'
                >
                    <i class="bi bi-sliders"></i>
                </button>
            </td>
        </tr>
    `;
}

function abrirModalAsignacionStock() {
    document.getElementById("stockAlmacenId").value = "";
    document.getElementById("stockProductoId").value = "";
    document.getElementById("stockProveedorId").value = "";
    modalAsignacionStockInstance?.show();
}

async function guardarAsignacionStock() {
    const almacenId = document.getElementById("stockAlmacenId")?.value;
    const productoId = document.getElementById("stockProductoId")?.value;
    const proveedorId = document.getElementById("stockProveedorId")?.value;

    if (!almacenId) {
        mostrarInfoStock("Selecciona un almacén.");
        return;
    }

    if (!productoId) {
        mostrarInfoStock("Selecciona un producto.");
        return;
    }

    try {
        mostrarCargandoStock("Asignando producto al almacén...");

        const params = new URLSearchParams({
            almacenId,
            productoId
        });

        if (proveedorId) {
            params.append("proveedorId", proveedorId);
        }

		const res = await fetch(`/api/stock/asignar?${params.toString()}`, {
		    method: "POST",
		    credentials: "include"
		});

        if (!res.ok) {
            const msg = await leerMensajeErrorStock(res);
            throw new Error(msg || "No se pudo asignar el producto.");
        }

        cerrarCargandoStock();
        modalAsignacionStockInstance?.hide();
        await cargarStock();
        mostrarExitoStock("Producto asignado correctamente al almacén.");
    } catch (error) {
        console.error(error);
        cerrarCargandoStock();
        mostrarErrorStock(error.message || "No se pudo asignar el producto.");
    }
}

function abrirModalEditarProveedor(productoId, almacenId, proveedorId) {
    document.getElementById("editarStockProductoId").value = productoId;
    document.getElementById("editarStockAlmacenId").value = almacenId;
    document.getElementById("editarStockProveedorId").value = proveedorId && proveedorId !== "null" ? String(proveedorId) : "";
    modalProveedorStockInstance?.show();
}

async function guardarProveedorStock() {
    const productoId = document.getElementById("editarStockProductoId")?.value;
    const almacenId = document.getElementById("editarStockAlmacenId")?.value;
    const proveedorId = document.getElementById("editarStockProveedorId")?.value;

    try {
        mostrarCargandoStock("Actualizando proveedor...");

        const params = new URLSearchParams({
            productoId,
            almacenId
        });

        if (proveedorId) {
            params.append("proveedorId", proveedorId);
        }

		const res = await fetch(`/api/stock/proveedor?${params.toString()}`, {
		    method: "PATCH",
		    credentials: "include"
		});

        if (!res.ok) {
            const msg = await leerMensajeErrorStock(res);
            throw new Error(msg || "No se pudo actualizar el proveedor.");
        }

        cerrarCargandoStock();
        modalProveedorStockInstance?.hide();
        await cargarStock();
        mostrarExitoStock("Proveedor actualizado correctamente.");
    } catch (error) {
        console.error(error);
        cerrarCargandoStock();
        mostrarErrorStock(error.message || "No se pudo actualizar el proveedor.");
    }
}

function escapeHtmlStock(texto) {
    return String(texto || "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

function mostrarCargandoStock(titulo = "Procesando...") {
    Swal.fire({
        title: titulo,
        text: "Por favor espera",
        allowOutsideClick: false,
        allowEscapeKey: false,
        showConfirmButton: false,
        didOpen: () => Swal.showLoading()
    });
}

function cerrarCargandoStock() {
    Swal.close();
}

function mostrarExitoStock(mensaje = "Operación realizada correctamente") {
    Swal.fire({
        title: "¡Buen trabajo!",
        text: mensaje,
        icon: "success",
        timer: 1800,
        showConfirmButton: false
    });
}

function mostrarErrorStock(mensaje = "Ocurrió un error") {
    Swal.fire({
        title: "Error",
        text: mensaje,
        icon: "error",
        confirmButtonText: "Entendido"
    });
}

function mostrarInfoStock(mensaje = "Verifica la información") {
    Swal.fire({
        title: "Atención",
        text: mensaje,
        icon: "warning",
        confirmButtonText: "Entendido"
    });
}

async function leerMensajeErrorStock(response) {
    try {
        return await response.text();
    } catch {
        return null;
    }
}
/* =====================================================================
 *  Politica de reposicion (stock minimo y maximo por almacen)
 *  Alimenta la compra sugerida de la pantalla de Ingresos.
 * ===================================================================== */

let modalPoliticaStockInstance = null;

function abrirModalPoliticaStock(datos) {
    document.getElementById("politicaProductoId").value = datos.productoId;
    document.getElementById("politicaAlmacenId").value = datos.almacenId;
    document.getElementById("politicaMinimo").value = datos.minimo ?? "";
    document.getElementById("politicaMaximo").value = datos.maximo ?? "";
    document.getElementById("politicaDiasCobertura").value = datos.dias ?? "";
    document.getElementById("politicaAutomatica").checked = datos.automatica !== false;

    const subtitulo = document.getElementById("politicaStockSubtitulo");
    if (subtitulo) subtitulo.textContent = `${datos.productoNombre} · ${datos.almacenNombre}`;

    alternarPoliticaStock();

    modalPoliticaStockInstance = modalPoliticaStockInstance
        || new bootstrap.Modal(document.getElementById("modalPoliticaStock"));
    modalPoliticaStockInstance.show();
}

/** Con politica automatica los campos quedan como referencia; con manual son obligatorios. */
function alternarPoliticaStock() {
    const automatica = document.getElementById("politicaAutomatica")?.checked;
    const ayuda = document.getElementById("politicaAyuda");

    ["politicaMinimo", "politicaMaximo", "politicaDiasCobertura"].forEach(id => {
        const campo = document.getElementById(id);
        if (campo) campo.disabled = automatica && id !== "politicaDiasCobertura";
    });

    if (ayuda) {
        ayuda.textContent = automatica
            ? "El sistema calcula el mínimo y el máximo con el consumo real del almacén y el tiempo de entrega del proveedor."
            : "Se usarán exactamente el mínimo y el máximo que escribas. El stock máximo es obligatorio.";
    }
}

async function guardarPoliticaStock() {
    const automatica = document.getElementById("politicaAutomatica")?.checked;
    const cuerpo = {
        productoId: document.getElementById("politicaProductoId")?.value,
        almacenId: document.getElementById("politicaAlmacenId")?.value,
        stockMinimo: document.getElementById("politicaMinimo")?.value || null,
        stockMaximo: document.getElementById("politicaMaximo")?.value || null,
        diasCobertura: document.getElementById("politicaDiasCobertura")?.value || null,
        automatica: automatica
    };

    if (!automatica && !cuerpo.stockMaximo) {
        Swal.fire({ icon: "info", title: "Falta el stock máximo", text: "Con política manual el stock máximo es obligatorio.", confirmButtonColor: "#7a1c1c" });
        return;
    }

    try {
        mostrarCargandoStock("Guardando política...");
        const res = await fetch("/api/stock/politica", {
            method: "PUT",
            headers: { "Content-Type": "application/json" },
            credentials: "include",
            body: JSON.stringify(cuerpo)
        });

        const texto = await res.text();
        if (!res.ok) throw new Error(texto || "No se pudo guardar la política.");

        cerrarCargandoStock();
        modalPoliticaStockInstance?.hide();
        Swal.fire({ icon: "success", title: "Política guardada", timer: 1500, showConfirmButton: false });
        await cargarStock();

    } catch (error) {
        cerrarCargandoStock();
        console.error(error);
        Swal.fire({ icon: "error", title: "Error", text: error.message || "No se pudo guardar la política.", confirmButtonColor: "#7a1c1c" });
    }
}
