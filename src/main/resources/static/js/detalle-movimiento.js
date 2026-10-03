document.addEventListener("DOMContentLoaded", async () => {
    const params = new URLSearchParams(window.location.search);
    const referencia = params.get("ref");
    const printOnLoad = params.get("print") === "true";

    if (!referencia) {
        renderError("No se recibió la referencia del movimiento.");
        return;
    }

    await cargarDetalleMovimiento(referencia, printOnLoad);
});

async function cargarDetalleMovimiento(referencia, printOnLoad = false) {
    try {
        const response = await fetch(`/api/movimientos/detalle/${encodeURIComponent(referencia)}`);

        if (!response.ok) {
            throw new Error("No se pudo cargar el detalle del movimiento.");
        }

        const data = await response.json();
        renderDetalleMovimiento(data);

        if (printOnLoad) {
            setTimeout(() => {
                window.print();
            }, 300);
        }

    } catch (error) {
        console.error(error);
        renderError(error.message || "Ocurrió un error al obtener el detalle.");
    }
}

function renderDetalleMovimiento(m) {
    const contenedor = document.getElementById("detalleMovimiento");
    const productos = Array.isArray(m.productos) ? m.productos : [];

    let totalCalculadoJs = 0;
    const tipoUpper = String(m.tipo || "").toUpperCase();
    const esIngreso = tipoUpper === "INGRESO";
    const esMerma = tipoUpper === "MERMA";
    const esTraspaso = tipoUpper === "TRASPASO";
    const esAnulacion = tipoUpper === "AJUSTE" && Boolean(m.anulacionDocumentoTipo);

    const filasProductos = productos.map((item, index) => {
        const cantidad = Number(item.cantidad || 0);
        const precio = Number(item.precioActual || 0);

        const importeBackend = Number(item.importe || 0);
        const importe = importeBackend > 0 ? importeBackend : (cantidad * precio);

        totalCalculadoJs += importe;

        return `
            <tr>
                <td class="text-center">${index + 1}</td>
                <td>
                    <div class="fw-semibold">${item.productoNombre ?? "-"}</div>
                    <small class="text-muted">${item.descripcion ?? "Sin descripción"}</small>
                </td>
                <td>${item.categoria ?? "-"}</td>
                <td class="text-center">${item.unidadMedida ?? "-"}</td>
                <td class="text-center">${formatearNumero(cantidad)}</td>
                ${esMerma ? `<td class="text-start"><strong>${item.motivoMermaNombre ?? "-"}</strong><br><small class="text-muted">${item.motivoMermaDescripcion ?? ""}</small></td>` : ""}
                ${esIngreso ? `<td>${item.proveedorNombre ?? "-"}</td>` : ""}
                ${esAnulacion ? `
                    <td class="text-end">${formatearNumero(item.stockAntesOrigen)}</td>
                    <td class="text-end fw-semibold">${formatearNumero(item.stockDespuesOrigen)}</td>` : ""}
                <td class="text-end">${formatearMoneda(precio)}</td>
                ${esIngreso ? `<td class="text-center">${item.metodoPago ?? "-"}</td>` : ""}
                <td class="text-end fw-semibold">${formatearMoneda(importe)}</td>
            </tr>
        `;
    }).join("");

    const fecha = formatearFechaHora(m.fecha);
    const badgeTipo = obtenerBadgeTipo(m.tipo);
    const tablaTraspasoHtml = esTraspaso ? renderTablaTraspaso(m) : "";

    contenedor.innerHTML = `
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-body">
                <div class="row g-4 align-items-center">
                    <div class="col-md-8">
                        <div class="d-flex align-items-center gap-3 flex-wrap mb-2">
                            <span class="badge ${badgeTipo} px-3 py-2 fs-6">${m.tipo ?? "-"}</span>
                            <span class="text-muted">Referencia: <strong>${m.referencia ?? "-"}</strong></span>
                            
                        </div>

                        <div class="row g-3 mt-1">
                            <div class="col-md-6">
                                <small class="text-muted d-block">Fecha del movimiento</small>
                                <strong>${fecha}</strong>
                            </div>
                            <div class="col-md-6">
                                <small class="text-muted d-block">Almacén</small>
                                <strong>${m.almacenNombre ?? "-"}</strong>
                            </div>
                            <div class="col-md-6">
                                <small class="text-muted d-block">Usuario</small>
                                <strong>${m.usuarioNombre ?? "-"}</strong>
                            </div>
                            <div class="col-md-6">
                                <small class="text-muted d-block">Total de items</small>
                                <strong>${m.totalItems ?? productos.length}</strong>
                            </div>
                        </div>
                    </div>

                    <div class="col-md-4">
                        <div class="border rounded-4 p-3 bg-light text-md-end">
                            <small class="text-muted d-block">Importe total calculado</small>
                            <div class="fs-3 fw-bold text-primary">${formatearMoneda(totalCalculadoJs)}</div>
                            <small class="text-muted">Revisa</small>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        ${esAnulacion ? renderAnulacion(m) : esTraspaso ? "" : renderDocumentoRelacionado(m)}

        ${esTraspaso ? tablaTraspasoHtml : `
            <div class="card border-0 shadow-sm">
                <div class="card-header bg-white fw-semibold d-flex justify-content-between align-items-center">
                    <span><i class="bi bi-box-seam me-2"></i>Detalle de Productos</span>
                    <span class="text-muted small">${productos.length} producto(s)</span>
                </div>

                <div class="table-responsive">
                    <table class="table table-hover align-middle mb-0">
                        <thead class="table-light text-center">
                            <tr>
                                <th style="width: 60px;">#</th>
                                <th>Producto</th>
                                <th>Categoría</th>
                                <th style="width: 110px;">Unidad</th>
                                <th style="width: 120px;">Cantidad</th>
                                ${esMerma ? `<th style="width: 220px;">Motivo</th>` : ""}
                                ${esIngreso ? `<th style="width: 180px;">Proveedor</th>` : ""}
                                ${esAnulacion ? `
                                    <th style="width: 130px;">Stock antes</th>
                                    <th style="width: 130px;">Stock después</th>` : ""}
                                <th style="width: 140px;">Precio</th>
                                ${esIngreso ? `<th style="width: 160px;">Método de Pago</th>` : ""}
                                <th style="width: 150px;">Importe</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${filasProductos || `
                                <tr>
                                    <td colspan="${(esMerma ? (esIngreso ? 10 : 8) : (esIngreso ? 9 : 7)) + (esAnulacion ? 2 : 0)}" class="text-center py-4 text-muted">
                                        No hay productos asociados a este movimiento.
                                    </td>
                                </tr>
                            `}
                        </tbody>
                        <tfoot class="table-light">
                            <tr>
                                <th colspan="${(esMerma ? (esIngreso ? 9 : 7) : (esIngreso ? 8 : 6)) + (esAnulacion ? 2 : 0)}" class="text-end">Importe Total</th>
                                <th class="text-end fs-6">${formatearMoneda(totalCalculadoJs)}</th>
                            </tr>
                        </tfoot>
                    </table>
                </div>
            </div>
        `}
    `;
}

