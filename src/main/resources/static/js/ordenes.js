let productosGlobal = [];
let ordenId = null;




let modalAccionOrdenInstance = null;
let modalLoadingOrdenInstance = null;
let accionPendienteOrden = null;

async function initOrdenes() {
    await cargarProveedoresOrden();
    await cargarAlmacenesOrden();
    configurarBuscador();
    renderizarEstadoOrden();
    actualizarResumenOrden();


    document.getElementById("almacenSelect")?.addEventListener("change", async function () {
        await cargarProductosPorAlmacenOrden();
        await cargarBorradorRemoto();
    });


    if (document.getElementById("almacenSelect")?.value) {
        await cargarProductosPorAlmacenOrden();
        await cargarBorradorRemoto();
    }

    const productoIdParaIngreso = sessionStorage.getItem("productoParaIngreso");
    if (productoIdParaIngreso) {
        sessionStorage.removeItem("productoParaIngreso");
        setTimeout(() => {
        const producto = productosGlobal.find(p => p.id === parseInt(productoIdParaIngreso));
            if (producto) {
                const input = document.getElementById("buscador");
                if (input) {
                    input.value = producto.nombre;
                    input.dispatchEvent(new Event('input'));
                    setTimeout(() => {
                        const primerResultado = document.querySelector('#resultados .list-group-item');
                        if (primerResultado) {
                            primerResultado.click();
                        }
                    }, 100);
                }
            }
        }, 500);
    }
}



async function cargarAlmacenesOrden() {
    try {

        let res = await fetch("/api/almacenes/mis-almacenes", { credentials: "include" })
        let data = await res.json();
        let select = document.getElementById("almacenSelect");
        if (!select) {
            return;
        }

        select.innerHTML = "";

        data.forEach(a => {

            select.innerHTML += `<option value="${a.id}">${a.nombre}</option>`;
        });

    } catch (error) {
        console.error("Error cargando almacenes:", error);
    }
}

async function cargarProductosPorAlmacenOrden() {
    const almacenId = document.getElementById("almacenSelect")?.value;

    productosGlobal = [];

    if (!almacenId) {
        return;
    }

    try {
        const res = await fetch(`/api/stock/almacen/${almacenId}`);
        if (!res.ok) throw new Error("No se pudieron cargar los productos del almacén.");

        const data = await res.json();

        productosGlobal = data
            .filter(s => s.producto && s.producto.activo !== false)
            .map(s => ({
                ...s.producto,
                proveedor: s.proveedor || null,
                stockActual: Number(s.cantidad || 0)
            }));
    } catch (error) {
        console.error(error);
        mostrarError(error.message || "No se pudieron cargar los productos del almacén.");
    }
}

function configurarBuscador() {
    const input = document.getElementById("buscador");
    const resultadosDiv = document.getElementById("resultados");

    if (!input || !resultadosDiv) return;

    input.addEventListener("input", function () {
		
		const almacenId = document.getElementById("almacenSelect")?.value;
		if (!almacenId) {
		    resultadosDiv.innerHTML = `
		        <div class="list-group-item text-muted small">
		            Selecciona un almacén para buscar productos.
		        </div>
		    `;
		    return;
		}
		
        const texto = this.value.toLowerCase().trim();
        resultadosDiv.innerHTML = "";

        if (!texto) return;

        const idsAgregados = obtenerProductosEnTabla().map(x => String(x.productoId));

        const filtrados = productosGlobal
            .filter(p => p.nombre.toLowerCase().includes(texto))
            .filter(p => !idsAgregados.includes(String(p.id)))
            .slice(0, 8);

        if (filtrados.length === 0) {
            resultadosDiv.innerHTML = `
                <div class="list-group-item text-muted small">
                    No se encontraron productos.
                </div>
            `;
            return;
        }

		filtrados.forEach(p => {
		    const item = document.createElement("button");
		    item.type = "button";
		    item.className = "list-group-item list-group-item-action d-flex justify-content-between align-items-center";

		    item.innerHTML = `
		        <div class="text-start">
		            <div class="fw-medium">${escapeHtml(p.nombre)}</div>
		            <small class="text-muted d-block">${escapeHtml(p.categoria?.nombre || "")}</small>
		        </div>

		        <div class="d-flex align-items-center gap-3 bloque-derecha">
		            <div class="precio-item">
		                <span class="label-precio">Precio:</span>
		                <span class="valor-precio">
		                    ${Number(p.precioActual || 0).toLocaleString('es-PE', {
		                        style: 'currency',
		                        currency: 'PEN'
		                    })}
		                </span>
		            </div>

		            <div class="text-end">
		                <small class="text-muted d-block">${escapeHtml(p.unidadMedida || "")}</small>
		            </div>
		        </div>
		    `;

		    item.onclick = () => {
		        agregarProductoTabla(p);
		        document.getElementById("buscador").value = "";
		        resultadosDiv.innerHTML = "";
		        document.getElementById("buscador").blur();
		    };

		    resultadosDiv.appendChild(item);
		});
    });

    input.addEventListener("keydown", function (e) {
        if (e.key === "Escape") {
            resultadosDiv.innerHTML = "";
        }
    });

    document.addEventListener("click", function (e) {
        if (!resultadosDiv.contains(e.target) && e.target !== input) {
            resultadosDiv.innerHTML = "";
        }
    });
}

