/* =====================================================================
 *  Centro de Reportes
 *  ---------------------------------------------------------------------
 *  Cada reporte declara aqui sus columnas, sus indicadores y su grafico;
 *  los datos siempre llegan paginados desde un procedimiento almacenado
 *  (/api/reportes/centro/{tipo}/datos).
 * ===================================================================== */

let paginadorReporte = null;
let chartReporte = null;
let catalogoReportes = [];
let reporteActivo = 'inventario';

const filtrosReporte = {
    desde: '',
    hasta: '',
    almacenId: '',
    busqueda: ''
};

const soles = (valor) => `S/ ${Number(valor || 0).toLocaleString('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
const numero = (valor) => Number(valor || 0).toLocaleString('es-PE', { maximumFractionDigits: 2 });

/* ---------------------------------------------------------------------
 * Definicion de cada reporte
 * ------------------------------------------------------------------- */
const DEFINICION_REPORTES = {

    inventario: {
        tituloGrafico: 'Top 10 productos por valor en inventario',
        columnas: [
            { titulo: 'Producto',   campo: 'productoNombre', ancho: '', alineacion: 'text-start', principal: true },
            { titulo: 'Categoría',  campo: 'categoriaNombre', ancho: '150px' },
            { titulo: 'Almacén',    campo: 'almacenNombre', ancho: '180px' },
            { titulo: 'Unidad',     campo: 'unidadMedida', ancho: '90px' },
            { titulo: 'Cantidad',   campo: 'cantidad', ancho: '110px', formato: numero },
            { titulo: 'Precio',     campo: 'precioActual', ancho: '110px', formato: soles },
            { titulo: 'Valor total', campo: 'valorTotal', ancho: '140px', formato: soles, destacado: true },
            { titulo: 'Situación',  campo: 'situacion', ancho: '130px', formato: badgeSituacion }
        ],
        kpis: (r) => [
            { icono: 'bi-boxes', color: 'azul', valor: numero(r.totalItems), etiqueta: 'Items en inventario' },
            { icono: 'bi-cash-stack', color: 'verde', valor: soles(r.valorInventario), etiqueta: 'Valor del inventario' },
            { icono: 'bi-exclamation-triangle', color: 'ambar', valor: numero(r.itemsCriticos), etiqueta: 'En stock crítico' },
            { icono: 'bi-x-octagon', color: 'rojo', valor: numero(r.itemsSinStock), etiqueta: 'Sin stock' }
        ],
        grafico: { etiqueta: 'productoNombre', valor: 'valorTotal', tipo: 'bar', prefijo: 'S/ ' }
    },

    movimientos: {
        tituloGrafico: 'Movimientos valorizados',
        columnas: [
            { titulo: 'Fecha',     campo: 'fecha', ancho: '160px', formato: fechaHora },
            { titulo: 'Tipo',      campo: 'tipo', ancho: '130px', formato: badgeTipoMovimiento },
            { titulo: 'Producto',  campo: 'productoNombre', ancho: '', alineacion: 'text-start', principal: true },
            { titulo: 'Almacén',   campo: 'almacenNombre', ancho: '170px' },
            { titulo: 'Destino',   campo: 'almacenDestinoNombre', ancho: '160px', formato: (v) => v || '-' },
            { titulo: 'Cantidad',  campo: 'cantidad', ancho: '105px', formato: numero },
            { titulo: 'Valorizado', campo: 'valorizado', ancho: '130px', formato: soles, destacado: true },
            { titulo: 'Usuario',   campo: 'usuarioNombre', ancho: '160px', formato: (v) => (v || '').trim() || '-' }
        ],
        kpis: (r) => [
            { icono: 'bi-arrow-left-right', color: 'azul', valor: numero(r.totalMovimientos), etiqueta: 'Movimientos' },
            { icono: 'bi-box-arrow-in-down', color: 'verde', valor: numero(r.totalIngresos), etiqueta: 'Ingresos' },
            { icono: 'bi-box-arrow-up', color: 'ambar', valor: numero(r.totalSalidas), etiqueta: 'Salidas' },
            { icono: 'bi-cash-stack', color: 'vino', valor: soles(r.valorizadoTotal), etiqueta: 'Valorizado total' }
        ],
        grafico: { etiqueta: 'productoNombre', valor: 'valorizado', tipo: 'bar', prefijo: 'S/ ' }
    },

    gastos: {
        tituloGrafico: 'Top productos por gasto',
        columnas: [
            { titulo: 'Producto',        campo: 'productoNombre', ancho: '', alineacion: 'text-start', principal: true },
            { titulo: 'Almacén',         campo: 'almacenNombre', ancho: '200px' },
            { titulo: 'Cantidad salida', campo: 'cantidadSalida', ancho: '150px', formato: numero },
            { titulo: 'Precio actual',   campo: 'precioActual', ancho: '140px', formato: soles },
            { titulo: 'Gasto total',     campo: 'gastoTotal', ancho: '150px', formato: soles, destacado: true }
        ],
        kpis: (r) => [
            { icono: 'bi-cash-coin', color: 'vino', valor: soles(r.gastoTotal), etiqueta: 'Gasto total' },
            { icono: 'bi-box-seam', color: 'azul', valor: numero(r.productosDistintos), etiqueta: 'Productos distintos' },
            { icono: 'bi-rulers', color: 'gris', valor: numero(r.unidadesTotales), etiqueta: 'Unidades consumidas' },
            { icono: 'bi-list-check', color: 'ambar', valor: numero(r.salidasRegistradas), etiqueta: 'Salidas registradas' }
        ],
        grafico: { etiqueta: 'productoNombre', valor: 'gastoTotal', tipo: 'bar', prefijo: 'S/ ' }
    },

    mermas: {
        tituloGrafico: 'Pérdida por producto',
        columnas: [
            { titulo: 'Producto',    campo: 'productoNombre', ancho: '', alineacion: 'text-start', principal: true },
            { titulo: 'Almacén',     campo: 'almacenNombre', ancho: '200px' },
            { titulo: 'Unidad',      campo: 'unidadMedida', ancho: '100px' },
            { titulo: 'Cantidad',    campo: 'cantidadPerdida', ancho: '130px', formato: numero },
            { titulo: 'Precio',      campo: 'precioActual', ancho: '120px', formato: soles },
            { titulo: 'Pérdida',     campo: 'perdidaTotal', ancho: '140px', formato: soles, destacado: true },
            { titulo: 'Ocurrencias', campo: 'ocurrencias', ancho: '130px', formato: numero }
        ],
        kpis: (r) => [
            { icono: 'bi-trash3', color: 'rojo', valor: numero(r.totalMermas), etiqueta: 'Mermas registradas' },
            { icono: 'bi-cash-stack', color: 'vino', valor: soles(r.valorizadoTotal), etiqueta: 'Pérdida valorizada' },
            { icono: 'bi-arrow-left-right', color: 'gris', valor: numero(r.totalMovimientos), etiqueta: 'Movimientos del filtro' },
            { icono: 'bi-box-arrow-up', color: 'ambar', valor: numero(r.totalSalidas), etiqueta: 'Salidas del periodo' }
        ],
        grafico: { etiqueta: 'productoNombre', valor: 'perdidaTotal', tipo: 'bar', prefijo: 'S/ ' }
    },

    ventas: {
        tituloGrafico: 'Ventas del periodo',
        columnas: [
            { titulo: 'ID',      campo: 'id', ancho: '80px', formato: (v) => `#${v}` },
            { titulo: 'Platillo', campo: 'nombre', ancho: '', alineacion: 'text-start', principal: true },
            { titulo: 'Detalle', campo: 'detalle', ancho: '', alineacion: 'text-start', formato: (v) => v || 'Sin nota' },
            { titulo: 'Mesa',    campo: 'numeroMesa', ancho: '110px', formato: (v) => `Mesa ${v}` },
            { titulo: 'Precio',  campo: 'precio', ancho: '130px', formato: soles, destacado: true },
            { titulo: 'Fecha',   campo: 'fecha', ancho: '180px', formato: fechaHora }
        ],
        kpis: (r) => [
            { icono: 'bi-cash-stack', color: 'verde', valor: soles(r.totalVendido), etiqueta: 'Total vendido' },
            { icono: 'bi-receipt', color: 'azul', valor: numero(r.totalItems), etiqueta: 'Platillos vendidos' },
            { icono: 'bi-graph-up-arrow', color: 'ambar', valor: soles(r.ticketPromedio), etiqueta: 'Ticket promedio' },
            { icono: 'bi-table', color: 'vino', valor: numero(r.mesasAtendidas), etiqueta: 'Mesas atendidas' }
        ],
        grafico: { etiqueta: 'nombre', valor: 'precio', tipo: 'bar', prefijo: 'S/ ' }
    },

    pagos: {
        tituloGrafico: 'Cobrado por día y método',
        columnas: [
            { titulo: 'Día',         campo: 'dia', ancho: '160px', formato: fechaDia },
            { titulo: 'Método',      campo: 'metodo', ancho: '', formato: badgeMetodoPago },
            { titulo: 'Operaciones', campo: 'operaciones', ancho: '150px', formato: numero },
            { titulo: 'Monto',       campo: 'monto', ancho: '170px', formato: soles, destacado: true }
        ],
        kpis: (r) => [
            { icono: 'bi-cash-stack', color: 'verde', valor: soles(r.totalCobrado), etiqueta: 'Total cobrado' },
            { icono: 'bi-receipt', color: 'azul', valor: numero(r.cuentas), etiqueta: 'Cuentas cobradas' },
            { icono: 'bi-wallet2', color: 'ambar', valor: soles(r.efectivo), etiqueta: 'En efectivo' },
            { icono: 'bi-credit-card', color: 'vino', valor: soles(r.digital), etiqueta: 'Tarjeta y digital' }
        ],
        grafico: { etiqueta: 'metodo', valor: 'monto', tipo: 'bar', prefijo: 'S/ ' }
    },

    rentabilidad: {
        tituloGrafico: 'Margen por platillo',
        columnas: [
            { titulo: 'Platillo',       campo: 'cartaNombre', ancho: '', alineacion: 'text-start', principal: true },
            { titulo: 'Receta',         campo: 'tieneReceta', ancho: '120px', formato: badgeReceta },
            { titulo: 'Precio venta',   campo: 'precioVenta', ancho: '140px', formato: soles },
            { titulo: 'Costo porción',  campo: 'costoPorcion', ancho: '140px', formato: soles },
            { titulo: 'Margen',         campo: 'margen', ancho: '140px', formato: soles, destacado: true },
            { titulo: 'Margen %',       campo: 'margenPorcentaje', ancho: '120px', formato: (v) => `${numero(v)} %` }
        ],
        kpis: (r) => [
            { icono: 'bi-journal-text', color: 'azul', valor: numero(r.platillos), etiqueta: 'Platillos en carta' },
            { icono: 'bi-check2-circle', color: 'verde', valor: numero(r.conReceta), etiqueta: 'Con receta' },
            { icono: 'bi-exclamation-triangle', color: 'ambar', valor: numero(r.sinReceta), etiqueta: 'Sin receta (sin costo)' },
            { icono: 'bi-percent', color: 'vino', valor: `${numero(r.margenPromedio)} %`, etiqueta: 'Margen promedio' }
        ],
        grafico: { etiqueta: 'cartaNombre', valor: 'margen', tipo: 'bar', prefijo: 'S/ ' }
    }
};

