if (typeof window.__gastosProveedoresInitRun === 'undefined') {
    window.__gastosProveedoresInitRun = false;
}

async function initGastosProveedores() {
    window.__gastosProveedoresInitRun = false;
    try {
        const tbody = document.querySelector('#tablaGastosProveedores tbody');
        if (!tbody) {
            console.warn('No se encontraron elementos del reporte de proveedores');
            return;
        }

        const btnAplicar = document.getElementById('btnAplicarGastosProveedor');
        const btnExportar = document.getElementById('btnExportarGastosProveedor');
        const inputFechaDesde = document.getElementById('gastosProveedorFechaDesde');
        const inputFechaHasta = document.getElementById('gastosProveedorFechaHasta');

        if (btnAplicar) {
            btnAplicar.onclick = () => cargarGastosProveedores(0);
        }

        if (btnExportar) {
            btnExportar.onclick = exportarCSVGastosProveedores;
        }

        if (inputFechaDesde) inputFechaDesde.onchange = () => cargarGastosProveedores(0);
        if (inputFechaHasta) inputFechaHasta.onchange = () => cargarGastosProveedores(0);

        await cargarProveedoresGastos();
        await cargarAlmacenesGastosProveedores();
        await cargarGastosProveedores(0);
        window.__gastosProveedoresInitRun = true;
    } catch (error) {
        console.error('Error initGastosProveedores:', error);
        const tbody = document.querySelector('#tablaGastosProveedores tbody');
        if (tbody) {
            tbody.innerHTML = '<tr><td colspan="6" class="text-center text-danger">Error inicializando reporte</td></tr>';
        }
    }
}

async function cargarProveedoresGastos() {
    const select = document.getElementById('gastosProveedorSelect');
    if (!select) return;

    try {
        const res = await fetch('/api/proveedores', { credentials: 'include' });
        if (!res.ok) throw new Error('No se pudieron cargar proveedores');
        const data = await res.json();

        const lista = Array.isArray(data) ? data : [];
        select.innerHTML = '<option value="">Todos los proveedores</option>' + lista
            .filter(p => p.activo !== false)
            .map(p => `<option value="${p.id}">${escapeHtmlGastos(p.nombre || 'Proveedor')}</option>`)
            .join('');
    } catch (error) {
        select.innerHTML = '<option value="">No se pudieron cargar proveedores</option>';
    }
}

async function cargarAlmacenesGastosProveedores() {
    const select = document.getElementById('gastosProveedorAlmacen');
    if (!select) return;

    try {
        let res = await fetch('/api/almacenes/mis-almacenes', { credentials: 'include' });
        if (!res.ok) {
            const res2 = await fetch('/api/almacenes', { credentials: 'include' });
            if (!res2.ok) throw new Error('Sin almacenes');
            res = res2;
        }

        const data = await res.json();
        const lista = Array.isArray(data) ? data : [];
        select.innerHTML = '<option value="">Todos los almacenes</option>' + lista
            .filter(a => a.activo !== false)
            .map(a => `<option value="${a.id}">${escapeHtmlGastos(a.nombre || 'Almacén')}</option>`)
            .join('');
    } catch (error) {
        select.innerHTML = '<option value="">Sin almacenes disponibles</option>';
    }
}

function obtenerFiltrosGastosProveedores() {
    const proveedorSelect = document.getElementById('gastosProveedorSelect');
    const almacenSelect = document.getElementById('gastosProveedorAlmacen');
    const topValue = document.getElementById('gastosProveedorTop')?.value;

    return {
        fechaDesde: document.getElementById('gastosProveedorFechaDesde')?.value || '',
        fechaHasta: document.getElementById('gastosProveedorFechaHasta')?.value || '',
        proveedorId: proveedorSelect && proveedorSelect.value ? Number(proveedorSelect.value) : '',
        almacenId: almacenSelect && almacenSelect.value ? Number(almacenSelect.value) : '',
        size: (topValue && Number(topValue) > 0) ? Number(topValue) : 10
    };
}

