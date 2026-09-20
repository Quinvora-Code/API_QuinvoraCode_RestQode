
let salidaId = null;
let productosSalidaGlobal = [];
let cargaProductosSalidaVersion = 0;
let motivoSinProductosSalida = null;
let buscadorSalidaClickRegistrado = false;
let productoSeleccionadoTemp = null; 
let modalLotesInstance = null;
let guardadoEnProcesoSalida = false;
let cargandoBorradorSalida = false;

async function initSalidas() {
    await cargarAlmacenesSalida();

    const restaurado = await restaurarEstadoUISalidas();

    if (!restaurado) {
        await cargarLocalAutomaticoPorAlmacenSalida();
        await cargarAlmacenesDestinoSalida();
    }

    configurarTipoDestinoSalida(restaurado);

    const modalEl = document.getElementById('modalSeleccionLote');
    if (modalEl) modalLotesInstance = new bootstrap.Modal(modalEl);

    document.getElementById("almacenSalida")?.addEventListener("change", async () => {
        await cargarLocalAutomaticoPorAlmacenSalida();
        await cargarAlmacenesDestinoSalida();
        await cargarProductosSalidaPorAlmacen();
        await cargarBorradorRemotoSalida();

        restaurarChecksDeMemoria();

        actualizarFlujoSalidaVisual();
        actualizarResumenSalida();
        guardarEstadoUISalidas();

        const resDiv = document.getElementById("resultadosSalida");
        const input = document.getElementById("buscadorSalida");
        if (resDiv) resDiv.innerHTML = "";
        if (input) input.value = "";
    });

    document.getElementById("localSalida")?.addEventListener("change", async function() {
        actualizarFlujoSalidaVisual();
        await cargarAreasDelLocalSeleccionado(this.value);
        guardarEstadoUISalidas();
        guardarSalidaInmediata();
    });

    document.getElementById("almacenDestinoSalida")?.addEventListener("change", async () => {
        await cargarProductosSalidaPorAlmacen();
        actualizarFlujoSalidaVisual();
        guardarEstadoUISalidas();
        guardarSalidaInmediata();
    });

    configurarBuscadorSalida();
    actualizarEstadoBotonesSalida();
    actualizarFlujoSalidaVisual();
    actualizarResumenSalida();

    if (document.getElementById("almacenSalida")?.value) {
        await cargarBorradorRemotoSalida();
        restaurarChecksDeMemoria();
    }
}

function configurarTipoDestinoSalida(yaRestaurado = false) {
    const selectTipo = document.getElementById("tipoDestinoSalida");
    if (!selectTipo) return;

    const actualizarVista = async () => {
        const tipo = selectTipo.value;
        const bloqueLocal = document.getElementById("bloqueLocalSalida");
        const bloqueAlmacen = document.getElementById("bloqueAlmacenDestinoSalida");
        const localSelect = document.getElementById("localSalida");
        const almacenDestinoSelect = document.getElementById("almacenDestinoSalida");

        if (tipo === "ALMACEN") {
            if (bloqueLocal) bloqueLocal.classList.add("d-none");
            if (bloqueAlmacen) bloqueAlmacen.classList.remove("d-none");
            if (localSelect) localSelect.value = "";
            await cargarAlmacenesDestinoSalida();
        } else {
            if (bloqueLocal) bloqueLocal.classList.remove("d-none");
            if (bloqueAlmacen) bloqueAlmacen.classList.add("d-none");
            if (almacenDestinoSelect) almacenDestinoSelect.value = "";
        }
        await cargarProductosSalidaPorAlmacen();
        actualizarFlujoSalidaVisual();
        guardarEstadoUISalidas(); // <-- Guarda en memoria
        guardarSalidaInmediata();
    };

    selectTipo.addEventListener("change", actualizarVista);
    if (!yaRestaurado) actualizarVista();
}

async function cargarAlmacenesDestinoSalida() {
    const select = document.getElementById("almacenDestinoSalida");
    const almacenOrigenId = document.getElementById("almacenSalida")?.value;
    
    if (!select) return;

    try {
        const res = await fetch("/api/almacenes", { credentials: "include" });
        if (!res.ok) throw new Error();

        const data = await res.json();
        const valorActual = select.value;

        select.innerHTML = `<option value="">Seleccione almacén destino</option>`;

data.filter(a => a.activo !== false)
    .filter(a => String(a.id) !== String(almacenOrigenId || ""))
    .forEach(a => {
        select.innerHTML += `<option value="${a.id}">${escapeHtml(a.nombre)}</option>`;
    });

const existe = [...select.options].some(o => String(o.value) === String(valorActual));
select.value = existe ? valorActual : "";

} catch (error) {
    console.error(error);
}
}

