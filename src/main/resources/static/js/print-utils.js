async function abrirDocumentoImprimible(contenido, nombreDocumento) {
    const ventana = window.open('', '_blank');
    if (!ventana) {
        mostrarInfo('Permite ventanas emergentes para imprimir el documento.');
        return;
    }

    const html = `
        <!DOCTYPE html>
        <html lang="es">
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>${escapeHtml(nombreDocumento)}</title>

            <style>
            .TableReport{
            font-size: 12px;}
            </style>

            <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet">
            <style>
                body { font-family: "Segoe UI", Tahoma, Geneva, Verdana, sans-serif; color: #212529; padding: 24px; background: #f8f7f5; }
                .page-title { margin-bottom: 1.5rem; }
                .print-card { background: white; border-radius: 18px; box-shadow: 0 10px 30px rgba(0,0,0,.08); padding: 20px; }
                .table th, .table td { vertical-align: middle; }
                .table thead th { background: #111827; color: white; }
                .text-muted { color: #6b7280 !important; }
                .badge-print { display: inline-flex; align-items: center; justify-content: center; padding: .45rem .85rem; border-radius: 999px; background: #eef2ff; color: #1d4ed8; font-weight: 600; }
                .no-print { display: none !important; }
                @media print {
                    body { padding: 0; background: white; }
                    .page-title { page-break-after: avoid; }
                    .print-card { box-shadow: none; border: none; }
                    .no-print { display: none !important; }
                }
            </style>
        </head>
        <body>
            ${contenido}
            <script>
                window.onload = function() {
                    window.focus();
                    setTimeout(function() { window.print(); }, 200);
                };
            </script>
        </body>
        </html>
    `;

    ventana.document.open();
    ventana.document.write(html);
    ventana.document.close();
    ventana.focus();
}

async function imprimirMovimiento(referencia) {
    if (!referencia) {
        mostrarInfo('No se recibió la referencia del movimiento.');
        return;
    }

    try {
        const response = await fetch(`/api/movimientos/detalle/${encodeURIComponent(referencia)}`);
        if (!response.ok) {
            throw new Error('No se pudo cargar el detalle del movimiento.');
        }

        const movimiento = await response.json();
        const html = generarHtmlMovimientoPrintable(movimiento);
        abrirDocumentoImprimible(html, `Movimiento ${referencia}`);
    } catch (error) {
        console.error(error);
        mostrarError(error.message || 'Error preparando impresión del movimiento.');
    }
}

async function imprimirOrden(ordenIdParametro = null) {
    const ordenIdFinal = ordenIdParametro || window.ordenId || null;

    try {
        let orden;
        let detalles;

        if (ordenIdFinal) {
            const [ordenRes, detallesRes] = await Promise.all([
                fetch(`/api/ordenes-compra/${ordenIdFinal}`),
                fetch(`/api/detalle-orden-compra/orden/${ordenIdFinal}`)
            ]);

            if (!ordenRes.ok || !detallesRes.ok) {
                throw new Error('No se pudo cargar la orden o sus detalles para imprimir.');
            }

            orden = await ordenRes.json();
            detalles = await detallesRes.json();
        } else {
            const ordenDesdeUI = obtenerOrdenDesdeUI();
            if (ordenDesdeUI.productos.length === 0) {
                mostrarInfo('Agrega productos a la orden antes de imprimir.');
                return;
            }

            orden = {
                id: 'BORRADOR',
                fecha: new Date().toISOString(),
                estado: 'BORRADOR',
                almacenes: { nombre: ordenDesdeUI.almacenNombre || 'No seleccionado' },
                usuarioNombre: ordenDesdeUI.usuarioNombre || 'Usuario actual',
                total: ordenDesdeUI.total
            };
            detalles = ordenDesdeUI.productos;
        }

        const html = generarHtmlOrdenPrintable(orden, detalles);
        abrirDocumentoImprimible(html, `Orden ${orden.id || 'Pendiente'}`);
    } catch (error) {
        console.error(error);
        mostrarError(error.message || 'Error preparando impresión de la orden.');
    }
}

async function imprimirOrdenPorProveedor(ordenIdParametro = null) {
    const ordenUI = obtenerOrdenPorProveedorDesdeUI();
    if (ordenUI.productos.length === 0) {
        mostrarInfo('Agrega productos a la orden antes de imprimir por proveedor.');
        return;
    }

    const html = generarHtmlOrdenPorProveedorPrintable(ordenUI);
    abrirDocumentoImprimible(html, `Orden por proveedor ${ordenUI.referencia}`);
}