function escapeHtml(texto) {
    return String(texto || "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

function mostrarExito(mensaje = "Operación realizada correctamente") {
    Swal.fire({
        title: "¡Buen trabajo!",
        text: mensaje,
        icon: "success",
        timer: 1800,
        showConfirmButton: false
    });
}

function mostrarError(mensaje = "Ocurrió un error") {
    Swal.fire({
        title: "Error",
        text: mensaje,
        icon: "error",
        confirmButtonText: "Entendido"
    });
}

function mostrarInfo(mensaje = "Verifica la información") {
    Swal.fire({
        title: "Atención",
        text: mensaje,
        icon: "warning",
        confirmButtonText: "Entendido"
    });
}

function agregarProductoTabla(producto) {
    const tbody = document.querySelector("#tablaProductos tbody");
    if (!tbody) return;

    const yaExiste = [...tbody.querySelectorAll("tr")].some(tr => {
        const td = tr.querySelector("td[data-id]");
        return td && String(td.dataset.id) === String(producto.id);
    });

    if (yaExiste) {
        mostrarToastOrden("Ese producto ya está en la lista.", "warning");
        return;
    }

    const fila = document.createElement("tr");
    const precioInicial = Number(producto.precioActual || 0);

    fila.innerHTML = `
        <td data-id="${producto.id}">${escapeHtml(producto.nombre)}</td>
        ${celdaProveedorFila(proveedorDelProducto(producto))}
        <td>
            <input type="number" class="form-control cantidad-item" min="0.01" step="0.01" value="1">
        </td>
        <td>
            <input type="number" class="form-control precio-item" min="0" step="0.01" value="${precioInicial}">
        </td>
        <td>
            <select class="form-select metodo-pago-item">
                <option value="EFECTIVO">EFECTIVO</option>
                <option value="YAPE">YAPE</option>
            </select>
        </td>
        <td class="importe-item text-end fw-semibold">S/ 0.00</td>
        <td>
            <button type="button" class="btn btn-sm btn-danger" onclick="eliminarFila(this)">X</button>
        </td>
    `;

    tbody.appendChild(fila);

    const cantidadInput = fila.querySelector(".cantidad-item");
    const precioInput = fila.querySelector(".precio-item");
    const metodoSelect = fila.querySelector(".metodo-pago-item");

    conectarProveedorFila(fila, () => guardarOrdenInmediata());

    cantidadInput.addEventListener("change", () => {
        recalcularFila(fila);
        actualizarResumenOrden();
        guardarOrdenInmediata();
    });

    precioInput.addEventListener("change", () => {
        recalcularFila(fila);
        actualizarResumenOrden();
        guardarOrdenInmediata();
    });

    metodoSelect.addEventListener("change", () => {
        guardarOrdenInmediata();
    });

    recalcularFila(fila);
    actualizarResumenOrden();
    renderizarEstadoOrden();
    guardarOrdenInmediata();
}

function eliminarFila(btn) {
    btn.closest("tr").remove();
    actualizarResumenOrden();
    renderizarEstadoOrden();
    guardarOrdenInmediata();
}

function recalcularFila(fila) {
    const cantidad = Number(fila.querySelector(".cantidad-item")?.value || 0);
    const precio = Number(fila.querySelector(".precio-item")?.value || 0);
    const importe = cantidad * precio;

    const celdaImporte = fila.querySelector(".importe-item");
    if (celdaImporte) {
        celdaImporte.textContent = formatearMoneda(importe);
    }
}

/* ---------------------------------------------------------------------
 *  Proveedor por producto
 *  Cada linea de la orden lleva el suyo: viene precargado con el que tiene
 *  el producto en Auditoria de Stock, y el usuario lo puede cambiar. Al
 *  confirmar, ese proveedor queda congelado en el movimiento historico.
 * ------------------------------------------------------------------- */

let proveedoresOrdenGlobal = [];

function celdaProveedorFila(proveedorId) {
    const opciones = ['<option value="">Sin proveedor</option>']
        .concat(proveedoresOrdenGlobal.map(p =>
            `<option value="${p.id}" ${String(p.id) === String(proveedorId ?? "") ? "selected" : ""}>${escapeHtml(p.nombre)}</option>`))
        .join("");
    return `<td><select class="form-select form-select-sm proveedor-item">${opciones}</select></td>`;
}

/** Deja el nombre del proveedor en la fila: de ahi lo lee el reporte agrupado. */
function sincronizarProveedorFila(fila) {
    const select = fila.querySelector(".proveedor-item");
    if (!select) return;
    const elegido = proveedoresOrdenGlobal.find(p => String(p.id) === String(select.value));
    fila.dataset.proveedorId = select.value || "";
    fila.dataset.proveedor = elegido ? elegido.nombre : "";
}

function conectarProveedorFila(fila, alCambiar) {
    const select = fila.querySelector(".proveedor-item");
    if (!select) return;
    sincronizarProveedorFila(fila);
    select.addEventListener("change", () => {
        sincronizarProveedorFila(fila);
        if (typeof alCambiar === "function") alCambiar();
    });
}

function proveedorDelProducto(producto, item) {
    return item?.proveedorId ?? item?.proveedor?.id ?? producto?.proveedor?.id ?? "";
}

function obtenerProductosEnTabla() {
    const filas = document.querySelectorAll("#tablaProductos tbody tr");

    return [...filas].map(fila => {
        const productoId = fila.querySelector("td[data-id]")?.dataset.id;
        const productoNombre = fila.querySelector("td[data-id]")?.textContent?.trim() || "";
        const cantidad = fila.querySelector(".cantidad-item")?.value;
        const precioUnitario = fila.querySelector(".precio-item")?.value;
        const metodoPago = fila.querySelector(".metodo-pago-item")?.value;
        const proveedorId = fila.querySelector(".proveedor-item")?.value;

        return {
            productoId,
            productoNombre,
            cantidad,
            precioUnitario,
            metodoPago,
            proveedorId
        };
    });
}

function validarOrden() {
    const almacenId = document.getElementById("almacenSelect")?.value;
    const items = obtenerProductosEnTabla();

    if (!almacenId) {
        mostrarInfo("Selecciona un almacén.");
        return false;
    }

    if (items.length === 0) {
        mostrarInfo("Agrega al menos un producto a la lista.");
        return false;
    }

    for (const item of items) {
        const cantidad = Number(item.cantidad);
        const precio = Number(item.precioUnitario);

        if (!item.productoId) {
            mostrarError("Hay un producto inválido en la lista.");
            return false;
        }

        if (!Number.isFinite(cantidad) || cantidad <= 0) {
            mostrarInfo(`La cantidad de "${item.productoNombre}" debe ser mayor a 0.`);
            return false;
        }

        if (!Number.isFinite(precio) || precio < 0) {
            mostrarInfo(`El precio de "${item.productoNombre}" no puede ser negativo.`);
            return false;
        }

        if (!item.metodoPago) {
            mostrarInfo(`Selecciona método de pago para "${item.productoNombre}".`);
            return false;
        }
    }

    return true;
}

async function guardarOrden() {
    try {
        if (!validarOrden()) return;

        mostrarCargando("Guardando orden...");

        if (!ordenId) {
            await crearCabeceraOrden();
        } else {
            await actualizarCabeceraOrden();
        }

        await sobrescribirDetallesOrden();

        cerrarCargando();
        mostrarExito("Orden guardada correctamente");

        //guardarBorradorLocal();
        renderizarEstadoOrden();
        actualizarResumenOrden();

    } catch (error) {
        console.error(error);
        cerrarCargando();
        mostrarError(error.message || "No se pudo guardar la orden");
    }
}



async function confirmarOrden() {

    if (!validarOrden()) return;

    const ok = await confirmarSwal(
        "Confirmar orden",
        "El stock será actualizado y la orden quedará finalizada"
    );

    if (!ok) return;

    try {
        mostrarCargando("Confirmando orden...");

        if (!ordenId) {
            await crearCabeceraOrden();
        } else {
            await actualizarCabeceraOrden();
        }

        await sobrescribirDetallesOrden();

        const res = await fetch(`/api/ordenes-compra/${ordenId}/estado?estado=CONFIRMADA`, {
            method: "PATCH"
        });

        if (!res.ok) {
            const msg = await res.text();
            throw new Error(msg);
        }

        cerrarCargando();
        mostrarExito("Orden confirmada correctamente");

        await new Promise(resolve => setTimeout(resolve, 2000));

        try {
            await imprimirOrden(ordenId);
        } catch (printError) {
            console.warn("No se pudo imprimir la orden confirmada:", printError);
        }

        limpiarOrdenUI();

    } catch (error) {
        console.error(error);
        cerrarCargando();
        mostrarError(error.message || "No se pudo confirmar la orden");
    }
}





async function ejecutarConfirmacionOrden() {
    try {
        bloquearBotones(true);
        mostrarLoadingOrden("Confirmando orden", "Actualizando stock y registrando movimiento...");

        if (!ordenId) {
            await crearCabeceraOrden();
        } else {
            await actualizarCabeceraOrden();
        }

        await sobrescribirDetallesOrden();

        const res = await fetch(`/api/ordenes-compra/${ordenId}/estado?estado=CONFIRMADA`, {
            method: "PATCH"
        });

        if (!res.ok) {
            const mensaje = await leerMensajeError(res);
            throw new Error(mensaje || "No se pudo confirmar la orden.");
        }

        ocultarLoadingOrdenConRetardo();
        limpiarOrdenUI();
        mostrarToastOrden("Orden confirmada correctamente.", "success");
        await new Promise(resolve => setTimeout(resolve, 1800));


    } catch (error) {
        console.error(error);
        ocultarLoadingOrden();
        mostrarToastOrden(error.message || "No se pudo confirmar la orden.", "danger");
    } finally {
        setTimeout(() => bloquearBotones(false), 350);
    }
}

async function ejecutarCancelacionOrden() {
    try {
        bloquearBotones(true);
        mostrarLoadingOrden("Cancelando orden", "Eliminando lista pendiente...");

        if (ordenId) {
            const res = await fetch(`/api/ordenes-compra/${ordenId}`, {
                method: "DELETE"
            });

            if (!res.ok) {
                const mensaje = await leerMensajeError(res);
                throw new Error(mensaje || "No se pudo cancelar la orden.");
            }
        }

        ocultarLoadingOrdenConRetardo();
        limpiarOrdenUI();
        mostrarToastOrden("Orden cancelada correctamente.", "success");
    } catch (error) {
        console.error(error);
        ocultarLoadingOrden();
        mostrarToastOrden(error.message || "No se pudo cancelar la orden.", "danger");
    } finally {
        setTimeout(() => bloquearBotones(false), 350);
    }
}

async function crearCabeceraOrden() {
    const almacenId = document.getElementById("almacenSelect").value;

    const res = await fetch("/api/ordenes-compra", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
            estado: "PENDIENTE",
            almacenes: { id: Number(almacenId) },
            proveedor: proveedorSeleccionadoOrden(),
            
        })
    });

    if (!res.ok) {
        throw new Error("No se pudo crear la orden.");
    }

    const data = await res.json();
    ordenId = data.id;
}