async function cargarGastosProveedores(page = 0) {
    try {
        const filtros = obtenerFiltrosGastosProveedores();
        const params = new URLSearchParams({ page: String(page), size: String(filtros.size) });

        if (filtros.fechaDesde) params.set('fechaDesde', `${filtros.fechaDesde}T00:00:00`);
        if (filtros.fechaHasta) params.set('fechaHasta', `${filtros.fechaHasta}T23:59:59`);
        if (filtros.proveedorId) params.set('proveedorId', String(filtros.proveedorId));
        if (filtros.almacenId) params.set('almacenId', String(filtros.almacenId));

        const res = await fetch(`/api/reportes/gastos-proveedores?${params.toString()}`, { credentials: 'include' });
        if (!res.ok) throw new Error(`Error ${res.status}`);

        const data = await res.json();
        const items = Array.isArray(data) ? data : (data.content || data.items || data.result || []);

        renderTablaGastosProveedores(items);
        renderChartGastosProveedores(items);
        renderPaginacionGastosProveedores(data, page);
    } catch (error) {
        const tbody = document.querySelector('#tablaGastosProveedores tbody');
        if (tbody) tbody.innerHTML = '<tr><td colspan="6" class="text-center text-danger">Error cargando datos</td></tr>';
    }
}

function renderTablaGastosProveedores(items) {
    const tbody = document.querySelector('#tablaGastosProveedores tbody');
    if (!tbody) return;
    tbody.innerHTML = '';

    if (!items || items.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" class="text-center text-muted">No se encontraron resultados</td></tr>';
        return;
    }

    items.forEach(item => {
        const tr = document.createElement('tr');
        const vecesCompradas = Number(item.vecesCompradas ?? item.veces_compradas ?? 0);
        tr.innerHTML = `
            <td class="text-start fw-semibold">${escapeHtmlGastos(item.proveedorNombre || 'Sin proveedor')}</td>
            <td>${escapeHtmlGastos(item.almacenNombre || '-')}</td>
            <td>${vecesCompradas}</td>
            <td>${formatearMonedaGastos(item.totalGasto)}</td>
            <td>${Number(item.productosAfectados || 0)}</td>
            <td><button class="btn btn-sm btn-outline-primary" onclick="verProveedor(${item.proveedorId || 0})">Ver</button></td>
        `;
        tbody.appendChild(tr);
    });
}

function renderChartGastosProveedores(items) {
    const ctx = document.getElementById('chartGastosProveedores');
    if (!ctx || !window.Chart) return;
    if (window._chartGastosProveedores) window._chartGastosProveedores.destroy();

    const labels = items.map(i => i.proveedorNombre || 'Sin proveedor');
    const valores = items.map(i => Number(i.totalGasto || 0));

    window._chartGastosProveedores = new Chart(ctx, {
        type: 'bar',
        data: { labels, datasets: [{ data: valores, backgroundColor: '#10b981' }] },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false } }
        }
    });
}

function renderPaginacionGastosProveedores(data, currentPage) {
    const cont = document.getElementById('paginacionGastosProveedores');
    if (!cont) return;

    const totalPages = Math.max(1, Number(data.totalPages !== undefined ? data.totalPages : 1));
    const totalElements = Number(data.totalElements !== undefined ? data.totalElements : 0);
    const hasContent = Array.isArray(data) ? data.length > 0 : (data.content && data.content.length > 0);

    if (totalPages === 0 || !hasContent) {
        cont.innerHTML = '<div class="mt-3 text-muted small">No hay datos que mostrar</div>';
        return;
    }

    const paginas = [];
    for (let i = 0; i < totalPages; i++) {
        const btnClass = i === currentPage ? 'btn-primary' : 'btn-outline-secondary';
        paginas.push(`<button class="btn btn-sm ${btnClass}" onclick="cargarGastosProveedores(${i})">${i + 1}</button>`);
    }

    cont.innerHTML = `
        <div class="d-flex justify-content-between align-items-center mt-3">
            <div class="small text-muted">Página ${currentPage + 1} de ${totalPages} ${totalElements > 0 ? `| Total: ${totalElements}` : ''}</div>
            <div class="d-flex gap-2">${paginas.join('')}</div>
        </div>
    `;
}

function verProveedor(id) {
    if (!id) return;
    cargar({ preventDefault() {} }, `/proveedores?proveedor=${id}`);
}

function exportarCSVGastosProveedores() {
    const rows = [];
    document.querySelectorAll('#tablaGastosProveedores thead tr th').forEach(th => rows.push(th.textContent.trim()));
    const data = [rows];
    document.querySelectorAll('#tablaGastosProveedores tbody tr').forEach(tr => {
        data.push([...tr.children].map(td => td.textContent.trim()));
    });
    const csv = data.map(r => r.map(c => `"${String(c).replace(/"/g, '""')}"`).join(',')).join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `gastos-proveedores-${new Date().toISOString().slice(0,10)}.csv`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
}

function formatearMonedaGastos(valor) {
    return new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' }).format(Number(valor || 0));
}

function escapeHtmlGastos(texto) {
    return String(texto || '').replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;').replaceAll('"', '&quot;').replaceAll("'", '&#039;');
}

window.initGastosProveedores = initGastosProveedores;
