let filtrosMovimientos = {
    tipo: 'TODOS',
    fechaDesde: '',
    fechaHasta: '',
    page: 0,
    size: 10
};

async function initMovimientos() {
    configurarFiltrosMovimientos();
    await cargarMovimientos(0);
}

function configurarFiltrosMovimientos() {
    const tipo = document.getElementById('tipoMovimientoFiltro');
    const desde = document.getElementById('fechaDesdeFiltro');
    const hasta = document.getElementById('fechaHastaFiltro');
    const btnAplicar = document.getElementById('btnAplicarFiltroMovimientos');

    if (tipo) tipo.value = filtrosMovimientos.tipo;
    if (desde) desde.value = filtrosMovimientos.fechaDesde;
    if (hasta) hasta.value = filtrosMovimientos.fechaHasta;

    document.querySelectorAll('[data-rango-movimientos]').forEach(btn => {
        btn.addEventListener('click', () => {
            const rango = btn.dataset.rangoMovimientos;
            const hoy = new Date();

            if (rango === 'semana') {
                const inicio = new Date();
                inicio.setDate(hoy.getDate() - 6);
                desde.value = inicio.toISOString().slice(0, 10);
                hasta.value = hoy.toISOString().slice(0, 10);
            } else if (rango === 'mes') {
                const inicio = new Date();
                inicio.setMonth(hoy.getMonth() - 1);
                desde.value = inicio.toISOString().slice(0, 10);
                hasta.value = hoy.toISOString().slice(0, 10);
            } else {
                desde.value = '';
                hasta.value = '';
            }

            filtrosMovimientos.fechaDesde = desde.value;
            filtrosMovimientos.fechaHasta = hasta.value;
            filtrosMovimientos.page = 0;
            cargarMovimientos(0);
        });
    });

    if (btnAplicar) {
        btnAplicar.addEventListener('click', () => {
            filtrosMovimientos.tipo = tipo?.value || 'TODOS';
            filtrosMovimientos.fechaDesde = desde?.value || '';
            filtrosMovimientos.fechaHasta = hasta?.value || '';
            filtrosMovimientos.page = 0;
            cargarMovimientos(0);
        });
    }
}

async function cargarMovimientos(page = 0) {
    filtrosMovimientos.page = page;

    const params = new URLSearchParams({
        page: String(filtrosMovimientos.page),
        size: String(filtrosMovimientos.size)
    });

    if (filtrosMovimientos.tipo && filtrosMovimientos.tipo !== 'TODOS') {
        params.set('tipo', filtrosMovimientos.tipo);
    }

    if (filtrosMovimientos.fechaDesde) {
        params.set('fechaDesde', `${filtrosMovimientos.fechaDesde}T00:00:00`);
    }

    if (filtrosMovimientos.fechaHasta) {
        params.set('fechaHasta', `${filtrosMovimientos.fechaHasta}T23:59:59`);
    }

    const res = await fetch(`/api/movimientos/resumen?${params.toString()}`);
    if (!res.ok) throw new Error('No se pudieron cargar los movimientos');

    const data = await res.json();
    const items = Array.isArray(data) ? data : (data.content || []);

    let tbody = document.querySelector("#tablaMovimientos tbody");
    if (!tbody) return;

    tbody.innerHTML = "";

    items.forEach((m, index) => {
        let fechaObj = new Date(m.fecha);

        let fecha = fechaObj.toLocaleDateString('es-PE', {
            day: '2-digit',
            month: 'short',
            year: 'numeric'
        });

        let hora = fechaObj.toLocaleTimeString('es-PE', {
            hour: '2-digit',
            minute: '2-digit'
        });

        let badgeClass = "bg-secondary";
        if (m.tipo === "INGRESO") badgeClass = "bg-success";
        if (m.tipo === "SALIDA") badgeClass = "bg-warning text-dark";
        if (m.tipo === "MERMA") badgeClass = "bg-danger";

        let importeSeguro = Number(m.importeTotal || 0);
        let importeFormateado = new Intl.NumberFormat('es-PE', {
            style: 'currency',
            currency: 'PEN'
        }).format(importeSeguro);

        let row = document.createElement("tr");
        row.classList.add("fade-in-row");
        row.style.animationDelay = `${index * 0.05}s`;

        row.innerHTML = `
            <td>
                <span class="badge ${badgeClass} px-3 py-2">
                    ${m.tipo || '-'}
                </span>
            </td>

            <td>
                <div class="fw-semibold">${fecha}</div>
                <small class="text-muted">${hora}</small>
            </td>

            <td>
                <span class="fw-semibold">${m.totalItems || 0}</span>
                <small class="text-muted"> productos</small>
            </td>
                
            <td class="col-importe">
                ${importeFormateado}
            </td>
          
            <td>${m.usuarioNombre || '-'}</td>

            <td>
                <div class="d-flex justify-content-center gap-2">
                    <button 
                        class="btn btn-sm btn-outline-primary"
                        onclick="verMovimiento('${m.referencia}')"
                    >
                        <i class="bi bi-eye"></i> Ver
                    </button>
                    <button 
                        class="btn btn-sm btn-outline-secondary"
                        onclick="imprimirMovimiento('${m.referencia}')"
                    >
                        <i class="bi bi-printer"></i>
                    </button>
                </div>
            </td>
        `;

        tbody.appendChild(row);
    });

    renderizarPaginacionMovimientos(data, page);
}

function renderizarPaginacionMovimientos(data, currentPage) {
    const contenedor = document.getElementById('paginacionMovimientos');
    if (!contenedor) return;

    // 1. Identificar correctamente cuántas filas (movimientos) llegaron en esta página
    const filasEnPagina = Array.isArray(data) ? data.length : (data.content?.length || 0);

    const totalElements = data.totalElements != null ? data.totalElements : filasEnPagina;
    const totalPages = Math.max(1, Number(data.totalPages || 1));

    // 2. Calcular el rango exacto de las filas (Ej: "Mostrando filas del 1 al 10")
    const inicio = filasEnPagina > 0 ? (currentPage * (filtrosMovimientos.size || 10)) + 1 : 0;
    const fin = inicio > 0 ? inicio + filasEnPagina - 1 : 0;

    const pageLabel = totalElements > 0
        ? `Mostrando filas del ${inicio} al ${fin} de un total de ${totalElements} movimientos`
        : 'No hay movimientos registrados';

    const paginas = [];
    for (let i = 0; i < totalPages; i++) {
        paginas.push(`
            <button class="btn btn-sm ${i === currentPage ? 'btn-primary' : 'btn-outline-secondary'}"
                    onclick="cargarMovimientos(${i})">
                ${i + 1}
            </button>`);
    }

    contenedor.innerHTML = `
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
            <div class="text-muted small fw-semibold">${pageLabel}</div>
            <div class="d-flex flex-wrap gap-2">
                <button class="btn btn-sm btn-outline-secondary" 
                        ${currentPage === 0 ? 'disabled' : ''} 
                        onclick="cargarMovimientos(${Math.max(0, currentPage - 1)})">
                    Anterior
                </button>
                ${paginas.join('')}
                <button class="btn btn-sm btn-outline-secondary" 
                        ${currentPage >= totalPages - 1 ? 'disabled' : ''} 
                        onclick="cargarMovimientos(${Math.min(totalPages - 1, currentPage + 1)})">
                    Siguiente
                </button>
            </div>
        </div>`;
}
function verMovimiento(referencia) {
    window.location.href = `/movimientos/detalle?ref=${encodeURIComponent(referencia)}`;
}