/* ---------------------------------------------------------------------
 * Arranque
 * ------------------------------------------------------------------- */
async function initCentroReportes() {
    if (!document.getElementById('tablaReporte')) return;

    await Promise.all([cargarCatalogoReportes(), cargarAlmacenesReporte()]);
    initEventosReporte();
    seleccionarReporte(reporteActivo);
}

async function cargarCatalogoReportes() {
    try {
        const res = await fetch('/api/reportes/centro/catalogo');
        catalogoReportes = res.ok ? await res.json() : [];
    } catch (error) {
        catalogoReportes = [];
    }

    const contenedor = document.getElementById('selectorReportes');
    if (!contenedor) return;

    contenedor.innerHTML = catalogoReportes.map(r => `
        <button type="button" class="reporte-tarjeta" data-reporte="${r.id}" onclick="seleccionarReporte('${r.id}')">
            <div class="reporte-tarjeta-icono"><i class="bi ${r.icono}"></i></div>
            <div class="reporte-tarjeta-texto">
                <span class="reporte-tarjeta-nombre">${r.nombre}</span>
                <span class="reporte-tarjeta-desc">${r.descripcion}</span>
            </div>
        </button>
    `).join('');
}

async function cargarAlmacenesReporte() {
    try {
        const res = await fetch('/api/almacenes');
        if (!res.ok) return;

        const almacenes = await res.json();
        const select = document.getElementById('reporteAlmacen');
        if (!select) return;

        select.innerHTML = '<option value="">Todos los almacenes</option>';
        almacenes
            .filter(a => a.activo !== false)
            .forEach(a => { select.innerHTML += `<option value="${a.id}">${escaparReporte(a.nombre)}</option>`; });
    } catch (error) {
        console.error('No se pudieron cargar los almacenes:', error);
    }
}