function configurarBuscadorSalida() {
    const input = document.getElementById("buscadorSalida");
    const resultadosDiv = document.getElementById("resultadosSalida");

    if (!input || !resultadosDiv) return;

    input.addEventListener("input", function () {
        const texto = this.value.toLowerCase().trim();
        resultadosDiv.innerHTML = "";

        const almacenId = document.getElementById("almacenSalida")?.value;

        if (!almacenId) {
            resultadosDiv.innerHTML = `<div class="list-group-item text-muted small">Selecciona un almacén para buscar productos.</div>`;
            return;
        }

        if (!texto) return;

        if (motivoSinProductosSalida) {
            resultadosDiv.innerHTML = `<div class="list-group-item text-muted small">${escapeHtml(motivoSinProductosSalida)}</div>`;
            return;
        }

        const filtrados = productosSalidaGlobal
            .filter(p => p.nombre.toLowerCase().includes(texto))
            .slice(0, 8);

        if (filtrados.length === 0) {
            const esTraspaso = document.getElementById("tipoDestinoSalida")?.value === "ALMACEN";
            const mensaje = esTraspaso
                ? "Ningún producto en común entre ambos almacenes coincide con la búsqueda."
                : "No se encontraron productos.";
            resultadosDiv.innerHTML = `<div class="list-group-item text-muted small">${mensaje}</div>`;
            return;
        }

        filtrados.forEach(p => {
            const stockActual = Number(p.stockActual || 0);
            const stockMinimo = Number(p.stockMinimo || 0);
            const claseStock = stockActual === 0 ? "text-danger" : stockActual <= stockMinimo ? "text-danger" : "text-success";
            const agotado = stockActual === 0;

            const item = document.createElement("button");
            item.type = "button";
            item.className = `list-group-item list-group-item-action d-flex justify-content-between align-items-center ${agotado ? "producto-agotado-item" : ""}`;
            item.disabled = agotado;

            item.innerHTML = `
               <div class="text-start ${agotado ? "producto-agotado-texto" : ""}">
                   <div class="fw-medium">${escapeHtml(p.nombre)}</div>
                   <small class="text-muted d-block">${escapeHtml(p.categoria?.nombre || "")}</small>
               </div>
               <div class="d-flex align-items-center gap-3 bloque-derecha">
                   <div class="precio-item ${agotado ? "producto-agotado-texto" : ""}">
                       <span class="label-precio">Precio Ref:</span>
                       <span class="valor-precio">${Number(p.precioActual || 0).toLocaleString('es-PE', { style: 'currency', currency: 'PEN' })}</span>
                   </div>
                   <div class="text-end">
                       <small class="text-muted d-block ${agotado ? "producto-agotado-texto" : ""}">${escapeHtml(p.unidadMedida || "")}</small>
                       <small class="${claseStock} fw-semibold d-block">Stock: ${stockActual}</small>
                       ${p.stockDestino !== null && p.stockDestino !== undefined
                           ? `<small class="text-muted d-block">En destino: ${Number(p.stockDestino)}</small>`
                           : ""}
                   </div>
               </div>
           `;

            if (!agotado) {
                item.addEventListener("click", (e) => {
                    e.preventDefault();
                    e.stopPropagation();
                    seleccionarProductoParaSalida(p);
                    input.value = "";
                    resultadosDiv.innerHTML = "";
                    input.blur();
                });
            }
            resultadosDiv.appendChild(item);
        });
    });

    input.addEventListener("keydown", function (e) {
        if (e.key === "Escape") resultadosDiv.innerHTML = "";
    });

    if (!buscadorSalidaClickRegistrado) {
        document.addEventListener("click", function (e) {
            const inputActual = document.getElementById("buscadorSalida");
            const resultadosActual = document.getElementById("resultadosSalida");
            if (!inputActual || !resultadosActual) return;
            if (!resultadosActual.contains(e.target) && e.target !== inputActual) {
                resultadosActual.innerHTML = "";
            }
        });
        buscadorSalidaClickRegistrado = true;
    }
}

async function seleccionarProductoParaSalida(producto) {
    const almacenId = document.getElementById("almacenSalida").value;
    productoSeleccionadoTemp = producto;
    document.getElementById("nombreProductoLote").textContent = producto.nombre;
    await cargarLotesDisponibles(producto.id, almacenId);
}

async function cargarLotesDisponibles(productoId, almacenId) {
    try {
        mostrarCargandoSalida("Buscando lotes disponibles...");
        const res = await fetch(`/api/lotes/disponibles?productoId=${productoId}&almacenId=${almacenId}`);
        if (!res.ok) throw new Error();

        const lotes = await res.json();
        cerrarCargandoSalida();

        const tbody = document.querySelector("#tablaLotesDisponibles tbody");
        tbody.innerHTML = "";

        if (lotes.length === 0) {
            tbody.innerHTML = `<tr><td colspan="5" class="text-danger py-4">No hay stock disponible de este producto en el almacén.</td></tr>`;
        } else {
            lotes.forEach(lote => {
                const fecha = new Date(lote.fechaIngreso).toLocaleDateString('es-PE');
                const codigo = lote.codigoLote || `LT-${lote.loteId}`;

                const tr = document.createElement("tr");
                tr.innerHTML = `
                    <td class="fw-bold">${codigo}</td>
                    <td>${fecha}</td>
                    <td class="text-success fw-bold">${lote.cantidadDisponible}</td>
                    <td>
                        <input type="number" class="form-control text-center cant-extraer" id="input_lote_${lote.loteId}" min="0.01" max="${lote.cantidadDisponible}" step="0.01" placeholder="0">
                    </td>
                    <td>
                        <button class="btn btn-primary btn-sm w-100" onclick='agregarLoteATablaSalida(${JSON.stringify(lote)})'>Agregar</button>
                    </td>
                `;
                tbody.appendChild(tr);
            });
        }
        modalLotesInstance.show();
    } catch (error) {
        console.error(error);
        cerrarCargandoSalida();
        mostrarErrorSalida("No se pudieron cargar los lotes.");
    }
}

function agregarLoteATablaSalida(lote) {
    const inputCantidad = document.getElementById(`input_lote_${lote.loteId}`);
    const cantidadRequerida = Number(inputCantidad.value);

    if (cantidadRequerida <= 0 || cantidadRequerida > lote.cantidadDisponible) {
        mostrarInfoSalida(`Ingresa una cantidad válida. Máximo disponible: ${lote.cantidadDisponible}`);
        return;
    }

    const tbody = document.querySelector("#tablaSalida tbody");
    const yaExiste = [...tbody.querySelectorAll("tr")].some(tr => String(tr.dataset.loteid) === String(lote.loteId));
    if (yaExiste) {
        mostrarInfoSalida("Este lote ya está en la lista. Puedes modificar su cantidad en la tabla principal.");
        return;
    }

    const producto = productoSeleccionadoTemp;
    const stockActual = Number(producto.stockActual || 0);
    const stockMinimo = Number(producto.stockMinimo || 0);
    const codigoLote = lote.codigoLote || `LT-${lote.loteId}`;
    const precio = Number(producto.precioActual || lote.costoUnitario || 0);
    const fechaCompra = lote.fechaIngreso ? new Date(lote.fechaIngreso).toLocaleDateString('es-PE') : "-";

    const fila = document.createElement("tr");
    fila.dataset.id = producto.id;
    fila.dataset.loteid = lote.loteId;
    fila.dataset.stockActual = stockActual;
    fila.dataset.stockMinimo = stockMinimo;
    fila.dataset.stockLote = lote.cantidadDisponible;

    fila.innerHTML = `
        <td class="align-middle">${escapeHtml(producto.categoria?.nombre || "-")}</td>
        <td class="align-middle fw-medium">${escapeHtml(producto.nombre || "-")}</td>
        <td class="align-middle"><span class="badge bg-secondary">${codigoLote}</span></td>
        <td class="align-middle text-muted">${fechaCompra}</td>
        <td class="align-middle">${escapeHtml(producto.unidadMedida || "-")}</td>
        <td class="align-middle text-muted">${lote.cantidadDisponible} max.</td>
        <td class="align-middle">
            <div class="cantidad-salida-wrap position-relative mx-auto" style="max-width: 120px;">
                <div class="cantidad-alerta-container"></div>
                <input type="number" class="form-control cantidad-salida-item text-center" value="${cantidadRequerida}" min="0.01" step="0.01">
            </div>
        </td>
        <td class="align-middle precio-item">${precio.toFixed(2)}</td>
        <td class="align-middle subtotal-item fw-semibold text-center">S/ 0.00</td>
        <td class="align-middle">
            <button type="button" class="btn btn-sm btn-danger" onclick="eliminarFilaSalida(this)">
                <i class="bi bi-trash"></i>
            </button>
        </td>
    `;

    tbody.appendChild(fila);

    const input = fila.querySelector(".cantidad-salida-item");

    input?.addEventListener("change", () => {
        recalcularFilaSalida(fila);
        actualizarEstadoCantidadSalida(fila, true);
        actualizarResumenSalida();
        actualizarEstadoBotonesSalida();
        guardarSalidaInmediata();
    });

    input?.addEventListener("mouseenter", () => {
        mostrarAlertaHoverCantidadSalida(fila);
    });

    input?.addEventListener("mouseleave", () => {
        ocultarAlertaCantidadSalida(fila);
    });

    recalcularFilaSalida(fila);
    actualizarEstadoCantidadSalida(fila, true);
    actualizarResumenSalida();

    inputCantidad.value = "";
    modalLotesInstance.hide();
    actualizarEstadoBotonesSalida();
    guardarSalidaInmediata();
}

