/* =====================================================================
 *  Anulación de documentos confirmados
 *  ---------------------------------------------------------------------
 *  Un movimiento confirmado no se edita ni se borra. Aquí el supervisor
 *  anula el documento y el sistema devuelve el stock dejando constancia.
 * ===================================================================== */

let paginadorAnulables = null;
let almacenesAnulacion = [];

async function initAnulaciones() {
    await cargarAlmacenesAnulacion();

    ["anulacionTipo", "anulacionAlmacen"].forEach(id =>
        document.getElementById(id)?.addEventListener("change", () => paginadorAnulables?.reiniciar()));

    initTablaAnulables();
    await cargarHistorialAnulaciones();

    if (typeof aplicarPermisosEnVista === "function") aplicarPermisosEnVista();
}

async function cargarAlmacenesAnulacion() {
    almacenesAnulacion = await fetch("/api/almacenes/mis-almacenes", { credentials: "include" })
        .then(r => r.ok ? r.json() : []).catch(() => []);

    const select = document.getElementById("anulacionAlmacen");
    if (!select) return;
    select.innerHTML = '<option value="">Todos los almacenes</option>' +
        almacenesAnulacion.filter(a => a.activo !== false)
            .map(a => `<option value="${a.id}">${escaparAnulacion(a.nombre)}</option>`).join("");
}

function initTablaAnulables() {
    paginadorAnulables = TablaPaginada.crear({
        tabla: 'tablaAnulables',
        etiqueta: 'documentos',
        mensajeVacio: 'No hay documentos dentro del plazo para anular.',
        iconoVacio: 'bi-check2-circle',
        url: ({ page, size }) => {
            const tipo = document.getElementById("anulacionTipo")?.value || "";
            const almacen = document.getElementById("anulacionAlmacen")?.value || "";
            return `/api/anulaciones/anulables?page=${page}&size=${size}`
                + (tipo ? `&tipo=${tipo}` : "") + (almacen ? `&almacenId=${almacen}` : "");
        },
        render: filaAnulable
    });

    paginadorAnulables.cargar();
}

const ETIQUETA_DOCUMENTO = {
    ORDEN_COMPRA: { nombre: "Ingreso", icono: "bi-box-arrow-in-down", color: "primary" },
    SALIDA:       { nombre: "Salida",  icono: "bi-box-arrow-up",      color: "secondary" },
    MERMA:        { nombre: "Merma",   icono: "bi-trash3",            color: "danger" }
};

function filaAnulable(d) {
    const etiqueta = ETIQUETA_DOCUMENTO[d.documentoTipo] || { nombre: d.documentoTipo, icono: "bi-file", color: "secondary" };

    return `
        <tr>
            <td class="fw-semibold text-start">
                <i class="bi ${etiqueta.icono} text-${etiqueta.color} me-1"></i>
                ${etiqueta.nombre} #${d.documentoId}
            </td>
            <td>${formatearFechaAnulacion(d.fecha)}</td>
            <td>${escaparAnulacion(d.almacenNombre || "-")}</td>
            <td class="text-start">${escaparAnulacion(d.referencia || "-")}</td>
            <td>${d.items ?? "-"}</td>
            <td>${pintarActividadPosterior(d.movimientosPosteriores)}</td>
            <td class="td-acciones">
                <div class="d-flex justify-content-center gap-2 flex-nowrap">
                    <button class="btn btn-sm btn-outline-danger" title="Anular"
                            onclick='anularDocumento(${JSON.stringify(d.documentoTipo)}, ${d.documentoId}, ${JSON.stringify(etiqueta.nombre)}, ${d.movimientosPosteriores ?? 0})'>
                        <i class="bi bi-x-octagon"></i>
                    </button>
                </div>
            </td>
        </tr>`;
}

/**
 * Cuanto se movio despues del documento. No impide anular: avisa.
 * Mientras mas actividad hay encima, menos probable es que la mercaderia
 * vuelva de verdad y mas se parece a un descuadre de inventario.
 */
function pintarActividadPosterior(cantidad) {
    const n = Number(cantidad || 0);
    if (n === 0) return '<span class="badge badge-soft-success">Es el último</span>';
    if (n <= 5) return `<span class="badge badge-soft-warning">${n} movimiento(s) después</span>`;
    return `<span class="badge badge-soft-danger" title="Con tanta actividad encima, revisa si no conviene un ajuste de inventario">${n} movimientos después</span>`;
}