function initEventosReporte() {
    document.getElementById('reporteBuscador')?.addEventListener('input', buscarReporteEnServidor);

    document.querySelectorAll('.rango-reporte').forEach(boton => {
        boton.addEventListener('click', () => aplicarRangoReporte(boton.dataset.rango));
    });

    ['reporteDesde', 'reporteHasta', 'reporteAlmacen'].forEach(id => {
        document.getElementById(id)?.addEventListener('change', aplicarFiltrosReporte);
    });
}

/* ---------------------------------------------------------------------
 * Seleccion de reporte
 * ------------------------------------------------------------------- */
function seleccionarReporte(tipo) {
    if (!DEFINICION_REPORTES[tipo]) return;

    reporteActivo = tipo;

    document.querySelectorAll('.reporte-tarjeta').forEach(tarjeta => {
        tarjeta.classList.toggle('activa', tarjeta.dataset.reporte === tipo);
    });

    const usaFechas = catalogoReportes.find(r => r.id === tipo)?.usaFechas !== false;
    document.querySelectorAll('.filtro-fecha').forEach(el => el.classList.toggle('d-none', !usaFechas));

    pintarCabeceraReporte();

    // Cada reporte tiene columnas distintas: se recrea el paginador
    paginadorReporte?.destruir();
    paginadorReporte = TablaPaginada.crear({
        tabla: 'tablaReporte',
        etiqueta: 'registros',
        mensajeVacio: 'No hay información para los filtros seleccionados.',
        iconoVacio: 'bi-clipboard-data',
        filasMinimas: 8,
        url: ({ page, size, busqueda }) =>
            `/api/reportes/centro/${reporteActivo}/datos?page=${page}&size=${size}&busqueda=${busqueda}`
            + `&desde=${filtrosReporte.desde}&hasta=${filtrosReporte.hasta}&almacenId=${filtrosReporte.almacenId || 0}`,
        render: filaReporte,
        onDatos: (data) => pintarGraficoReporte(data.content || [])
    });

    paginadorReporte.busqueda = filtrosReporte.busqueda;
    paginadorReporte.cargar(0);
    cargarResumenReporte();
}