async function actualizarCabeceraOrden() {
    const almacenId = document.getElementById("almacenSelect").value;

    const res = await fetch(`/api/ordenes-compra/${ordenId}`, {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
            almacenes: { id: Number(almacenId) },
            proveedor: proveedorSeleccionadoOrden(),
            
        })
    });

    if (!res.ok) {
        const mensaje = await leerMensajeError(res);
        throw new Error(mensaje || "No se pudo actualizar la orden pendiente.");
    }
}

async function sobrescribirDetallesOrden() {
    const items = obtenerProductosEnTabla();

    const resDelete = await fetch(`/api/detalle-orden-compra/orden/${ordenId}`, {
        method: "DELETE"
    });

    if (!resDelete.ok) {
        const mensaje = await leerMensajeError(resDelete);
        console.error("Error eliminando detalles:", mensaje);
        throw new Error("No se pudieron limpiar los detalles anteriores.");
    }

    for (const item of items) {
        const res = await fetch("/api/detalle-orden-compra", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                ordenCompra: { id: ordenId },
                producto: { id: Number(item.productoId) },
                cantidad: item.cantidad,
                precioUnitario: item.precioUnitario,
                metodoPago: item.metodoPago,
                proveedor: item.proveedorId ? { id: Number(item.proveedorId) } : null
            })
        });

        if (!res.ok) {
            const mensaje = await leerMensajeError(res);
            throw new Error(mensaje || `No se pudo guardar el detalle de ${item.productoNombre}.`);
        }
    }
}