function recalcularFilaSalida(fila) {
    const cantidadInput = fila.querySelector(".cantidad-salida-item");
    const precioCell = fila.querySelector(".precio-item");
    const subtotalCell = fila.querySelector(".subtotal-item");

    const cantidad = Number(cantidadInput?.value || 0);
    const precio = Number(precioCell?.textContent || 0);
    const subtotal = cantidad * precio;

    if (subtotalCell) {
        subtotalCell.textContent = subtotal.toLocaleString("es-PE", { style: "currency", currency: "PEN" });
    }
}

async function cargarAlmacenesSalida() {
    const res = await fetch("/api/almacenes/mis-almacenes", { credentials: "include" })
    const data = await res.json();
    const select = document.getElementById("almacenSalida");
    if (!select) return;
    select.innerHTML = `<option value="">Seleccione almacén</option>`;
    data.forEach(a => select.innerHTML += `<option value="${a.id}">${escapeHtml(a.nombre)}</option>`);
}

async function cargarProductosSalidaPorAlmacen() {
    const almacenOrigenId = document.getElementById("almacenSalida")?.value;
    const tipoDestino = document.getElementById("tipoDestinoSalida")?.value || "LOCAL";
    const almacenDestinoId = document.getElementById("almacenDestinoSalida")?.value;

    // Cada carga invalida a las anteriores: si una respuesta vieja llega tarde, se descarta
    const version = ++cargaProductosSalidaVersion;
    productosSalidaGlobal = [];
    motivoSinProductosSalida = null;

    if (!almacenOrigenId) return;

    // En un traspaso solo se ofrecen los productos que existen en ambos almacenes
    if (tipoDestino === "ALMACEN" && !almacenDestinoId) {
        motivoSinProductosSalida = "Selecciona el almacén destino para ver los productos en común.";
        return;
    }

    try {
        const pedidos = [fetch(`/api/stock/almacen/${almacenOrigenId}`, { credentials: "include" })];
        if (tipoDestino === "ALMACEN") {
            pedidos.push(fetch(`/api/stock/almacen/${almacenDestinoId}`, { credentials: "include" }));
        }

        const respuestas = await Promise.all(pedidos);
        if (respuestas.some(r => !r.ok)) throw new Error("No se pudo cargar el stock de los almacenes");
        const [dataOrigen, dataDestino] = await Promise.all(respuestas.map(r => r.json()));

        if (version !== cargaProductosSalidaVersion) return;

        const soloActivos = (lista) => (lista || []).filter(s => s.producto && s.producto.activo !== false);
        let stockOrigen = soloActivos(dataOrigen);
        let stockEnDestino = null;

        if (tipoDestino === "ALMACEN") {
            stockEnDestino = new Map(
                soloActivos(dataDestino).map(s => [String(s.producto.id), Number(s.cantidad || 0)])
            );
            stockOrigen = stockOrigen.filter(s => stockEnDestino.has(String(s.producto.id)));

            if (stockOrigen.length === 0) {
                motivoSinProductosSalida = "Estos almacenes no tienen productos en común. "
                    + "Asigna el producto al almacén destino desde Auditoría de Stock.";
            }
        }

        productosSalidaGlobal = stockOrigen.map(s => ({
            ...s.producto,
            proveedor: s.proveedor || null,
            stockActual: Number(s.cantidad || 0),
            stockDestino: stockEnDestino ? stockEnDestino.get(String(s.producto.id)) : null
        }));

    } catch (error) {
        if (version !== cargaProductosSalidaVersion) return;
        console.error(error);
        motivoSinProductosSalida = "No se pudieron cargar los productos. Intenta nuevamente.";
    }
}

function evaluarEstadoCantidadSalida(fila) {
    const input = fila.querySelector(".cantidad-salida-item");
    const stockActual = Number(fila.dataset.stockActual || 0);
    const stockMinimo = Number(fila.dataset.stockMinimo || 0);
    const stockLote = Number(fila.dataset.stockLote || 0);
    const cantidad = Number(input?.value || 0);
    const restante = stockActual - cantidad;

    if (!Number.isFinite(cantidad) || cantidad <= 0) {
        return { tipo: "invalido", valido: false, restante, mensaje: "Ingresa una cantidad válida mayor a cero." };
    }

    if (cantidad > stockLote) {
        return { tipo: "negativo", valido: false, restante, mensaje: `No puedes sacar ${formatearNumero(cantidad)} de este lote. El físico disponible de este lote es ${formatearNumero(stockLote)}.` };
    }

    if (restante < 0) {
        return { tipo: "negativo", valido: false, restante, mensaje: `No puedes despachar ${formatearNumero(cantidad)}. El stock actual es ${formatearNumero(stockActual)}.` };
    }

    if (restante < stockMinimo) {
        const diferencia = stockMinimo - restante;
        return { tipo: "critico", valido: true, restante, mensaje: `Atención: quedarán ${formatearNumero(restante)} unidad(es), ${formatearNumero(diferencia)} por debajo del mínimo.` };
    }

    if (restante === stockMinimo) {
        return { tipo: "limite", valido: true, restante, mensaje: `Atención: el stock quedará exactamente en el mínimo permitido.` };
    }

    if (restante === stockMinimo + 1) {
        return { tipo: "advertencia", valido: true, restante, mensaje: `Atención: quedará solo 1 unidad por encima del stock mínimo.` };
    }

    return { tipo: "ok", valido: true, restante, mensaje: "" };
}