function obtenerOrdenPorProveedorDesdeUI() {
    const almacenSelect = document.getElementById('almacenSelect');
    const almacenNombre = almacenSelect?.selectedOptions?.[0]?.textContent?.trim() || 'No seleccionado';
    const filas = Array.from(document.querySelectorAll('#tablaProductos tbody tr'));

    const productos = filas.map(fila => {
        const nombre = fila.querySelector('td[data-id]')?.textContent?.trim() || '-';
        const cantidad = Number(fila.querySelector('.cantidad-item')?.value || 0);
        const precioUnitario = Number(fila.querySelector('.precio-item')?.value || 0);
        const metodoPago = fila.querySelector('.metodo-pago-item')?.value || '-';
        const proveedor = fila.dataset.proveedor?.trim() || 'Sin proveedor';
        const importe = cantidad * precioUnitario;

        return { productoNombre: nombre, cantidad, precioUnitario, metodoPago, proveedor, importe };
    });

    const grupos = agruparPorProveedor(productos);
    const total = productos.reduce((sum, item) => sum + item.importe, 0);
    const referencia = window.ordenId ? `OC-${window.ordenId}` : 'BORRADOR';

    return { almacenNombre, referencia, fecha: new Date().toISOString(), estado: 'PENDIENTE', total, productos, grupos };
}

function agruparPorProveedor(productos) {
    const ordenados = [...productos].sort((a, b) => {
        const pa = a.proveedor || 'Sin proveedor';
        const pb = b.proveedor || 'Sin proveedor';

        if (pa === 'Sin proveedor' && pb !== 'Sin proveedor') return 1;
        if (pa !== 'Sin proveedor' && pb === 'Sin proveedor') return -1;
        return pa.localeCompare(pb);
    });

    const grupos = [];
    ordenados.forEach(item => {
        const key = item.proveedor || 'Sin proveedor';
        let grupo = grupos.find(g => g.proveedor === key);
        if (!grupo) {
            grupo = { proveedor: key, items: [] };
            grupos.push(grupo);
        }
        grupo.items.push(item);
    });

    return grupos;
}

function generarHtmlOrdenPorProveedorPrintable(orden) {
    const fecha = formatearFechaHora(orden.fecha);
    const almacenNombre = escapeHtml(orden.almacenNombre || 'No seleccionado');
    const referencia = escapeHtml(orden.referencia || 'BORRADOR');
    const estado = escapeHtml(orden.estado || 'PENDIENTE');

    const gruposHtml = orden.grupos.map(grupo => {
        const filas = grupo.items.map((item, index) => `
            <tr>
                <td class="text-center">${index + 1}</td>
                <td>${escapeHtml(item.productoNombre)}</td>
                <td class="text-end">${formatearNumero(item.cantidad)}</td>
                <td class="text-end">${formatearMoneda(item.precioUnitario)}</td>
                <td class="text-end"></td>
                <td class="text-center">${escapeHtml(item.metodoPago)}</td>
                <td class="text-end">${formatearMoneda(item.importe)}</td>
            </tr>
        `).join('');

        return `
            <div class="mb-4">
                <div class="mb-2 fw-semibold">Proveedor: ${escapeHtml(grupo.proveedor)}</div>
                <div class="table-responsive">
                    <table class="table table-bordered">
                        <thead>
                            <tr>
                                <th class="text-center">#</th>
                                <th>Producto</th>
                                <th class="text-end">Cantidad</th>
                                <th class="text-end">Precio unit.</th>
                                <th class="text-center">Precio Nuevo</th>
                                <th class="text-center">Método</th>
                                <th class="text-end">Importe</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${filas}
                        </tbody>
                    </table>
                </div>
            </div>
        `;
    }).join('');

    return `
        <div class="print-card">
            <div class="d-flex justify-content-between align-items-start page-title">
                <div>
                    <h2 class="mb-1">Orden de Compra por proveedor</h2>
                    <div class="text-muted">Referencia ${referencia}</div>
                </div>
                <div class="text-end">
                    <div class="badge-print">${estado}</div>
                </div>
            </div>

            <div class="row g-3 mb-4">
                <div class="col-4">
                    <small class="text-muted">Fecha</small>
                    <div>${fecha}</div>
                </div>
                <div class="col-4">
                    <small class="text-muted">Almacén</small>
                    <div>${almacenNombre}</div>
                </div>
                <div class="col-4">
                    <small class="text-muted">Total estimado</small>
                    <div>${formatearMoneda(orden.total)}</div>
                </div>
            </div>

            ${gruposHtml}
        </div>
    `;
}