function pintarCabeceraReporte() {
    const fila = document.getElementById('cabeceraReporte');
    if (!fila) return;

    fila.innerHTML = DEFINICION_REPORTES[reporteActivo].columnas
        .map(c => `<th${c.ancho ? ` style="width:${c.ancho};"` : ''}>${c.titulo}</th>`)
        .join('');

    const titulo = document.getElementById('tituloGraficoReporte');
    if (titulo) titulo.textContent = DEFINICION_REPORTES[reporteActivo].tituloGrafico;
}

function filaReporte(item) {
    const columnas = DEFINICION_REPORTES[reporteActivo].columnas;

    const celdas = columnas.map(c => {
        const bruto = item[c.campo];
        const valor = c.formato ? c.formato(bruto) : escaparReporte(bruto ?? '-');
        const clases = [
            c.alineacion || '',
            c.destacado ? 'fw-bold' : '',
            c.principal ? 'fw-semibold' : '',
            [badgeSituacion, badgeTipoMovimiento, badgeMetodoPago, badgeReceta].includes(c.formato) ? 'td-ancho-auto' : ''
        ].filter(Boolean).join(' ');

        const titulo = (typeof bruto === 'string') ? ` title="${escaparReporte(bruto)}"` : '';
        return `<td class="${clases}"${titulo}>${valor}</td>`;
    }).join('');

    return `<tr>${celdas}</tr>`;
}

/* ---------------------------------------------------------------------
 * Filtros
 * ------------------------------------------------------------------- */
const buscarReporteEnServidor = conRetardo(() => {
    filtrosReporte.busqueda = document.getElementById('reporteBuscador')?.value || '';
    paginadorReporte?.buscar(filtrosReporte.busqueda);
    cargarResumenReporte();
});