function actualizarEstadoCantidadSalida(fila, mostrarTemporal = false) {
    const input = fila.querySelector(".cantidad-salida-item");
    if (!input) return;

    const estado = evaluarEstadoCantidadSalida(fila);

    input.classList.remove("salida-input-alerta-roja", "salida-input-alerta-amarilla", "is-invalid");

    if (estado.tipo === "negativo" || estado.tipo === "invalido" || estado.tipo === "critico") {
        input.classList.add("salida-input-alerta-roja");
        if (estado.tipo === "negativo" || estado.tipo === "invalido") input.classList.add("is-invalid");
        if (mostrarTemporal) mostrarAlertaCantidadSalida(fila, estado.mensaje, "roja", true);
        return;
    }

    if (estado.tipo === "limite" || estado.tipo === "advertencia") {
        input.classList.add("salida-input-alerta-amarilla");
        if (mostrarTemporal) mostrarAlertaCantidadSalida(fila, estado.mensaje, "amarilla", true);
        return;
    }

    ocultarAlertaCantidadSalida(fila);
}

function mostrarAlertaHoverCantidadSalida(fila) {
    const estado = evaluarEstadoCantidadSalida(fila);
    if (estado.tipo === "critico" || estado.tipo === "negativo" || estado.tipo === "invalido") {
        mostrarAlertaCantidadSalida(fila, estado.mensaje, "roja", false);
    } else if (estado.tipo === "limite" || estado.tipo === "advertencia") {
        mostrarAlertaCantidadSalida(fila, estado.mensaje, "amarilla", false);
    }
}

function mostrarAlertaCantidadSalida(fila, mensaje, color = "roja", autoOcultar = true) {
    const contenedor = fila.querySelector(".cantidad-alerta-container");
    if (!contenedor) return;

    contenedor.innerHTML = `<div class="cantidad-alerta-tooltip ${color === "amarilla" ? "cantidad-alerta-amarilla" : "cantidad-alerta-roja"} mostrar">${escapeHtml(mensaje)}</div>`;
    const alerta = contenedor.querySelector(".cantidad-alerta-tooltip");

    if (autoOcultar) {
        clearTimeout(contenedor._alertaTimeout);
        contenedor._alertaTimeout = setTimeout(() => {
            alerta.classList.remove("mostrar");
            alerta.classList.add("ocultar");
            setTimeout(() => { if (contenedor.contains(alerta)) contenedor.innerHTML = ""; }, 250);
        }, 3000);
    }
}

function ocultarAlertaCantidadSalida(fila) {
    const contenedor = fila.querySelector(".cantidad-alerta-container");
    if (!contenedor) return;
    clearTimeout(contenedor._alertaTimeout);
    const alerta = contenedor.querySelector(".cantidad-alerta-tooltip");
    if (!alerta) return;
    alerta.classList.remove("mostrar");
    alerta.classList.add("ocultar");
    setTimeout(() => { if (contenedor.contains(alerta)) contenedor.innerHTML = ""; }, 220);
}

function eliminarFilaSalida(btn) {
    btn.closest("tr").remove();
    actualizarResumenSalida();
    actualizarEstadoBotonesSalida();
    guardarSalidaInmediata();
}

function validarSalida() {
    const almacenId = document.getElementById("almacenSalida")?.value;
    const tipoDestino = document.getElementById("tipoDestinoSalida")?.value || "LOCAL";
    const localId = document.getElementById("localSalida")?.value;
    const almacenDestinoId = document.getElementById("almacenDestinoSalida")?.value;
    const filas = document.querySelectorAll("#tablaSalida tbody tr");

    const bloqueAreas = document.getElementById("bloqueAreasDestinoSalida");
    if (tipoDestino === "LOCAL" && bloqueAreas && !bloqueAreas.classList.contains("d-none")) {
        const areasSeleccionadas = obtenerAreasDestinoConcatenadas();
        if (!areasSeleccionadas) {
            mostrarInfoSalida("Este local requiere que selecciones al menos un área de destino para el despacho.");
            return false;
        }
    }

    if (!almacenId) { mostrarInfoSalida("Selecciona un almacén."); return false; }
    if (tipoDestino === "LOCAL" && !localId) { mostrarInfoSalida("Selecciona un local destino."); return false; }
    if (tipoDestino === "ALMACEN" && !almacenDestinoId) { mostrarInfoSalida("Selecciona un almacén destino."); return false; }
    if (tipoDestino === "ALMACEN" && String(almacenDestinoId) === String(almacenId)) { mostrarInfoSalida("El almacén destino debe ser diferente al origen."); return false; }
    if (filas.length === 0) { mostrarInfoSalida("Agrega al menos un producto a la salida."); return false; }

    for (const fila of filas) {
        const estado = evaluarEstadoCantidadSalida(fila);
        if (!estado.valido) {
            const input = fila.querySelector(".cantidad-salida-item");
            input?.focus();
            actualizarEstadoCantidadSalida(fila, true);
            return false;
        }
    }
    return true;
}

async function guardarSalidaInmediata() {

    if (cargandoBorradorSalida) return;

    const almacenId = document.getElementById("almacenSalida")?.value;
    if (!almacenId) return;

    if (guardadoEnProcesoSalida) {
        setTimeout(guardarSalidaInmediata, 300);
        return;
    }

    try {
        guardadoEnProcesoSalida = true;
        if (!salidaId) {
            await crearCabeceraSalidaSilenciosa();
        } else {
            await actualizarCabeceraSalidaSilenciosa();
        }
        await sobrescribirDetallesSalida();
        actualizarEstadoBotonesSalida();
    } catch (error) {
        console.error("Error guardado automático:", error);
    } finally {
        guardadoEnProcesoSalida = false;
    }
}