function obtenerOrdenDesdeUI() {
    const almacenSelect = document.getElementById('almacenSelect');
    const almacenNombre = almacenSelect?.selectedOptions?.[0]?.textContent?.trim() || 'No seleccionado';
    const usuarioNombre = document.getElementById('dashboardNombreUsuario')?.textContent?.trim() || 'Usuario';
    const filas = Array.from(document.querySelectorAll('#tablaProductos tbody tr'));

    const productos = filas.map(fila => {
        const nombre = fila.querySelector('td[data-id]')?.textContent?.trim() || '-';
        const cantidad = Number(fila.querySelector('.cantidad-item')?.value || 0);
        const precioUnitario = Number(fila.querySelector('.precio-item')?.value || 0);
        const metodoPago = fila.querySelector('.metodo-pago-item')?.value || '-';
        const importe = cantidad * precioUnitario;

        return { productoNombre: nombre, cantidad, precioUnitario, metodoPago, importe };
    });

    const total = productos.reduce((sum, item) => sum + item.importe, 0);

    return { almacenNombre, usuarioNombre, productos, total };
}

function generarHtmlMovimientoPrintable(m) {
    const fecha = formatearFechaHora(m.fecha);
    const tipo = escapeHtml(m.tipo || '-');
    const referencia = escapeHtml(m.referencia || '-');
    const almacenNombre = escapeHtml(m.almacenNombre || '-');
    const usuarioNombre = escapeHtml(m.usuarioNombre || '-');
    const productos = Array.isArray(m.productos) ? m.productos : [];
    const esMerma = String(m.tipo || '').toUpperCase() === 'MERMA';
    const esIngreso = String(m.tipo || '').toUpperCase() === 'INGRESO';

    const filas = productos.map((item, index) => {
        const cantidad = Number(item.cantidad || 0);
        const precio = Number(item.precioActual || 0);
        const importe = Number(item.importe || cantidad * precio);

        return `
            <tr class="TableReport">
                <td >${escapeHtml(item.productoNombre ?? '-')}</td>
                <td class="text-center">${escapeHtml(item.categoria ?? '-')}</td>
                <td class="text-center">${escapeHtml(item.unidadMedida ?? '-')}</td>
                <td class="text-end">${formatearNumero(cantidad)}</td>
                ${esMerma ? `<td>${escapeHtml(item.motivoMermaNombre ?? '-')}</td>` : ''}
                <td class="text-end">${formatearMoneda(precio)}</td>
                ${esIngreso ? `<td class="text-center">${escapeHtml(item.metodoPago ?? '-')}</td>` : ''}
                <td class="text-end">${formatearMoneda(importe)}</td>
            </tr>`;
    }).join('');

    const total = productos.reduce((sum, item) => sum + Number(item.importe || Number(item.cantidad || 0) * Number(item.precioActual || 0)), 0);

    return `
        <div class="print-card">
            <div class="d-flex justify-content-between align-items-start page-title">
                <div>
                    <h2 class="mb-1">Movimiento</h2>
                    <div class="text-muted">Referencia ${referencia}</div>
                </div>
                <div class="text-end">
                    <div class="badge-print">${tipo}</div>
                </div>
            </div>

            <div class="row g-3 mb-4">
                <div class="col-6">
                    <small class="text-muted">Fecha</small>
                    <div>${fecha}</div>
                </div>
                <div class="col-6">
                    <small class="text-muted">Almacén</small>
                    <div>${almacenNombre}</div>
                </div>
                <div class="col-6">
                    <small class="text-muted">Usuario</small>
                    <div>${usuarioNombre}</div>
                </div>
                <div class="col-6">
                    <small class="text-muted">Total de productos</small>
                    <div>${productos.length}</div>
                </div>
            </div>

            <div class="table-responsive">
                <table class="table table-bordered">
                    <thead>
                        <tr>
                            <th>Producto</th>
                            <th class="text-center">Categoría</th>
                            <th class="text-center">Unidad</th>
                            <th class="text-end">Cantidad</th>
                            ${esMerma ? '<th>Motivo</th>' : ''}
                            <th class="text-end">Precio</th>
                            ${esIngreso ? '<th class="text-center">Pago</th>' : ''}
                            <th class="text-end">Importe</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${filas || `
                            <tr>
                                <td colspan="${esIngreso ? (esMerma ? 8 : 7) : (esMerma ? 7 : 6)}" class="text-center text-muted py-4">No hay productos para imprimir.</td>
                            </tr>
                        `}
                    </tbody>
                    <tfoot>
                        <tr>
                            <th colspan="${esIngreso ? (esMerma ? 7 : 6) : (esMerma ? 6 : 5)}" class="text-end">Total</th>
                            <th class="text-end">${formatearMoneda(total)}</th>
                        </tr>
                    </tfoot>
                </table>
            </div>
        </div>
    `;
}