async function anularDocumento(tipo, id, etiqueta, posteriores = 0) {
    const advertencia = posteriores > 0
        ? `<div class="alert alert-warning py-2 small mb-2">
             Después de este documento hubo <strong>${posteriores} movimiento(s)</strong> de los mismos productos.
             Si la mercadería ya no va a volver físicamente, corresponde un ajuste de inventario y no una anulación.
           </div>`
        : "";

    const { value: motivo, isConfirmed } = await Swal.fire({
        title: `¿Anular ${etiqueta} #${id}?`,
        html: `${advertencia}
               <p class="text-muted small mb-2">El stock vuelve a como estaba antes de este documento.
               Queda registrado con tu nombre y no se puede deshacer.</p>`,
        icon: "warning",
        input: "textarea",
        inputLabel: "Motivo de la anulación",
        inputPlaceholder: "Explica qué pasó...",
        inputAttributes: { maxlength: 300 },
        showCancelButton: true,
        confirmButtonText: "Sí, anular",
        cancelButtonText: "Volver",
        confirmButtonColor: "#dc2626",
        reverseButtons: true,
        focusCancel: true,
        inputValidator: valor => (!valor || valor.trim().length < 5)
            ? "Escribe el motivo (al menos 5 caracteres)" : undefined
    });

    if (!isConfirmed) return;

    try {
        mostrarCargandoAnulacion("Anulando y devolviendo el stock...");

        const res = await fetch("/api/anulaciones", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            credentials: "include",
            body: JSON.stringify({ documentoTipo: tipo, documentoId: id, motivo })
        });

        if (!res.ok) {
            throw new Error(await leerMensajeErrorAnulacion(res) || "No se pudo anular el documento.");
        }

        const data = await res.json();
        await paginadorAnulables.recargar();
        await cargarHistorialAnulaciones();

        mostrarExitoAnulacion(`${etiqueta} #${id} anulada. Se devolvió el stock de ${data.productosDevueltos} producto(s).`);
    } catch (error) {
        cerrarCargandoAnulacion();
        mostrarErrorAnulacion(error.message || "No se pudo anular el documento.");
    }
}

async function cargarHistorialAnulaciones() {
    const cuerpo = document.getElementById("tablaHistorialAnulaciones");
    if (!cuerpo) return;

    try {
        const filas = await fetch("/api/anulaciones/historial", { credentials: "include" })
            .then(r => r.ok ? r.json() : []);

        cuerpo.innerHTML = filas.length ? filas.map(a => {
            const etiqueta = ETIQUETA_DOCUMENTO[a.documentoTipo] || { nombre: a.documentoTipo };
            return `
                <tr>
                    <td class="fw-semibold">${etiqueta.nombre} #${a.documentoId}</td>
                    <td>${formatearFechaAnulacion(a.fecha, true)}</td>
                    <td>${escaparAnulacion(a.usuarioNombre || "-")}</td>
                    <td class="text-start">${escaparAnulacion(a.motivo)}</td>
                </tr>`;
        }).join("")
        : '<tr><td colspan="4" class="text-center text-muted">Todavía no se ha anulado ningún documento.</td></tr>';
    } catch (error) {
        console.error(error);
        cuerpo.innerHTML = '<tr><td colspan="4" class="text-center text-danger">No se pudo cargar el historial.</td></tr>';
    }
}

// ---------------- avisos ----------------

function mostrarCargandoAnulacion(titulo = "Procesando...") {
    Swal.fire({
        title: titulo,
        text: "Por favor espera",
        allowOutsideClick: false,
        allowEscapeKey: false,
        showConfirmButton: false,
        didOpen: () => Swal.showLoading()
    });
}

function cerrarCargandoAnulacion() {
    Swal.close();
}

function mostrarExitoAnulacion(mensaje) {
    Swal.fire({ title: "Documento anulado", text: mensaje, icon: "success", confirmButtonText: "Entendido" });
}

function mostrarErrorAnulacion(mensaje = "Ocurrió un error") {
    Swal.fire({ title: "No se pudo anular", text: mensaje, icon: "error", confirmButtonText: "Entendido" });
}

async function leerMensajeErrorAnulacion(response) {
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

function formatearFechaAnulacion(valor, conHora = false) {
    if (!valor) return "-";
    const fecha = new Date(valor);
    if (isNaN(fecha)) return "-";
    const opciones = { day: "2-digit", month: "2-digit", year: "numeric" };
    if (conHora) { opciones.hour = "2-digit"; opciones.minute = "2-digit"; }
    return fecha.toLocaleString("es-PE", opciones);
}

function escaparAnulacion(texto) {
    return String(texto ?? "")
        .replace(/&/g, "&amp;").replace(/</g, "&lt;")
        .replace(/>/g, "&gt;").replace(/"/g, "&quot;");
}