async function crearCabeceraSalidaSilenciosa() {
    const almacenId = document.getElementById("almacenSalida")?.value;
    const localId = document.getElementById("localSalida")?.value;
    const tipoDestino = document.getElementById("tipoDestinoSalida")?.value || "LOCAL";
    const almacenDestinoId = document.getElementById("almacenDestinoSalida")?.value;
    const areasDestino = obtenerAreasDestinoConcatenadas();

    const payload = {
        estado: "PENDIENTE",
        almacenes: { id: Number(almacenId) },
        tipoDestino: tipoDestino,
        areasDestino: tipoDestino === "LOCAL" ? areasDestino : null,
        locales: (tipoDestino === "LOCAL" && localId) ? { id: Number(localId) } : null,
        almacenDestino: (tipoDestino === "ALMACEN" && almacenDestinoId) ? { id: Number(almacenDestinoId) } : null
    };

    const res = await fetch("/api/salidas", {
        method: "POST", headers: { "Content-Type": "application/json" }, credentials: "include",
        body: JSON.stringify(payload)
    });

    if (!res.ok) throw new Error();
    const data = await res.json();
    salidaId = data.id;
}

async function actualizarCabeceraSalidaSilenciosa() {
    const almacenId = document.getElementById("almacenSalida")?.value;
    const localId = document.getElementById("localSalida")?.value;
    const tipoDestino = document.getElementById("tipoDestinoSalida")?.value || "LOCAL";
    const almacenDestinoId = document.getElementById("almacenDestinoSalida")?.value;
    const areasDestino = obtenerAreasDestinoConcatenadas();

    const payload = {
        almacenes: { id: Number(almacenId) },
        tipoDestino: tipoDestino,
        areasDestino: tipoDestino === "LOCAL" ? areasDestino : null,
        locales: (tipoDestino === "LOCAL" && localId) ? { id: Number(localId) } : null,
        almacenDestino: (tipoDestino === "ALMACEN" && almacenDestinoId) ? { id: Number(almacenDestinoId) } : null
    };

    const res = await fetch(`/api/salidas/${salidaId}`, {
        method: "PUT", headers: { "Content-Type": "application/json" }, credentials: "include",
        body: JSON.stringify(payload)
    });

    if (!res.ok) throw new Error();
}

async function sobrescribirDetallesSalida() {
    const filas = document.querySelectorAll("#tablaSalida tbody tr");
    const detallesFormateados = [...filas].map(fila => ({
        producto: { id: Number(fila.dataset.id) },
        lote: { loteId: Number(fila.dataset.loteid) },
        cantidadDespacho: Number(fila.querySelector(".cantidad-salida-item")?.value || 0)
    }));

    const res = await fetch(`/api/detalle-salida/salida/${salidaId}/masivo`, {
        method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify(detallesFormateados)
    });

    if (!res.ok) throw new Error();
}

async function confirmarSalida() {
    if (!validarSalida()) return;
    const ok = await confirmarSwalSalida("Confirmar salida", "Se descontará el stock físico del almacén.", "Sí, confirmar");
    if (!ok) return;

    try {
        mostrarCargandoSalida("Confirmando salida...");
        await guardarSalidaInmediata();

        if (!salidaId) throw new Error("No se pudo registrar.");
        const res = await fetch(`/api/salidas/${salidaId}/confirmar`, { method: 'PATCH' });
        if (!res.ok) throw new Error(await leerMensajeErrorSalida(res) || "Error al confirmar.");

        await limpiarTablaSalidaTrasConfirmar();

        cerrarCargandoSalida();
        mostrarExitoSalida("Salida confirmada correctamente.");
        await new Promise(resolve => setTimeout(resolve, 1800));
    } catch (error) {
        console.error(error);
        cerrarCargandoSalida();
        mostrarErrorSalida(error.message);
    }
}

async function cancelarSalida() {

    const ok = await confirmarSwalSalida(
        "Cancelar salida",
        "Se limpiará todo el formulario y se descartarán los cambios.",
        "Sí, cancelar"
    );

    if (!ok) return;

    try {

        if (salidaId) {
            mostrarCargandoSalida("Cancelando salida...");
            const res = await fetch(`/api/salidas/${salidaId}`, { method: 'DELETE' });
            if (!res.ok) throw new Error(await leerMensajeErrorSalida(res) || "No se pudo cancelar en el servidor.");
        }

        limpiarFormularioSalida();

        if (salidaId) cerrarCargandoSalida();

        mostrarExitoSalida("Formulario limpiado con éxito.");

    } catch (error) {
        console.error(error);
        cerrarCargandoSalida();
        mostrarErrorSalida(error.message || "Error al cancelar.");
    }
}

/**
 * Tras confirmar una salida deja la tabla lista para la siguiente: vacia los productos y
 * olvida la salida ya confirmada, pero conserva el almacen, el destino y las areas elegidas.
 * Recarga el stock para que el buscador muestre las cantidades ya descontadas.
 */
async function limpiarTablaSalidaTrasConfirmar() {
    salidaId = null;

    const tbody = document.querySelector("#tablaSalida tbody");
    if (tbody) tbody.innerHTML = "";

    const buscador = document.getElementById("buscadorSalida");
    if (buscador) buscador.value = "";

    const resultados = document.getElementById("resultadosSalida");
    if (resultados) resultados.innerHTML = "";

    await cargarProductosSalidaPorAlmacen();

    actualizarEstadoBotonesSalida();
    actualizarResumenSalida();
}