function limpiarOrdenUI() {
    ordenId = null;

    const tbody = document.querySelector("#tablaProductos tbody");
    if (tbody) tbody.innerHTML = "";

    const buscador = document.getElementById("buscador");
    const resultados = document.getElementById("resultados");
    const almacenSelect = document.getElementById("almacenSelect");

    if (buscador) buscador.value = "";
    if (resultados) resultados.innerHTML = "";
    if (almacenSelect) almacenSelect.value = "";

    //localStorage.removeItem(ORDEN_STORAGE_KEY);

    renderizarEstadoOrden();
    actualizarResumenOrden();
}

/*function guardarBorradorLocal() {
    const almacenId = document.getElementById("almacenSelect")?.value || "";
    const productos = obtenerProductosEnTabla();

    const payload = {
        ordenId,
        almacenId,
        productos
    };

    localStorage.setItem(ORDEN_STORAGE_KEY, JSON.stringify(payload));
}*/

/*
function restaurarBorradorLocal() {
    try {
        const data = JSON.parse(localStorage.getItem(ORDEN_STORAGE_KEY));
        if (!data) return;

        ordenId = data.ordenId || null;

        const almacenSelect = document.getElementById("almacenSelect");
        if (almacenSelect && data.almacenId) {
            almacenSelect.value = String(data.almacenId);
        }

        const tbody = document.querySelector("#tablaProductos tbody");
        if (!tbody) return;

        tbody.innerHTML = "";

        (data.productos || []).forEach(item => {
            const producto = productosGlobal.find(p => String(p.id) === String(item.productoId));
            if (!producto) return;

            const fila = document.createElement("tr");
            fila.dataset.proveedor = escapeHtml(producto.proveedor?.nombre || "");
            fila.innerHTML = `
                <td data-id="${producto.id}">${escapeHtml(producto.nombre)}</td>
                <td>
                    <input type="number" class="form-control cantidad-item" min="0.01" step="0.01" value="${item.cantidad}">
                </td>
                <td>
                    <input type="number" class="form-control precio-item" min="0" step="0.01" value="${item.precioUnitario}">
                </td>
                <td>
                    <select class="form-select metodo-pago-item">
                        <option value="EFECTIVO" ${item.metodoPago === "EFECTIVO" ? "selected" : ""}>EFECTIVO</option>
                        <option value="YAPE" ${item.metodoPago === "YAPE" ? "selected" : ""}>YAPE</option>
                    </select>
                </td>
                <td class="importe-item text-end fw-semibold">S/ 0.00</td>
                <td>
                    <button type="button" class="btn btn-sm btn-danger" onclick="eliminarFila(this)">X</button>
                </td>
            `;

            tbody.appendChild(fila);

            const cantidadInput = fila.querySelector(".cantidad-item");
            const precioInput = fila.querySelector(".precio-item");
            const metodoSelect = fila.querySelector(".metodo-pago-item");

            cantidadInput.addEventListener("input", () => {
                recalcularFila(fila);
                guardarBorradorLocal();
                actualizarResumenOrden();
            });

            precioInput.addEventListener("input", () => {
                recalcularFila(fila);
                guardarBorradorLocal();
                actualizarResumenOrden();
            });

            metodoSelect.addEventListener("change", () => {
                guardarBorradorLocal();
            });

            recalcularFila(fila);
        });
    } catch (error) {
        console.error("No se pudo restaurar el borrador:", error);
        localStorage.removeItem(ORDEN_STORAGE_KEY);
    }
}*/

function actualizarResumenOrden() {
    const items = obtenerProductosEnTabla();
    const resumen = document.getElementById("resumenOrden");

    let total = 0;
    items.forEach(item => {
        total += Number(item.cantidad || 0) * Number(item.precioUnitario || 0);
    });

    if (resumen) {
        resumen.innerHTML = `
            <strong>${items.length}</strong> producto(s) ·
            Total estimado: <strong>${formatearMoneda(total)}</strong>
        `;
    }
}

function renderizarEstadoOrden() {
    const box = document.getElementById("estadoOrdenBox");
    if (!box) return;

    const cantidadItems = obtenerProductosEnTabla().length;

    if (ordenId) {
        box.innerHTML = `
            <span class="badge text-bg-warning">PENDIENTE</span>
            <span class="ms-2">Orden en edición: <strong>#${ordenId}</strong></span>
            <span class="ms-2 text-muted">(${cantidadItems} item(s))</span>
        `;
    } else if (cantidadItems > 0) {
        box.innerHTML = `
            <span class="badge text-bg-secondary">BORRADOR LOCAL</span>
            <span class="ms-2">Lista cargada, aún no guardada en backend.</span>
        `;
    } else {
        box.innerHTML = `<span class="text-muted">Sin orden en edición.</span>`;
    }

    actualizarBotonesImprimirOrden();
}