function renderTablaTraspaso(m) {
    const items = Array.isArray(m.detallesTraspaso) && m.detallesTraspaso.length
        ? m.detallesTraspaso
        : (Array.isArray(m.productos) ? m.productos : []);

    return `
        <div class="card border-0 shadow-sm">
            <div class="card-header bg-white fw-semibold d-flex justify-content-between align-items-center">
                <span><i class="bi bi-arrow-left-right me-2"></i>Detalle de Traspaso</span>
                <span class="text-muted small">${items.length} producto(s)</span>
            </div>

            <div class="p-3">
                <div class="traspaso-header mb-3">
                    <div class="traspaso-header-box text-center">
                        <small class="text-muted d-block">Almacén origen</small>
                        <strong>${m.almacenNombre ?? "-"}</strong>
                    </div>

                    <div class="traspaso-header-arrow text-center">
                        <i class="bi bi-arrow-right fs-4"></i>
                    </div>

                    <div class="traspaso-header-box text-center">
                        <small class="text-muted d-block">Almacén destino</small>
                        <strong>${m.almacenDestinoNombre ?? "-"}</strong>
                    </div>
                </div>

                <div class="traspaso-body">
                    ${items.map(item => `
                        <div class="traspaso-row">
                            <div class="traspaso-col">
                                <div class="fw-semibold">${item.productoNombre ?? "-"}</div>
                                <small class="text-muted d-block">${item.descripcion ?? "Sin descripción"}</small>
                                <div class="mt-2">
                                    <span class="text-muted">Antes:</span>
                                    <strong>${formatearNumero(item.stockAntesOrigen)}</strong>
                                    <span class="mx-2">→</span>
                                    <span class="text-muted">Después:</span>
                                    <strong>${formatearNumero(item.stockDespuesOrigen)}</strong>
                                </div>
                            </div>

                            <div class="traspaso-centro text-center">
                                <div class="traspaso-cantidad-chip">
                                    +${formatearNumero(item.cantidad)}
                                </div>
                                <small class="text-muted d-block mt-1">${item.unidadMedida ?? "-"}</small>
                            </div>

                            <div class="traspaso-col">
                                <div class="fw-semibold">${item.productoNombre ?? "-"}</div>
                                <small class="text-muted d-block">${item.descripcion ?? "Sin descripción"}</small>
                                <div class="mt-2">
                                    <span class="text-muted">Antes:</span>
                                    <strong>${formatearNumero(item.stockAntesDestino)}</strong>
                                    <span class="mx-2">→</span>
                                    <span class="text-muted">Después:</span>
                                    <strong>${formatearNumero(item.stockDespuesDestino)}</strong>
                                </div>
                            </div>
                        </div>
                    `).join("")}
                </div>
            </div>
        </div>
    `;
}