function limpiarFormularioSalida() {
    salidaId = null;


    sessionStorage.removeItem("salidasUIState");


    const tbody = document.querySelector("#tablaSalida tbody");
    if (tbody) tbody.innerHTML = "";

    const buscador = document.getElementById("buscadorSalida");
    if (buscador) buscador.value = "";

    const resultados = document.getElementById("resultadosSalida");
    if (resultados) resultados.innerHTML = "";


    const almacenSelect = document.getElementById("almacenSalida");
    if (almacenSelect) almacenSelect.value = "";

    const localSelect = document.getElementById("localSalida");
    if (localSelect) localSelect.value = "";

    const almacenDestinoSelect = document.getElementById("almacenDestinoSalida");
    if (almacenDestinoSelect) almacenDestinoSelect.value = "";

    const tipoDestinoSelect = document.getElementById("tipoDestinoSalida");
    if (tipoDestinoSelect) {
        tipoDestinoSelect.value = "LOCAL";

        document.getElementById("bloqueLocalSalida")?.classList.remove("d-none");
        document.getElementById("bloqueAlmacenDestinoSalida")?.classList.add("d-none");
    }


    document.getElementById("bloqueAreasDestinoSalida")?.classList.add("d-none");
    const gridCheckboxes = document.getElementById("checkboxesAreasDestinoContainer");
    if (gridCheckboxes) gridCheckboxes.innerHTML = "";


    actualizarEstadoBotonesSalida();
    actualizarFlujoSalidaVisual();
    actualizarResumenSalida();
}

function actualizarEstadoBotonesSalida() {
    const btnConfirmar = document.getElementById("btnConfirmarSalida");
    const btnCancelar = document.getElementById("btnCancelarSalida");
    const btnGuardarViejo = document.getElementById("btnGuardarSalida");

    if (btnGuardarViejo) btnGuardarViejo.style.display = "none";

    const cantidadFilas = document.querySelectorAll("#tablaSalida tbody tr").length;
    const hayProductos = cantidadFilas > 0;

    if (btnConfirmar) btnConfirmar.disabled = !hayProductos;
    if (btnCancelar) btnCancelar.disabled = (!hayProductos && !salidaId);
}

function actualizarResumenSalida() {
    const filas = document.querySelectorAll("#tablaSalida tbody tr");
    const resumen = document.getElementById("resumenSalida");
    const totalBox = document.getElementById("montoTotalSalida");

    let totalCantidad = 0;
    let totalImporte = 0;

    filas.forEach(fila => {
        const cantidad = Number(fila.querySelector(".cantidad-salida-item")?.value || 0);
        totalCantidad += cantidad;
        totalImporte += calcularImporteFila(fila);
    });

    if (resumen) resumen.innerHTML = `<strong>${filas.length}</strong> lote(s) · Cantidad total: <strong>${totalCantidad}</strong>`;

    if (totalBox) {
        totalBox.textContent = totalImporte.toLocaleString('es-PE', { style: 'currency', currency: 'PEN' });
        totalBox.classList.remove("anim-total");
        void totalBox.offsetWidth;
        totalBox.classList.add("anim-total");
    }
}

function actualizarFlujoSalidaVisual() {
    const almacenSelect = document.getElementById("almacenSalida");
    const localSelect = document.getElementById("localSalida");
    const tipoDestinoSelect = document.getElementById("tipoDestinoSalida");
    const almacenDestinoSelect = document.getElementById("almacenDestinoSalida");
    const flujoAlmacenNombre = document.getElementById("flujoAlmacenNombre");
    const flujoLocalNombre = document.getElementById("flujoLocalNombre");
    const estadoSalidaBox = document.getElementById("estadoSalidaBox");

    const nombreAlmacen = almacenSelect?.selectedOptions?.[0]?.text?.trim() || "Seleccione almacén";
    const tipoDestino = tipoDestinoSelect?.value || "LOCAL";
    const nombreDestino = tipoDestino === "LOCAL"
        ? (localSelect?.selectedOptions?.[0]?.text?.trim() || "Seleccione local")
        : (almacenDestinoSelect?.selectedOptions?.[0]?.text?.trim() || "Seleccione almacén destino");

    if (flujoAlmacenNombre) flujoAlmacenNombre.textContent = nombreAlmacen;
    if (flujoLocalNombre) flujoLocalNombre.textContent = nombreDestino;
    if (!estadoSalidaBox) return;

    const almacenValido = !!almacenSelect?.value;
    const destinoValido = tipoDestino === "LOCAL" ? !!localSelect?.value : !!almacenDestinoSelect?.value;

    if (almacenValido && destinoValido) {
        estadoSalidaBox.innerHTML = `<span class="badge text-bg-light border text-success"><i class="bi bi-arrow-left-right me-1"></i>Flujo configurado</span><span class="ms-2">Se enviará desde <strong>${escapeHtml(nombreAlmacen)}</strong> hacia <strong>${escapeHtml(nombreDestino)}</strong>.</span>`;
    } else if (almacenValido || destinoValido) {
        estadoSalidaBox.innerHTML = `<span class="badge text-bg-light border text-warning"><i class="bi bi-exclamation-circle me-1"></i>Flujo incompleto</span><span class="ms-2">Completa origen y destino para continuar.</span>`;
    } else {
        estadoSalidaBox.innerHTML = `<span class="text-muted">Selecciona el almacén de origen y el destino.</span>`;
    }
}