function generarHtmlOrdenPrintable(orden, detalles) {
    const fecha = formatearFechaHora(orden.fecha);
    const almacenNombre = escapeHtml(orden.almacenes?.nombre || orden.almacenNombre || 'No seleccionado');
    const estado = escapeHtml(orden.estado || 'PENDIENTE');
    const referencia = escapeHtml(orden.id ? `OC-${orden.id}` : 'BORRADOR');
    const usuarioNombre = escapeHtml(orden.usuarioNombre || document.getElementById('dashboardNombreUsuario')?.textContent?.trim() || 'Usuario');

    const filas = Array.isArray(detalles) ? detalles.map((item, index) => {
        const cantidad = Number(item.cantidad || 0);
        const precio = Number(item.precioUnitario || 0);
        const importe = Number(item.importe || cantidad * precio);

        return `
            <tr class="TableReport">
                <td class="text-center">${index + 1}</td>
                <td>${escapeHtml(item.productoNombre || item.producto?.nombre || '-')}</td>
                <td class="text-end">${formatearNumero(cantidad)}</td>
                <td class="text-end">${formatearMoneda(precio)}</td>
                <td></td>
                <td class="text-center">${escapeHtml(item.metodoPago || item.metodoPago || '-')}</td>
                <td class="text-end">${formatearMoneda(importe)}</td>
            </tr>`;
    }).join('') : '';

    const total = Array.isArray(detalles)
        ? detalles.reduce((sum, item) => sum + Number(item.importe || Number(item.cantidad || 0) * Number(item.precioUnitario || 0)), 0)
        : Number(orden.total || 0);

    return `
        <div class="print-card">
            <div class="d-flex justify-content-between align-items-start page-title">
                <div>
                    <h2 class="mb-1">Orden de Compra</h2>
                    <div class="text-muted">Referencia ${referencia}</div>
                </div>
                <div class="text-end">
                    <div class="badge-print">${estado}</div>
                </div>
            </div>

            <div class="row g-3 mb-4">
                <div class="col-4">
                    <small class="text-muted">Fecha</small>
                    <div>${fecha}</div>
                </div>
                <div class="col-4">
                    <small class="text-muted">Almacén</small>
                    <div>${almacenNombre}</div>
                </div>
                <div class="col-4">
                    <small class="text-muted">Usuario</small>
                    <div>${usuarioNombre}</div>
                </div>
            </div>

            <div class="table-responsive mb-3">
                <table class="table table-bordered">
                    <thead>
                        <tr>
                            <th class="text-center">#</th>
                            <th>Producto</th>
                            <th class="text-end">Cantidad</th>
                            <th class="text-end">Precio unit.</th>
                            <th class="text-end">Precio nuevo</th>
                            <th class="text-center">Método</th>
                            <th class="text-end">Importe</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${filas || `
                            <tr>
                                <td colspan="7" class="text-center text-muted py-4">No hay productos para imprimir.</td>
                            </tr>
                        `}
                    </tbody>
                </table>
            </div>

            <div class="d-flex justify-content-end">
                <div class="text-end">
                    <div class="text-muted">Total estimado</div>
                    <div class="fs-4 fw-bold">${formatearMoneda(total)}</div>
                </div>
            </div>
        </div>
    `;
}

function formatearFechaHora(valor) {
    if (!valor) return '-';
    const fecha = new Date(valor);
    return fecha.toLocaleString('es-PE', {
        day: '2-digit',
        month: '2-digit',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit'
    });
}

function formatearMoneda(valor) {
    return new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' }).format(Number(valor || 0));
}

function formatearNumero(valor) {
    return new Intl.NumberFormat('es-PE', { minimumFractionDigits: 0, maximumFractionDigits: 2 }).format(Number(valor || 0));
}

function escapeHtml(texto) {
    return String(texto || '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