const NOMBRE_DOCUMENTO_ANULADO = {
    ORDEN_COMPRA: { nombre: "Ingreso (Orden de compra)", icono: "bi-box-arrow-in-down" },
    SALIDA:       { nombre: "Salida",                     icono: "bi-box-arrow-up" },
    MERMA:        { nombre: "Merma",                      icono: "bi-trash3" }
};

/**
 * Lo que cuenta un ajuste de anulación: qué documento se corrigió, cuándo
 * ocurrió el error, quién lo anuló y por qué. El "cómo quedó" va en la tabla
 * de productos, con el stock antes y después.
 */
function renderAnulacion(m) {
    const doc = NOMBRE_DOCUMENTO_ANULADO[m.anulacionDocumentoTipo]
        || { nombre: m.anulacionDocumentoTipo, icono: "bi-file-earmark" };

    return `
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-header bg-white fw-semibold">
                <i class="bi bi-arrow-counterclockwise me-2 text-danger"></i>Corrección por anulación
            </div>
            <div class="card-body">
                <div class="alert alert-warning py-2 small mb-3">
                    Este movimiento no es una operación de almacén: es la devolución que hizo el sistema
                    al anular un documento. El documento original sigue en el historial, marcado como anulado.
                </div>

                <div class="row g-3">
                    <div class="col-md-4">
                        <small class="text-muted d-block">Documento anulado</small>
                        <strong><i class="bi ${doc.icono} me-1"></i>${doc.nombre} #${m.anulacionDocumentoId ?? "-"}</strong>
                    </div>
                    <div class="col-md-4">
                        <small class="text-muted d-block">Se registró el</small>
                        <strong>${formatearFechaHora(m.anulacionDocumentoFecha)}</strong>
                    </div>
                    <div class="col-md-4">
                        <small class="text-muted d-block">Se anuló el</small>
                        <strong>${formatearFechaHora(m.anulacionFecha)}</strong>
                    </div>
                    <div class="col-md-4">
                        <small class="text-muted d-block">Anulado por</small>
                        <strong>${m.anulacionUsuarioNombre ?? "-"}</strong>
                    </div>
                    <div class="col-md-8">
                        <small class="text-muted d-block">Motivo</small>
                        <strong>${m.anulacionMotivo ?? "-"}</strong>
                    </div>
                </div>
            </div>
        </div>`;
}