function aplicarFiltrosReporte() {
    filtrosReporte.desde = document.getElementById('reporteDesde')?.value || '';
    filtrosReporte.hasta = document.getElementById('reporteHasta')?.value || '';
    filtrosReporte.almacenId = document.getElementById('reporteAlmacen')?.value || '';
    filtrosReporte.busqueda = document.getElementById('reporteBuscador')?.value || '';

    actualizarSubtituloReporte();
    paginadorReporte?.cargar(0);
    cargarResumenReporte();
}

function limpiarFiltrosReporte() {
    ['reporteDesde', 'reporteHasta', 'reporteBuscador'].forEach(id => {
        const campo = document.getElementById(id);
        if (campo) campo.value = '';
    });
    const almacen = document.getElementById('reporteAlmacen');
    if (almacen) almacen.value = '';

    if (paginadorReporte) paginadorReporte.busqueda = '';
    aplicarFiltrosReporte();
}

function aplicarRangoReporte(rango) {
    const hoy = new Date();
    const iso = (fecha) => fecha.toISOString().slice(0, 10);
    let desde = '';
    let hasta = '';

    if (rango === 'hoy') {
        desde = hasta = iso(hoy);
    } else if (rango === 'semana') {
        const inicio = new Date(hoy);
        inicio.setDate(hoy.getDate() - 6);
        desde = iso(inicio);
        hasta = iso(hoy);
    } else if (rango === 'mes') {
        desde = iso(new Date(hoy.getFullYear(), hoy.getMonth(), 1));
        hasta = iso(hoy);
    } else if (rango === 'trimestre') {
        const inicio = new Date(hoy);
        inicio.setDate(hoy.getDate() - 89);
        desde = iso(inicio);
        hasta = iso(hoy);
    }

    document.getElementById('reporteDesde').value = desde;
    document.getElementById('reporteHasta').value = hasta;
    aplicarFiltrosReporte();
}

function actualizarSubtituloReporte() {
    const subtitulo = document.getElementById('subtituloReporte');
    if (!subtitulo) return;

    subtitulo.textContent = (!filtrosReporte.desde && !filtrosReporte.hasta)
        ? 'Todo el histórico'
        : `${filtrosReporte.desde || 'inicio'} → ${filtrosReporte.hasta || 'hoy'}`;
}

/* ---------------------------------------------------------------------
 * Indicadores y grafico
 * ------------------------------------------------------------------- */
async function cargarResumenReporte() {
    const contenedor = document.getElementById('kpisReporte');
    if (!contenedor) return;

    try {
        const url = `/api/reportes/centro/${reporteActivo}/resumen?desde=${filtrosReporte.desde}`
            + `&hasta=${filtrosReporte.hasta}&almacenId=${filtrosReporte.almacenId || 0}`
            + `&busqueda=${encodeURIComponent(filtrosReporte.busqueda)}`;

        const res = await fetch(url);
        if (!res.ok) throw new Error(await res.text());

        const resumen = await res.json();
        const tarjetas = DEFINICION_REPORTES[reporteActivo].kpis(resumen);

        contenedor.innerHTML = tarjetas.map(k => `
            <div class="col-6 col-lg-3">
                <div class="kpi-card">
                    <div class="kpi-icono kpi-icono-${k.color}"><i class="bi ${k.icono}"></i></div>
                    <div>
                        <div class="kpi-valor" title="${k.valor}">${k.valor}</div>
                        <div class="kpi-etiqueta">${k.etiqueta}</div>
                    </div>
                </div>
            </div>
        `).join('');

    } catch (error) {
        contenedor.innerHTML = `
            <div class="col-12">
                <div class="alert alert-warning mb-0 py-2">
                    No se pudieron calcular los indicadores. ${escaparReporte(error.message || '')}
                </div>
            </div>`;
    }
}