function actualizarBotonesImprimirOrden() {
    const btnNormal = document.getElementById("btnImprimirOrden");
    const btnProveedor = document.getElementById("btnImprimirOrdenProveedor");
    const items = obtenerProductosEnTabla();
    const disabled = items.length === 0;

    if (btnNormal) btnNormal.disabled = disabled;
    if (btnProveedor) btnProveedor.disabled = disabled;
}

function bloquearBotones(bloquear) {
    const ids = ["btnGuardarOrden", "btnConfirmarOrden", "btnCancelarOrden"];
    ids.forEach(id => {
        const btn = document.getElementById(id);
        if (btn) btn.disabled = bloquear;
    });
}

async function leerMensajeError(response) {
    try {
        const text = await response.text();
        return text || null;
    } catch {
        return null;
    }
}








function formatearMoneda(valor) {
    return new Intl.NumberFormat("es-PE", {
        style: "currency",
        currency: "PEN"
    }).format(Number(valor || 0));
}

function escapeHtml(texto) {
    return String(texto || "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}


function mostrarCargando(titulo = "Procesando...") {
    Swal.fire({
        title: titulo,
        text: "Por favor espera",
        allowOutsideClick: false,
        allowEscapeKey: false,
        showConfirmButton: false,
        didOpen: () => {
            Swal.showLoading();
        }
    });
}

function cerrarCargando() {
    Swal.close();
}

function mostrarExito(mensaje = "Operación realizada correctamente") {
    Swal.fire({
        title: "¡Buen trabajo!",
        text: mensaje,
        icon: "success",
        timer: 1800,
        showConfirmButton: false,
        borderRadius: "15px"
    });
}

function mostrarError(mensaje = "Ocurrió un error") {
    Swal.fire({
        title: "Error",
        text: mensaje,
        icon: "error",
        confirmButtonText: "Entendido",
        borderRadius: "15px"
    });
}

async function confirmarSwal(titulo, texto, confirmText = "Sí, continuar") {
    const result = await Swal.fire({
        title: titulo,
        text: texto,
        icon: "question",
        showCancelButton: true,
        confirmButtonText: confirmText,
        cancelButtonText: "Cancelar",
        reverseButtons: true,
        focusCancel: true,
        borderRadius: "15px"
    });

    return result.isConfirmed;
}

async function cancelarOrden() {

    const ok = await confirmarSwal(
        "Cancelar orden",
        "Se eliminará toda la lista actual. Esta acción no se puede deshacer",
        "Sí, cancelar"
    );

    if (!ok) return;

    try {
        mostrarCargando("Cancelando orden...");

        if (ordenId) {
            const res = await fetch(`/api/ordenes-compra/${ordenId}`, {
                method: "DELETE"
            });

            if (!res.ok) {
                const msg = await res.text();
                throw new Error(msg);
            }
        }

        cerrarCargando();
        mostrarExito("Orden cancelada correctamente");

        limpiarOrdenUI();

    } catch (error) {
        console.error(error);
        cerrarCargando();
        mostrarError(error.message || "No se pudo cancelar");
    }
}

console.log("ordenes.js cargado");

let guardadoEnProcesoOrden = false;

async function guardarOrdenInmediata() {
    const almacenId = document.getElementById("almacenSelect")?.value;
    const items = obtenerProductosEnTabla();

    if (!almacenId) return;


    if (items.length === 0 && !ordenId) return;

    if (guardadoEnProcesoOrden) {
        setTimeout(guardarOrdenInmediata, 300);
        return;
    }

    try {
        guardadoEnProcesoOrden = true;
        console.log("INICIANDO GUARDADO AUTOMÁTICO");

        if (!ordenId) {
            console.log("Enviando petición para crear cabecera...");
            await crearCabeceraOrden();
            console.log(`Cabecera creada exitosamente. Asignado ordenId = ${ordenId}`);
        } else {
            console.log(`Actualizando cabecera existente para ordenId = ${ordenId}...`);
            await actualizarCabeceraOrden();
        }


        await sobrescribirDetallesOrden();
        console.log("GUARDADO COMPLETADO CON ÉXITO");

        renderizarEstadoOrden();
    } catch (error) {
        console.error("ERROR EN EL GUARDADO AUTOMÁTICO:", error);
    } finally {
        guardadoEnProcesoOrden = false;
    }
}

async function cargarBorradorRemoto() {
    const almacenId = document.getElementById("almacenSelect")?.value;

    ordenId = null;
    const tbody = document.querySelector("#tablaProductos tbody");
    if (tbody) tbody.innerHTML = "";
    actualizarResumenOrden();
    renderizarEstadoOrden();

    if (!almacenId) return;

    try {
        console.log(`Solicitando borrador remoto para el almacén ID: ${almacenId}...`);
        const res = await fetch(`/api/ordenes-compra/borrador/almacen/${almacenId}`);

        if (!res.ok) {
            console.warn(`El servidor respondió con código ${res.status}. Es posible que no haya borrador aún.`);
            return;
        }

        const data = await res.json();
        console.log("Datos del borrador remoto recibidos desde el backend:", data);


        const actualOrdenId = data.id || data.ordenId;
        const detalles = data.detalles || data.detalleOrdenCompra || [];

        if (data && actualOrdenId) {
            ordenId = actualOrdenId;
            console.log(`Borrador identificado con ID de Orden: #${ordenId}. Procesando detalles...`);

            detalles.forEach((item, index) => {
                const targetProductoId = item.producto?.id || item.productoId;

                const producto = productosGlobal.find(p => String(p.id) === String(targetProductoId));

                if (!producto) {
                    console.error(`Error en ítem [${index}]: El producto con ID ${targetProductoId} no existe en la lista de productos de este almacén.`);
                    return;
                }

                const fila = document.createElement("tr");

                const cantidad = item.cantidad || 1;
                const precioUnitario = item.precioUnitario || producto.precioActual || 0;
                const metodoPago = item.metodoPago || "EFECTIVO";

                fila.innerHTML = `
                    <td data-id="${producto.id}">${escapeHtml(producto.nombre)}</td>
                    ${celdaProveedorFila(proveedorDelProducto(producto, item))}
                    <td><input type="number" class="form-control cantidad-item" min="0.01" step="0.01" value="${cantidad}"></td>
                    <td><input type="number" class="form-control precio-item" min="0" step="0.01" value="${precioUnitario}"></td>
                    <td>
                        <select class="form-select metodo-pago-item">
                            <option value="EFECTIVO" ${metodoPago === "EFECTIVO" ? "selected" : ""}>EFECTIVO</option>
                            <option value="YAPE" ${metodoPago === "YAPE" ? "selected" : ""}>YAPE</option>
                        </select>
                    </td>
                    <td class="importe-item text-end fw-semibold">S/ 0.00</td>
                    <td><button type="button" class="btn btn-sm btn-danger" onclick="eliminarFila(this)">X</button></td>
                `;

                tbody.appendChild(fila);

                const cantidadInput = fila.querySelector(".cantidad-item");
                const precioInput = fila.querySelector(".precio-item");
                const metodoSelect = fila.querySelector(".metodo-pago-item");

                conectarProveedorFila(fila, () => guardarOrdenInmediata());
                cantidadInput.addEventListener("change", () => { recalcularFila(fila); actualizarResumenOrden(); guardarOrdenInmediata(); });
                precioInput.addEventListener("change", () => { recalcularFila(fila); actualizarResumenOrden(); guardarOrdenInmediata(); });
                metodoSelect.addEventListener("change", () => guardarOrdenInmediata());

                recalcularFila(fila);
            });

            actualizarResumenOrden();
            renderizarEstadoOrden();
            console.log("¡Tabla de productos restaurada con éxito desde el backend!");
        } else {
            console.log("El backend respondió, pero no se encontró ninguna estructura de orden pendiente válida.");
        }
    } catch (error) {
        console.error("Error crítico al procesar el borrador remoto:", error);
    }
}

async function cargarUltimaOrdenConfirmada() {
    const almacenId = document.getElementById("almacenSelect")?.value;
    if (!almacenId) {
        mostrarInfo("Selecciona un almacén primero.");
        return;
    }

    const tbody = document.querySelector("#tablaProductos tbody");
    if (tbody && tbody.querySelectorAll("tr").length > 0) {
        const ok = await confirmarSwal(
            "Reemplazar lista",
            "Se borrará la lista actual y se cargará la última orden confirmada. ¿Continuar?",
            "Sí, cargar"
        );
        if (!ok) return;
    }

    try {
        mostrarCargando("Buscando última orden...");
        const res = await fetch(`/api/ordenes-compra/ultima-confirmada/almacen/${almacenId}`);

        if (res.status === 204 || res.status === 404) {
            cerrarCargando();
            mostrarInfo("No hay órdenes confirmadas previas para este almacén.");
            return;
        }

        if (!res.ok) throw new Error("Error al obtener la última orden.");

        const data = await res.json();
        const detalles = data.detalles || [];

        if (detalles.length === 0) {
            cerrarCargando();
            mostrarInfo("La última orden está vacía.");
            return;
        }

        if (tbody) tbody.innerHTML = "";

        detalles.forEach((item) => {
            const targetProductoId = item.productoId;
            const producto = productosGlobal.find(p => String(p.id) === String(targetProductoId));

            if (!producto) return; // Si el producto ya no existe en el catálogo, lo saltamos

            const fila = document.createElement("tr");

            const cantidad = item.cantidad || 1;
            const precioUnitario = item.precioUnitario || producto.precioActual || 0;
            const metodoPago = item.metodoPago || "EFECTIVO";

            fila.innerHTML = `
                <td data-id="${producto.id}">${escapeHtml(producto.nombre)}</td>
                ${celdaProveedorFila(proveedorDelProducto(producto, item))}
                <td><input type="number" class="form-control cantidad-item" min="0.01" step="0.01" value="${cantidad}"></td>
                <td><input type="number" class="form-control precio-item" min="0" step="0.01" value="${precioUnitario}"></td>
                <td>
                    <select class="form-select metodo-pago-item">
                        <option value="EFECTIVO" ${metodoPago === "EFECTIVO" ? "selected" : ""}>EFECTIVO</option>
                        <option value="YAPE" ${metodoPago === "YAPE" ? "selected" : ""}>YAPE</option>
                    </select>
                </td>
                <td class="importe-item text-end fw-semibold">S/ 0.00</td>
                <td><button type="button" class="btn btn-sm btn-danger" onclick="eliminarFila(this)">X</button></td>
            `;

            tbody.appendChild(fila);

            const cantidadInput = fila.querySelector(".cantidad-item");
            const precioInput = fila.querySelector(".precio-item");
            const metodoSelect = fila.querySelector(".metodo-pago-item");

            conectarProveedorFila(fila, () => guardarOrdenInmediata());
            cantidadInput.addEventListener("change", () => { recalcularFila(fila); actualizarResumenOrden(); guardarOrdenInmediata(); });
            precioInput.addEventListener("change", () => { recalcularFila(fila); actualizarResumenOrden(); guardarOrdenInmediata(); });
            metodoSelect.addEventListener("change", () => guardarOrdenInmediata());

            recalcularFila(fila);
        });

        actualizarResumenOrden();
        renderizarEstadoOrden();

        guardarOrdenInmediata();

        cerrarCargando();
        mostrarExito("Última orden cargada con éxito.");

    } catch (error) {
        console.error(error);
        cerrarCargando();
        mostrarError("No se pudo cargar la última orden.");
    }
}


// ---------------- Proveedor de la orden ----------------

async function cargarProveedoresOrden() {
    try {
        const res = await fetch("/api/proveedores", { credentials: "include" });
        const proveedores = res.ok ? await res.json() : [];
        // La misma lista alimenta la cabecera y el desplegable de cada linea.
        proveedoresOrdenGlobal = proveedores.filter(p => p.activo !== false);
    } catch (error) {
        console.error("No se pudieron cargar los proveedores:", error);
        proveedoresOrdenGlobal = [];
    }

    const select = document.getElementById("proveedorOrdenSelect");
    if (!select) return;

    select.innerHTML = '<option value="">Sin proveedor</option>';
    proveedoresOrdenGlobal.forEach(p => {
        const opcion = document.createElement("option");
        opcion.value = p.id;
        opcion.textContent = p.ruc ? `${p.nombre} (${p.ruc})` : p.nombre;
        select.appendChild(opcion);
    });

    // Si la orden pendiente se guarda al cambiar de proveedor, se mantiene sincronizada
    select.addEventListener("change", () => {
        if (typeof ordenId !== "undefined" && ordenId) actualizarCabeceraOrden().catch(console.error);
    });
}

function proveedorSeleccionadoOrden() {
    const valor = document.getElementById("proveedorOrdenSelect")?.value;
    return valor ? { id: Number(valor) } : null;
}

/* =====================================================================
 *  Compra sugerida
 *  ---------------------------------------------------------------------
 *  El sistema propone que comprar segun el consumo real del almacen, pero
 *  NO crea ninguna orden: el usuario revisa, ajusta y decide que agrega a
 *  su lista de compra.
 * ===================================================================== */

let sugerenciaActual = null;
let modalSugerenciaInstance = null;

async function abrirSugerenciaCompra() {
    const almacenId = document.getElementById("almacenSelect")?.value;
    if (!almacenId) {
        mostrarInfo("Selecciona primero el almacén.");
        return;
    }

    try {
        mostrarCargando("Calculando la compra sugerida...");
        const res = await fetch(`/api/ordenes-compra/sugerencia?almacenId=${almacenId}`, { credentials: "include" });
        if (!res.ok) throw new Error(await leerMensajeError(res) || "No se pudo calcular la sugerencia.");

        sugerenciaActual = await res.json();
        cerrarCargando();
        pintarSugerencia(sugerenciaActual);

        const modalEl = document.getElementById("modalSugerenciaCompra");
        modalSugerenciaInstance = modalSugerenciaInstance || new bootstrap.Modal(modalEl);
        modalSugerenciaInstance.show();

    } catch (error) {
        cerrarCargando();
        console.error(error);
        mostrarError(error.message || "No se pudo calcular la sugerencia.");
    }
}

function pintarSugerencia(data) {
    const subtitulo = document.getElementById("sugerenciaSubtitulo");
    if (subtitulo) {
        subtitulo.textContent = `${data.almacenNombre} · ${data.productosRevisados} producto(s) revisados`
            + ` · consumo de los últimos ${data.diasHistorial} días · cobertura de ${data.diasCobertura} días`;
    }

    const avisos = document.getElementById("sugerenciaAvisos");
    if (avisos) {
        avisos.innerHTML = (data.avisos || [])
            .map(a => `<div class="alert alert-warning py-2 small mb-2"><i class="bi bi-exclamation-triangle me-2"></i>${escapeHtml(a)}</div>`)
            .join("");
    }

    const contenido = document.getElementById("sugerenciaContenido");
    const botonAplicar = document.getElementById("btnAplicarSugerencia");

    if (!data.lineas) {
        contenido.innerHTML = `
            <div class="text-center text-muted py-4">
                <i class="bi bi-check2-circle fs-3 d-block mb-2"></i>
                Ningún producto llegó a su punto de reposición.
            </div>`;
        if (botonAplicar) botonAplicar.disabled = true;
        actualizarResumenSugerencia();
        return;
    }

    if (botonAplicar) botonAplicar.disabled = false;

    contenido.innerHTML = data.grupos.map(grupo => `
        <div class="mb-4">
            <div class="d-flex justify-content-between align-items-center mb-2 flex-wrap gap-2">
                <div class="fw-semibold">
                    <i class="bi bi-truck me-2"></i>${escapeHtml(grupo.proveedorNombre)}
                </div>
                <div class="small ${grupo.alcanzaMinimo ? "text-muted" : "text-danger fw-semibold"}">
                    ${formatearMoneda(grupo.total)}
                    ${grupo.montoMinimoPedido ? ` · compra mínima ${formatearMoneda(grupo.montoMinimoPedido)}` : ""}
                </div>
            </div>

            <div class="table-responsive">
                <table class="table table-sm table-hover align-middle mb-0">
                    <thead class="text-center">
                        <tr>
                            <th style="width:40px;"></th>
                            <th class="text-start">Producto</th>
                            <th style="width:110px;">Stock</th>
                            <th style="width:110px;">Consumo/día</th>
                            <th style="width:90px;">Dura</th>
                            <th style="width:130px;">Cantidad</th>
                            <th style="width:120px;">Importe</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${grupo.items.map(item => filaSugerencia(item, grupo)).join("")}
                    </tbody>
                </table>
            </div>
        </div>
    `).join("");

    contenido.querySelectorAll(".sugerencia-cantidad").forEach(input => {
        input.addEventListener("input", actualizarResumenSugerencia);
    });
    contenido.querySelectorAll(".sugerencia-check").forEach(check => {
        check.addEventListener("change", actualizarResumenSugerencia);
    });

    actualizarResumenSugerencia();
}

function filaSugerencia(item, grupo) {
    const dura = item.diasRestantes === null || item.diasRestantes === undefined
        ? `<span class="text-muted">-</span>`
        : `<span class="badge ${item.diasRestantes <= 1 ? "bg-danger" : item.diasRestantes <= 3 ? "bg-warning text-dark" : "bg-secondary"}">${item.diasRestantes} d</span>`;

    return `
        <tr class="text-center">
            <td>
                <input type="checkbox" class="form-check-input sugerencia-check" checked
                       data-id="${item.productoId}"
                       data-nombre="${escapeHtml(item.productoNombre)}"
                       data-precio="${item.precioUnitario}"
                       data-proveedor="${escapeHtml(grupo.proveedorNombre)}"
                       data-proveedor-id="${grupo.proveedorId ?? ""}">
            </td>
            <td class="text-start">
                <div class="fw-semibold">${escapeHtml(item.productoNombre)}</div>
                <small class="text-muted d-block">${escapeHtml(item.justificacion || "")}</small>
                ${item.aviso ? `<small class="text-warning-emphasis d-block"><i class="bi bi-info-circle me-1"></i>${escapeHtml(item.aviso)}</small>` : ""}
                ${item.politicaManual ? `<small class="text-muted d-block"><i class="bi bi-pin-angle me-1"></i>mínimo y máximo fijados a mano</small>` : ""}
            </td>
            <td>${item.stockActual} ${escapeHtml(item.unidadMedida || "")}</td>
            <td>${item.consumoDiario}</td>
            <td>${dura}</td>
            <td>
                <input type="number" class="form-control form-control-sm text-end sugerencia-cantidad"
                       min="0" step="0.01" value="${item.cantidadSugerida}">
            </td>
            <td class="text-end sugerencia-importe">${formatearMoneda(item.importe)}</td>
        </tr>
    `;
}

function actualizarResumenSugerencia() {
    const filas = document.querySelectorAll("#sugerenciaContenido tbody tr");
    let total = 0;
    let seleccionados = 0;

    filas.forEach(fila => {
        const check = fila.querySelector(".sugerencia-check");
        const cantidad = Number(fila.querySelector(".sugerencia-cantidad")?.value || 0);
        const precio = Number(check?.dataset.precio || 0);
        const importe = cantidad * precio;

        const celda = fila.querySelector(".sugerencia-importe");
        if (celda) celda.textContent = formatearMoneda(importe);

        if (check?.checked && cantidad > 0) {
            total += importe;
            seleccionados++;
        }
    });

    const resumen = document.getElementById("sugerenciaResumen");
    if (resumen) {
        resumen.innerHTML = seleccionados
            ? `${seleccionados} producto(s) seleccionados · Total ${formatearMoneda(total)}`
            : `<span class="text-muted">Ningún producto seleccionado</span>`;
    }

    const boton = document.getElementById("btnAplicarSugerencia");
    if (boton) boton.disabled = seleccionados === 0;
}

function aplicarSugerenciaCompra() {
    const filas = [...document.querySelectorAll("#sugerenciaContenido tbody tr")];
    const elegidos = filas
        .map(fila => {
            const check = fila.querySelector(".sugerencia-check");
            const cantidad = Number(fila.querySelector(".sugerencia-cantidad")?.value || 0);
            if (!check?.checked || cantidad <= 0) return null;
            return {
                id: Number(check.dataset.id),
                nombre: check.dataset.nombre,
                cantidad: cantidad,
                precio: Number(check.dataset.precio || 0),
                proveedorNombre: check.dataset.proveedor,
                proveedorId: check.dataset.proveedorId || ""
            };
        })
        .filter(Boolean);

    if (elegidos.length === 0) {
        mostrarInfo("Selecciona al menos un producto.");
        return;
    }

    const tbody = document.querySelector("#tablaProductos tbody");
    const yaEnLista = new Set([...tbody.querySelectorAll("td[data-id]")].map(td => String(td.dataset.id)));

    let agregados = 0;
    let repetidos = 0;

    elegidos.forEach(item => {
        if (yaEnLista.has(String(item.id))) {
            repetidos++;
            return;
        }

        agregarProductoTabla({
            id: item.id,
            nombre: item.nombre,
            precioActual: item.precio,
            proveedor: item.proveedorId
                ? { id: Number(item.proveedorId), nombre: item.proveedorNombre }
                : null
        });

        const fila = [...tbody.querySelectorAll("tr")].find(
            tr => String(tr.querySelector("td[data-id]")?.dataset.id) === String(item.id));
        if (!fila) return;

        const cantidadInput = fila.querySelector(".cantidad-item");
        const precioInput = fila.querySelector(".precio-item");
        if (cantidadInput) cantidadInput.value = item.cantidad;
        if (precioInput) precioInput.value = item.precio;

        recalcularFila(fila);
        agregados++;
    });

    // Si todo lo agregado es de un mismo proveedor, se deja seleccionado arriba
    const proveedores = new Set(elegidos.map(e => e.proveedorId).filter(Boolean));
    const selectProveedor = document.getElementById("proveedorOrdenSelect");
    if (selectProveedor && proveedores.size === 1) {
        const unico = [...proveedores][0];
        if ([...selectProveedor.options].some(o => String(o.value) === String(unico))) {
            selectProveedor.value = unico;
        }
    }

    actualizarResumenOrden();
    renderizarEstadoOrden();
    guardarOrdenInmediata();

    modalSugerenciaInstance?.hide();
    mostrarExito(`${agregados} producto(s) agregados a la lista`
        + (repetidos ? ` · ${repetidos} ya estaban` : ""));
}