function renderDocumentoRelacionado(m) {
    if (m.referencia && m.referencia.startsWith("OC-")) {
        return `
            <div class="card border-0 shadow-sm mb-4">
                <div class="card-header bg-white fw-semibold">
                    <i class="bi bi-receipt me-2"></i>Detalle de Orden de Compra
                </div>
                <div class="card-body">
                    <div class="row g-3">
                        <div class="col-md-4">
                            <small class="text-muted d-block">ID Orden</small>
                            <strong>${m.ordenCompraId ?? "-"}</strong>
                        </div>
                        <div class="col-md-4">
                            <small class="text-muted d-block">Fecha</small>
                            <strong>${formatearFechaHora(m.ordenCompraFecha)}</strong>
                        </div>
                        <div class="col-md-4">
                            <small class="text-muted d-block">Estado</small>
                            <strong>${m.ordenCompraEstado ?? "-"}</strong>
                        </div>
                        <div class="col-md-12">
                            <small class="text-muted d-block">Monto total registrado</small>
                            <strong>${formatearMoneda(m.ordenCompraMontoTotal || 0)}</strong>
                        </div>
                    </div>
                </div>
            </div>
        `;
    }

    if (m.referencia && m.referencia.startsWith("SAL-")) {
        return `
            <div class="card border-0 shadow-sm mb-4">
                <div class="card-header bg-white fw-semibold">
                    <i class="bi bi-truck me-2"></i>Detalle de Salida
                </div>
                <div class="card-body">
                    <div class="row g-3">
                        <div class="col-md-3">
                            <small class="text-muted d-block">ID Salida</small>
                            <strong>${m.salidaId ?? "-"}</strong>
                        </div>
                        <div class="col-md-3">
                            <small class="text-muted d-block">Fecha</small>
                            <strong>${formatearFechaHora(m.salidaFecha)}</strong>
                        </div>
                        <div class="col-md-3">
                            <small class="text-muted d-block">Estado</small>
                            <strong>${m.salidaEstado ?? "-"}</strong>
                        </div>
                        <div class="col-md-3">
                            <small class="text-muted d-block">Local destino</small>
                            <strong>${m.localDestinoNombre ?? "-"}</strong>
                        </div>
                        ${m.areasDestino ? `
                        <div class="col-md-12">
                            <small class="text-muted d-block">Áreas destino</small>
                            <strong>${m.areasDestino}</strong>
                        </div>
                        ` : ''}
                    </div>
                </div>
            </div>
        `;
    }

    if (m.referencia && m.referencia.startsWith("MER-")) {
        return `
            <div class="card border-0 shadow-sm mb-4">
                <div class="card-header bg-white fw-semibold">
                    <i class="bi bi-exclamation-triangle me-2"></i>Detalle de Merma
                </div>
                <div class="card-body">
                    <div class="row g-3">
                        <div class="col-md-3">
                            <small class="text-muted d-block">ID Merma</small>
                            <strong>${m.mermaId ?? "-"}</strong>
                        </div>
                        <div class="col-md-3">
                            <small class="text-muted d-block">Fecha</small>
                            <strong>${formatearFechaHora(m.mermaFecha)}</strong>
                        </div>
                        <div class="col-md-3">
                            <small class="text-muted d-block">Estado</small>
                            <strong>${m.mermaEstado ?? "-"}</strong>
                        </div>
                        <div class="col-md-12">
                            <small class="text-muted d-block">Observación</small>
                            <strong>${m.mermaObservacion ?? "-"}</strong>
                        </div>
                    </div>
                </div>
            </div>
        `;
    }

    return "";
}

function obtenerBadgeTipo(tipo) {
    if (tipo === "INGRESO") return "bg-success";
    if (tipo === "SALIDA") return "bg-warning text-dark";
    if (tipo === "MERMA") return "bg-danger";
    return "bg-secondary";
}

function formatearFechaHora(valor) {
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

function formatearMoneda(valor) {
    return new Intl.NumberFormat("es-PE", {
        style: "currency",
        currency: "PEN"
    }).format(Number(valor || 0));
}

function formatearNumero(valor) {
    return new Intl.NumberFormat("es-PE", {
        minimumFractionDigits: 0,
        maximumFractionDigits: 2
    }).format(Number(valor || 0));
}

function volverMovimientos() {
    window.location.href = "/index";
    sessionStorage.setItem("abrirVistaAlCargar", "/movimientos");
}

function renderError(mensaje) {
    const contenedor = document.getElementById("detalleMovimiento");
    contenedor.innerHTML = `
        <div class="alert alert-danger shadow-sm">
            <i class="bi bi-exclamation-triangle me-2"></i>
            ${mensaje}
        </div>
    `;
}