function pintarGraficoReporte(filas) {
    const lienzo = document.getElementById('chartReporte');
    if (!lienzo || typeof Chart === 'undefined') return;

    const config = DEFINICION_REPORTES[reporteActivo].grafico;
    const datos = filas.slice(0, 10);

    chartReporte?.destroy();
    chartReporte = new Chart(lienzo, {
        type: config.tipo,
        data: {
            labels: datos.map(d => recortar(d[config.etiqueta])),
            datasets: [{
                label: 'Total',
                data: datos.map(d => Number(d[config.valor] || 0)),
                backgroundColor: '#d6bfa3',
                borderColor: '#7a1c1c',
                borderWidth: 1,
                borderRadius: 6
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            indexAxis: 'y',
            plugins: {
                legend: { display: false },
                tooltip: {
                    callbacks: {
                        label: (ctx) => `${config.prefijo || ''}${Number(ctx.parsed.x ?? 0).toFixed(2)}`
                    }
                }
            },
            scales: {
                x: { beginAtZero: true, grid: { color: '#f1f5f9' } },
                y: { grid: { display: false } }
            }
        }
    });
}

/* ---------------------------------------------------------------------
 * Exportar / imprimir
 * ------------------------------------------------------------------- */
async function exportarReporteCsv() {
    try {
        const url = `/api/reportes/centro/${reporteActivo}/datos?page=0&size=200`
            + `&busqueda=${encodeURIComponent(filtrosReporte.busqueda)}`
            + `&desde=${filtrosReporte.desde}&hasta=${filtrosReporte.hasta}&almacenId=${filtrosReporte.almacenId || 0}`;

        const res = await fetch(url);
        const data = await res.json();
        const columnas = DEFINICION_REPORTES[reporteActivo].columnas;

        const filas = [columnas.map(c => c.titulo)];
        (data.content || []).forEach(item => {
            filas.push(columnas.map(c => {
                const valor = item[c.campo];
                if (valor === null || valor === undefined) return '';
                return (typeof valor === 'number') ? valor : String(valor);
            }));
        });

        descargarCsvReporte(filas, `reporte-${reporteActivo}.csv`);

        if (data.totalElements > (data.content || []).length) {
            Swal.fire({
                icon: 'info',
                title: 'Exportación parcial',
                text: `Se exportaron ${data.content.length} de ${data.totalElements} registros. Acota el filtro para exportar el resto.`,
                confirmButtonColor: '#7a1c1c'
            });
        }
    } catch (error) {
        console.error('Error exportando el reporte:', error);
    }
}

function descargarCsvReporte(filas, nombreArchivo) {
    const contenido = filas
        .map(fila => fila.map(celda => `"${String(celda ?? '').replace(/"/g, '""')}"`).join(','))
        .join('\n');

    const blob = new Blob(['﻿' + contenido], { type: 'text/csv;charset=utf-8;' });
    const enlace = document.createElement('a');
    enlace.href = URL.createObjectURL(blob);
    enlace.download = nombreArchivo;
    enlace.click();
    URL.revokeObjectURL(enlace.href);
}

function imprimirReporte() {
    window.print();
}

/* ---------------------------------------------------------------------
 * Formateadores
 * ------------------------------------------------------------------- */
function badgeSituacion(valor) {
    const mapa = {
        'SIN STOCK': 'badge-soft-danger',
        'CRITICO': 'badge-tipo-platillo',
        'NORMAL': 'badge-soft-success'
    };
    return `<span class="badge ${mapa[valor] || 'badge-soft-success'}">${valor || '-'}</span>`;
}

function badgeTipoMovimiento(valor) {
    const mapa = {
        INGRESO: 'badge-soft-success',
        SALIDA: 'badge-tipo-bebida',
        MERMA: 'badge-soft-danger'
    };
    return `<span class="badge ${mapa[valor] || 'badge-tipo-postre'}">${valor || '-'}</span>`;
}

function badgeMetodoPago(valor) {
    const mapa = {
        EFECTIVO: 'badge-soft-success',
        TARJETA: 'badge-tipo-bebida',
        CREDITO: 'badge-soft-danger'
    };
    return `<span class="badge ${mapa[valor] || 'badge-tipo-postre'}">${valor || '-'}</span>`;
}

function badgeReceta(tiene) {
    return tiene
        ? '<span class="badge badge-soft-success">Sí</span>'
        : '<span class="badge badge-tipo-platillo">Sin receta</span>';
}

function fechaDia(valor) {
    if (!valor) return '-';
    const [anio, mes, dia] = String(valor).slice(0, 10).split('-');
    return dia ? `${dia}/${mes}/${anio}` : String(valor);
}

function fechaHora(valor) {
    if (!valor) return '-';
    const fecha = new Date(valor);
    if (isNaN(fecha)) return String(valor);

    return fecha.toLocaleString('es-PE', {
        day: '2-digit', month: '2-digit', year: 'numeric',
        hour: '2-digit', minute: '2-digit'
    });
}

function recortar(texto, largo = 22) {
    const limpio = String(texto ?? '');
    return limpio.length > largo ? `${limpio.slice(0, largo)}…` : limpio;
}

function escaparReporte(texto) {
    return String(texto ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}
