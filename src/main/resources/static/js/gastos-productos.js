if (typeof almacenesGastosGlobal === 'undefined') {
    window.almacenesGastosGlobal = globalThis.almacenesGastosGlobal || [];
    window.productosGlobal = globalThis.productosGlobal || [];
}
if (typeof __gastosProductosInitRun === 'undefined') {
    window.__gastosProductosInitRun = false;
    window.__gastosProductosAlmacenesObserver = null;
}

const MAX_RESULTADOS_GASTOS = 8;

async function initGastosProductos() {
    if (__gastosProductosInitRun) return;

    try {
        const selectAlmacen = document.getElementById('gastosAlmacen');
        const tbody = document.querySelector('#tablaGastosProductos tbody');

        if (!selectAlmacen || !tbody) {
            console.warn('No se encontraron elementos del reporte');
            return;
        }

        __gastosProductosInitRun = true;

        const btnAplicar = document.getElementById('btnAplicarGastos');
        const btnExportar = document.getElementById('btnExportarGastos');
        const inputProducto = document.getElementById('gastosProductoNombre');
        const inputFechaDesde = document.getElementById('gastosFechaDesde');
        const inputFechaHasta = document.getElementById('gastosFechaHasta');

        if (btnAplicar) {
    btnAplicar.onclick = () => cargarGastos(0);
}

if (btnExportar) {
    btnExportar.onclick = exportarCSVGastos;
}

        selectAlmacen.addEventListener('change', async () => {
            try {
                await cargarProductosPorAlmacenGastos();
            } finally {
                cargarGastos(0);
            }
        });

        if (inputProducto) {
            configurarBuscadorGastos();
        }

        inputFechaDesde.onchange = () => cargarGastos(0);
        inputFechaHasta.onchange = () => cargarGastos(0);

        await cargarAlmacenesGastos();
        await cargarProductosPorAlmacenGastos();
        await cargarGastos(0);

    } catch (e) {
        console.error('Error initGastosProductos:', e);

        const tbody = document.querySelector('#tablaGastosProductos tbody');

        if (tbody) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="6" class="text-center text-danger">
                        Error inicializando reporte
                    </td>
                </tr>
            `;
        }
    }
}

async function cargarAlmacenesGastos() {
    const select = document.getElementById('gastosAlmacen');
    if (!select) return;

    try {
        let res = await fetch('/api/almacenes/mis-almacenes', { credentials: 'include' });

        if (!res.ok) {
            // fallback público/alternativo
            const res2 = await fetch('/api/almacenes', { credentials: 'include' });
            if (!res2.ok) {
                select.innerHTML = '<option value="">No se pudieron cargar almacenes</option>';
                return;
            }
            res = res2;
        }

        almacenesGastosGlobal = await res.json();

        const currentValue = select.value;

        const opciones = Array.isArray(almacenesGastosGlobal) ? almacenesGastosGlobal : [];
        select.innerHTML = '<option value="">Todos los almacenes</option>' + opciones.map(a => `
            <option value="${a.id}">${escapeHtml(a.nombre)}</option>
        `).join('');

        if (opciones.length === 0) {
            select.innerHTML = '<option value="">Sin almacenes disponibles</option>';
        }

        if (currentValue) {
            const existe = [...select.options].some(o => String(o.value) === String(currentValue));
            select.value = existe ? currentValue : '';
        }

        select.dispatchEvent(new Event('change'));

        const countReal = [...select.querySelectorAll('option')].filter(o => String(o.value) !== '').length;

        if (opciones.length > 0) {
            if (!__gastosProductosAlmacenesObserver) {
                __gastosProductosAlmacenesObserver = new MutationObserver(() => {
                    try {
                        const sel = document.getElementById('gastosAlmacen');
                        if (!sel) return;

                        const realOpts = [...sel.querySelectorAll('option')].filter(o => String(o.value) !== '');
                        if (realOpts.length === 0) {
                            sel.innerHTML = '<option value="">Todos los almacenes</option>' + opciones.map(a => `
                                <option value="${a.id}">${escapeHtml(a.nombre)}</option>
                            `).join('');
                        }
                    } catch (e) {
                        // ignore
                    }
                });

                __gastosProductosAlmacenesObserver.observe(select, { childList: true });
            }
        }

        if (countReal === 0 && opciones.length > 0) {
            requestAnimationFrame(() => {
                select.innerHTML = '<option value="">Todos los almacenes</option>' + opciones.map(a => `
                    <option value="${a.id}">${escapeHtml(a.nombre)}</option>
                `).join('');
            });
        }
    } catch (error) {
        select.innerHTML = '<option value="">Sin almacenes disponibles</option>';
    }
}

async function cargarProductosPorAlmacenGastos() {
    productosGlobal = [];

    const almacenId = document.getElementById('gastosAlmacen')?.value;
    if (!almacenId) return;

    try {
        const res = await fetch(`/api/stock/almacen/${almacenId}`, { credentials: 'include' });
        if (!res.ok) throw new Error('No se pudieron cargar los productos del almacén.');

        const data = await res.json();

        productosGlobal = (Array.isArray(data) ? data : [])
            .filter(s => s.producto && s.producto.activo !== false)
            .map(s => ({
                ...s.producto,
                categoria: s.producto.categoria || s.categoria || null,
                stockActual: Number(s.cantidad || 0)
            }));
    } catch (error) {
        productosGlobal = [];
    }
}

function configurarBuscadorGastos() {
    const input = document.getElementById('gastosProductoNombre');
    const resultadosDiv = document.getElementById('resultadosGastosProducto');
    if (!input || !resultadosDiv) return;

    let lastFiltrados = [];

    input.addEventListener('input', async function () {
        const almacenId = document.getElementById('gastosAlmacen')?.value;

        if (!almacenId) {
            resultadosDiv.style.display = 'block';
            resultadosDiv.innerHTML = `
                <div class="list-group-item text-muted small">
                    Selecciona un almacén para buscar productos.
                </div>
            `;
            lastFiltrados = [];
            return;
        }

        if (!productosGlobal || productosGlobal.length === 0) {
            await cargarProductosPorAlmacenGastos();
        }

        const texto = this.value.toLowerCase().trim();
        resultadosDiv.innerHTML = '';

        if (!texto) {
            resultadosDiv.style.display = 'none';
            lastFiltrados = [];
            return;
        }

        const filtrados = (productosGlobal || [])
            .filter(p => String(p.nombre || '').toLowerCase().includes(texto))
            .slice(0, MAX_RESULTADOS_GASTOS);

        lastFiltrados = filtrados;

        if (filtrados.length === 0) {
            resultadosDiv.style.display = 'block';
            resultadosDiv.innerHTML = `
                <div class="list-group-item text-muted small">
                    No se encontraron productos.
                </div>
            `;
            return;
        }

        resultadosDiv.style.display = 'block';

        resultadosDiv.innerHTML = '';
        filtrados.forEach(p => {
            const item = document.createElement('button');
            item.type = 'button';
            item.className = 'list-group-item list-group-item-action text-start';

            item.innerHTML = `
                <div class="fw-medium">${escapeHtml(p.nombre)}</div>
                <small class="text-muted d-block">${escapeHtml(p.categoria?.nombre || '')}</small>
            `;

            item.onclick = () => {
                input.value = p.nombre;
                resultadosDiv.innerHTML = '';
                resultadosDiv.style.display = 'none';
                cargarGastos(0);
            };

            resultadosDiv.appendChild(item);
        });
    });

    input.addEventListener('keydown', function (e) {
        if (e.key === 'Escape') {
            resultadosDiv.innerHTML = '';
            resultadosDiv.style.display = 'none';
            return;
        }

        if (e.key === 'Enter') {
            e.preventDefault();

            if (lastFiltrados.length === 1) {
                input.value = lastFiltrados[0].nombre;
            }

            resultadosDiv.innerHTML = '';
            resultadosDiv.style.display = 'none';
            cargarGastos(0);
        }
    });

    document.addEventListener('click', function (e) {
        if (!resultadosDiv.contains(e.target) && e.target !== input) {
            resultadosDiv.innerHTML = '';
            resultadosDiv.style.display = 'none';
        }
    });
}

function obtenerFiltrosGastos() {
    return {
        fechaDesde: document.getElementById('gastosFechaDesde')?.value || '',
        fechaHasta: document.getElementById('gastosFechaHasta')?.value || '',
        productoNombre: document.getElementById('gastosProductoNombre')?.value || '',
        almacenId: document.getElementById('gastosAlmacen')?.value || '',
        size: Number(document.getElementById('gastosTop')?.value || 10)
    };
}

async function cargarGastos(page = 0) {
    try {
        const filtros = obtenerFiltrosGastos();
        const params = new URLSearchParams({ 
            page: String(page), 
            size: String(filtros.size) 
        });
        
        if (filtros.fechaDesde) params.set('fechaDesde', `${filtros.fechaDesde}T00:00:00`);
        if (filtros.fechaHasta) params.set('fechaHasta', `${filtros.fechaHasta}T23:59:59`);
        if (filtros.productoNombre) params.set('productoNombre', filtros.productoNombre);
        if (filtros.almacenId) params.set('almacenId', filtros.almacenId);

        const res = await fetch(`/api/reportes/gastos-productos?${params.toString()}`, { 
            credentials: 'include' 
        });
        
        if (!res.ok) {
            throw new Error(`Error ${res.status}: No se pudo cargar el reporte.`);
        }

        const data = await res.json();

        let items = [];
        if (Array.isArray(data)) items = data;
        else if (Array.isArray(data.content)) items = data.content;
        else if (Array.isArray(data.items)) items = data.items;
        else if (Array.isArray(data.result)) items = data.result;
        else items = [];

        renderTablaGastos(items);

        renderChartGastos(items);
        renderPaginacionGastos(data, page);
    } catch (error) {
        const tbody = document.querySelector('#tablaGastosProductos tbody');
        if (tbody) tbody.innerHTML = '<tr><td colspan="6" class="text-center text-danger">Error cargando datos</td></tr>';
    }
}

function renderTablaGastos(items) {
    const tbody = document.querySelector('#tablaGastosProductos tbody');

    if (!tbody) return;

    tbody.innerHTML = '';

    if (!items || items.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="6" class="text-center text-muted">
                    No se encontraron resultados
                </td>
            </tr>
        `;
        return;
    }

    items.forEach(item => {
        const tr = document.createElement('tr');

        tr.innerHTML = `
            <td class="text-start fw-semibold">${escapeHtml(item.productoNombre)}</td>
            <td>${escapeHtml(item.almacenNombre || '-')}</td>
            <td>${item.totalCantidad || 0}</td>
            <td>${formatearMoneda(item.precioActual)}</td>
            <td>${formatearMoneda(item.totalGasto)}</td>
            <td>
                <button class="btn btn-sm btn-outline-primary"
                        onclick="verProducto(${item.productoId})">
                    Ver
                </button>
            </td>
        `;

        tbody.appendChild(tr);
    });
}
function renderChartGastos(items) {
    const ctx = document.getElementById('chartGastosProductos');
    if (!ctx) return;

    // Si Chart.js no está cargado, no rompemos el reporte
    if (!window.Chart) return;

    if (window._chartGastos) window._chartGastos.destroy();

    const labels = items.map(i => `${i.productoNombre} (${i.almacenNombre || 'Sin almacén'})`);
    const valores = items.map(i => Number(i.totalGasto || 0));

    window._chartGastos = new Chart(ctx, {
        type: 'bar',
        data: {
            labels,
            datasets: [{ data: valores, backgroundColor: '#2563eb' }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false } }
        }
    });
}