function mostrarCargandoSalida(titulo = "Procesando...") { Swal.fire({ title: titulo, text: "Por favor espera", allowOutsideClick: false, allowEscapeKey: false, showConfirmButton: false, didOpen: () => Swal.showLoading() }); }
function cerrarCargandoSalida() { Swal.close(); }
function mostrarExitoSalida(mensaje = "Operación realizada correctamente") { Swal.fire({ title: "¡Buen trabajo!", text: mensaje, icon: "success", timer: 1800, showConfirmButton: false }); }
function mostrarErrorSalida(mensaje = "Ocurrió un error") { Swal.fire({ title: "Error", text: mensaje, icon: "error", confirmButtonText: "Entendido" }); }
function mostrarInfoSalida(mensaje = "Verifica la información") { Swal.fire({ title: "Atención", text: mensaje, icon: "warning", confirmButtonText: "Entendido" }); }
async function confirmarSwalSalida(titulo, texto, confirmText = "Sí, continuar") { const result = await Swal.fire({ title: titulo, text: texto, icon: "question", showCancelButton: true, confirmButtonText: confirmText, cancelButtonText: "Volver", reverseButtons: true, focusCancel: true }); return result.isConfirmed; }
async function leerMensajeErrorSalida(response) { try { const text = await response.text(); return text || null; } catch { return null; } }
function escapeHtml(texto) { return String(texto || "").replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;").replaceAll('"', "&quot;").replaceAll("'", "&#039;"); }
function formatearNumero(num) { return Number(num).toLocaleString('es-PE', { maximumFractionDigits: 2 }); }

function calcularImporteFila(fila) {
    const cantidad = Number(fila.querySelector(".cantidad-salida-item")?.value || 0);
    const precioTexto = fila.querySelector(".precio-item")?.textContent || "0";
    const precio = Number(precioTexto.replace(/[^\d.-]/g, "") || 0);
    const importe = cantidad * precio;
    const celdaImporte = fila.querySelector(".subtotal-item");
    if (celdaImporte) celdaImporte.textContent = importe.toLocaleString('es-PE', { style: 'currency', currency: 'PEN' });
    return importe;
}

async function cargarLocalAutomaticoPorAlmacenSalida() {
    const almacenId = document.getElementById("almacenSalida")?.value;
    const select = document.getElementById("localSalida");
    if (!select) return;

    select.innerHTML = `<option value="">Seleccione local</option>`;
    const bloqueAreas = document.getElementById("bloqueAreasDestinoSalida");
    if (bloqueAreas) bloqueAreas.classList.add("d-none");

    if (!almacenId) return;

    try {
        const res = await fetch(`/api/locales/almacen/${almacenId}`);
        if (!res.ok) throw new Error();
        const data = await res.json();
        const localesActivos = (data || []).filter(l => l.activo !== false);

        localesActivos.forEach(local => {
            select.innerHTML += `<option value="${local.id}">${escapeHtml(local.nombre)}</option>`;
        });

        if (localesActivos.length === 1) {
            select.value = String(localesActivos[0].id);
            if (typeof cargarAreasDelLocalSeleccionado === "function") {
                await cargarAreasDelLocalSeleccionado(select.value);
            }
        }
    } catch (error) {
        select.innerHTML = `<option value="">No disponible</option>`;
    }
}

async function cargarAreasDelLocalSeleccionado(localId) {
    const contenedorBloque = document.getElementById("bloqueAreasDestinoSalida");
    const gridCheckboxes = document.getElementById("checkboxesAreasDestinoContainer");
    const checkTodas = document.getElementById("checkTodasAreasSalida");

    if (!contenedorBloque || !gridCheckboxes) return;

    contenedorBloque.classList.add("d-none");
    gridCheckboxes.innerHTML = "";
    if (checkTodas) checkTodas.checked = false;

    if (!localId) return;

    try {
        const res = await fetch(`/api/locales/${localId}`);
        if (!res.ok) return;
        const local = await res.json();

        if (local.tieneAreas && local.areas && local.areas.length > 0) {
            local.areas.forEach(area => {
                gridCheckboxes.innerHTML += `
                    <div class="col-6 col-md-4 col-lg-3">
                        <div class="form-check">
                            <input class="form-check-input check-area-item" type="checkbox" value="${escapeHtml(area.nombre)}" id="chkArea_${area.id}" onchange="evaluarEstadoCheckTodasAreas()">
                            <label class="form-check-label text-truncate w-100" for="chkArea_${area.id}" title="${escapeHtml(area.nombre)}">${escapeHtml(area.nombre)}</label>
                        </div>
                    </div>
                `;
            });
            contenedorBloque.classList.remove("d-none");
        }
    } catch (error) {
        console.error(error);
    }
}

function seleccionarTodasLasAreasSalida(masterCheckbox) {
    const checks = document.querySelectorAll(".check-area-item");
    checks.forEach(chk => chk.checked = masterCheckbox.checked);
    guardarEstadoUISalidas();
    guardarSalidaInmediata();
}

function evaluarEstadoCheckTodasAreas() {
    const checks = document.querySelectorAll(".check-area-item");
    const checkTodas = document.getElementById("checkTodasAreasSalida");

    if (checkTodas && checks.length > 0) {
        const todosMarcados = [...checks].every(chk => chk.checked);
        checkTodas.checked = todosMarcados;
    }


    guardarEstadoUISalidas();
    guardarSalidaInmediata();
}

function obtenerAreasDestinoConcatenadas() {
    const checks = document.querySelectorAll(".check-area-item:checked");
    if (checks.length === 0) return null;
    return [...checks].map(chk => chk.value).join(", ");
}

async function cargarBorradorRemotoSalida() {
    const almacenId = document.getElementById("almacenSalida")?.value;
    salidaId = null;
    const tbody = document.querySelector("#tablaSalida tbody");
    if (tbody) tbody.innerHTML = "";
    actualizarResumenSalida();

    if (!almacenId) return;

    try {
        cargandoBorradorSalida = true; // ACTIVA EL ESCUDO

        const res = await fetch(`/api/salidas/borrador/almacen/${almacenId}`);
        if (!res.ok) return;

        const data = await res.json();
        const actualSalidaId = data.id || data.salidaId;

        if (data && actualSalidaId) {
            salidaId = actualSalidaId;

            if (data.tipoDestino) {
                const tipoSelect = document.getElementById("tipoDestinoSalida");
                if (tipoSelect) tipoSelect.value = data.tipoDestino;

                if (data.tipoDestino === "ALMACEN") {
                    document.getElementById("bloqueLocalSalida")?.classList.add("d-none");
                    document.getElementById("bloqueAlmacenDestinoSalida")?.classList.remove("d-none");
                    await cargarAlmacenesDestinoSalida();
                } else {
                    document.getElementById("bloqueLocalSalida")?.classList.remove("d-none");
                    document.getElementById("bloqueAlmacenDestinoSalida")?.classList.add("d-none");
                }
            }

            if (data.almacenDestino && data.almacenDestino.id) {
                const destSelect = document.getElementById("almacenDestinoSalida");
                if (destSelect) destSelect.value = data.almacenDestino.id;
            }

            if (data.locales && data.locales.id) {
                const localSelect = document.getElementById("localSalida");
                if (localSelect) localSelect.value = data.locales.id;

                await cargarAreasDelLocalSeleccionado(data.locales.id);

                if (data.areasDestino) {
                    const areasGuardadas = data.areasDestino.split(", ").map(a => a.trim());
                    const checkboxesExistentes = document.querySelectorAll(".check-area-item");
                    checkboxesExistentes.forEach(chk => {
                        if (areasGuardadas.includes(chk.value.trim())) chk.checked = true;
                    });

                    const checkTodas = document.getElementById("checkTodasAreasSalida");
                    if (checkTodas && checkboxesExistentes.length > 0) {
                        checkTodas.checked = [...checkboxesExistentes].every(chk => chk.checked);
                    }
                }
            }

            const detalles = data.detalles || data.detalleSalida || [];

            detalles.forEach(item => {
                const targetProductoId = item.producto?.id || item.productoId;
                const loteInfo = item.lote || {};
                const producto = productosSalidaGlobal.find(p => String(p.id) === String(targetProductoId));

                if (!producto) return;

                const fila = document.createElement("tr");
                fila.dataset.id = producto.id;
                fila.dataset.loteid = loteInfo.loteId || loteInfo.id;
                fila.dataset.stockActual = producto.stockActual || 0;
                fila.dataset.stockMinimo = producto.stockMinimo || 0;
                fila.dataset.stockLote = loteInfo.cantidadDisponible || item.cantidadDespacho;

                const precio = Number(producto.precioActual || loteInfo.costoUnitario || 0);
                const codigoLote = loteInfo.codigoLote || `LT-${fila.dataset.loteid}`;
                const fechaCompra = loteInfo.fechaIngreso ? new Date(loteInfo.fechaIngreso).toLocaleDateString('es-PE') : "-";

                fila.innerHTML = `
                    <td class="align-middle">${escapeHtml(producto.categoria?.nombre || "-")}</td>
                    <td class="align-middle fw-medium">${escapeHtml(producto.nombre || "-")}</td>
                    <td class="align-middle"><span class="badge bg-secondary">${codigoLote}</span></td>
                    <td class="align-middle text-muted">${fechaCompra}</td>
                    <td class="align-middle">${escapeHtml(producto.unidadMedida || "-")}</td>
                    <td class="align-middle text-muted">${fila.dataset.stockLote} max.</td>
                    <td class="align-middle">
                        <div class="cantidad-salida-wrap position-relative mx-auto" style="max-width: 120px;">
                            <div class="cantidad-alerta-container"></div>
                            <input type="number" class="form-control cantidad-salida-item text-center" value="${item.cantidadDespacho}" min="0.01" step="0.01">
                        </div>
                    </td>
                    <td class="align-middle precio-item">${precio.toFixed(2)}</td>
                    <td class="align-middle subtotal-item fw-semibold text-center">S/ 0.00</td>
                    <td class="align-middle"><button type="button" class="btn btn-sm btn-danger" onclick="eliminarFilaSalida(this)"><i class="bi bi-trash"></i></button></td>
                `;

                tbody.appendChild(fila);

                const input = fila.querySelector(".cantidad-salida-item");
                input?.addEventListener("change", () => {
                    recalcularFilaSalida(fila);
                    actualizarEstadoCantidadSalida(fila, true);
                    actualizarResumenSalida();
                    actualizarEstadoBotonesSalida();
                    guardarSalidaInmediata();
                });

                recalcularFilaSalida(fila);
                actualizarEstadoCantidadSalida(fila, false);
            });

            actualizarResumenSalida();
            actualizarFlujoSalidaVisual();
            actualizarEstadoBotonesSalida();
        }
    } catch (error) {
        console.error(error);
    } finally {
        cargandoBorradorSalida = false;
    }
}

function guardarEstadoUISalidas() {
    const estado = {
        almacen: document.getElementById("almacenSalida")?.value || "",
        tipo: document.getElementById("tipoDestinoSalida")?.value || "LOCAL",
        local: document.getElementById("localSalida")?.value || "",
        almacenDest: document.getElementById("almacenDestinoSalida")?.value || "",
        areas: obtenerAreasDestinoConcatenadas() || ""
    };
    sessionStorage.setItem("salidasUIState", JSON.stringify(estado));
}

async function restaurarEstadoUISalidas() {
    const stateStr = sessionStorage.getItem("salidasUIState");
    if (!stateStr) return false;

    const state = JSON.parse(stateStr);
    const almacenSelect = document.getElementById("almacenSalida");

    if (almacenSelect && state.almacen) {
        almacenSelect.value = state.almacen;
        await cargarLocalAutomaticoPorAlmacenSalida();
        await cargarAlmacenesDestinoSalida();

        const tipoSelect = document.getElementById("tipoDestinoSalida");
        if (tipoSelect && state.tipo) {
            tipoSelect.value = state.tipo;

            if (state.tipo === "ALMACEN") {
                document.getElementById("bloqueLocalSalida")?.classList.add("d-none");
                document.getElementById("bloqueAlmacenDestinoSalida")?.classList.remove("d-none");
                await cargarAlmacenesDestinoSalida();
                const destSelect = document.getElementById("almacenDestinoSalida");
                if (destSelect && state.almacenDest) destSelect.value = state.almacenDest;
            } else {
                document.getElementById("bloqueLocalSalida")?.classList.remove("d-none");
                document.getElementById("bloqueAlmacenDestinoSalida")?.classList.add("d-none");
                const localSelect = document.getElementById("localSalida");
                if (localSelect && state.local) {
                    localSelect.value = state.local;
                    await cargarAreasDelLocalSeleccionado(state.local);
                    if (state.areas) {
                        const areasGuardadas = state.areas.split(", ").map(a => a.trim());
                        document.querySelectorAll(".check-area-item").forEach(chk => {
                            if (areasGuardadas.includes(chk.value.trim())) chk.checked = true;
                        });
                        const checkTodas = document.getElementById("checkTodasAreasSalida");
                        const checks = document.querySelectorAll(".check-area-item");
                        if (checkTodas && checks.length > 0) checkTodas.checked = [...checks].every(chk => chk.checked);
                    }
                }
            }
        }
        // Recien aqui el tipo y el almacen destino estan restaurados: se cargan los productos en comun
        await cargarProductosSalidaPorAlmacen();
        return true;
    }
    return false;
}

function restaurarChecksDeMemoria() {
    const stateStr = sessionStorage.getItem("salidasUIState");
    if (!stateStr) return;

    const state = JSON.parse(stateStr);

    if (state.areas) {
        const areasGuardadas = state.areas.split(", ").map(a => a.trim());
        document.querySelectorAll(".check-area-item").forEach(chk => {
            if (areasGuardadas.includes(chk.value.trim())) {
                chk.checked = true;
            }
        });

        const checkTodas = document.getElementById("checkTodasAreasSalida");
        const checks = document.querySelectorAll(".check-area-item");
        if (checkTodas && checks.length > 0) {
            checkTodas.checked = [...checks].every(chk => chk.checked);
        }
    }
}