function renderPaginacionGastos(data, currentPage) {
    const cont = document.getElementById('paginacionGastos');
    if (!cont) return;
    
    const totalPages = Math.max(1, Number(data.totalPages !== undefined ? data.totalPages : 1));
    const totalElements = Number(data.totalElements !== undefined ? data.totalElements : 0);
    const pageSize = Number(data.size || 10);
    const hasContent = Array.isArray(data) ? data.length > 0 : (data.content && data.content.length > 0);

    if (totalPages === 0 || !hasContent) {
        cont.innerHTML = `<div class="mt-3 text-muted small">No hay datos que mostrar</div>`;
        return;
    }

    const paginas = [];
    for (let i = 0; i < totalPages; i++) {
        const btnClass = i === currentPage ? 'btn-primary' : 'btn-outline-secondary';
        paginas.push(`<button class="btn btn-sm ${btnClass}" onclick="cargarGastos(${i})">${i+1}</button>`);
    }

    cont.innerHTML = `
        <div class="d-flex justify-content-between align-items-center mt-3">
            <div class="small text-muted">
                Página ${currentPage+1} de ${totalPages} 
                ${totalElements > 0 ? `| Total: ${totalElements} registros` : ''}
            </div>
            <div class="d-flex gap-2">${paginas.join('')}</div>
        </div>
    `;
}

function verProducto(id) {
    if (!id) return;
    cargar({preventDefault(){ }}, `/productos/${id}`);
}

function exportarCSVGastos() {
    // Simple CSV export of current table
    const rows = [];
    document.querySelectorAll('#tablaGastosProductos thead tr th').forEach(th => rows.push(th.textContent.trim()));
    const data = [rows];
    document.querySelectorAll('#tablaGastosProductos tbody tr').forEach(tr => {
        const cols = [...tr.children].map(td => td.textContent.trim());
        data.push(cols);
    });

    const csv = data.map(r => r.map(c => `"${String(c).replace(/"/g,'""')}"`).join(',')).join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `gastos-productos-${new Date().toISOString().slice(0,10)}.csv`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
}

function formatearMoneda(valor) {
    return new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' }).format(Number(valor || 0));
}

function escapeHtml(texto) {
    return String(texto || '').replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;').replaceAll("'","&#039;");
}



window.initGastosProductos = initGastosProductos;



