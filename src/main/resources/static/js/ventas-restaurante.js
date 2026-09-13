/* =====================================================================
 *  Ventas del Restaurante
 *  Vista de reporte: filtros por periodo/mesa/platillo, indicadores,
 *  graficos y detalle paginado desde procedimiento almacenado.
 * ===================================================================== */

let paginadorVentas = null;
let chartVentasDia = null;
let chartVentasTop = null;

const filtrosVentas = {
    desde: '',
    hasta: '',
    busqueda: '',
    mesa: ''
};

function initVentasRestaurante() {
    if (!document.getElementById('tablaVentas')) return;

    cargarMesasVentas();

    paginadorVentas = TablaPaginada.crear({
        tabla: 'tablaVentas',
        etiqueta: 'ventas',
        mensajeVacio: 'No hay ventas registradas en este periodo.',
        iconoVacio: 'bi-receipt-cutoff',
        url: ({ page, size, busqueda, desde, hasta, mesa }) =>
            `/ventas-restaurante/paginado?page=${page}&size=${size}&busqueda=${busqueda}`
            + `&desde=${desde || ''}&hasta=${hasta || ''}&mesa=${mesa || 0}`,
        filtros: { desde: '', hasta: '', mesa: '' },
        filasMinimas: 8,
        render: filaVenta
    });

    paginadorVentas.cargar();
    cargarPanelVentas();
    initEventosVentas();
}

function initEventosVentas() {
    document.getElementById('ventasBuscador')?.addEventListener('input', buscarVentasEnServidor);

    document.querySelectorAll('.rango-rapido').forEach(boton => {
        boton.addEventListener('click', () => aplicarRangoRapido(boton.dataset.rango));
    });

    ['ventasDesde', 'ventasHasta', 'ventasMesa'].forEach(id => {
        document.getElementById(id)?.addEventListener('change', aplicarFiltrosVentas);
    });
}

const buscarVentasEnServidor = conRetardo(() => {
    filtrosVentas.busqueda = document.getElementById('ventasBuscador')?.value || '';
    paginadorVentas?.buscar(filtrosVentas.busqueda);
    cargarPanelVentas();
});

function aplicarFiltrosVentas() {
    filtrosVentas.desde = document.getElementById('ventasDesde')?.value || '';
    filtrosVentas.hasta = document.getElementById('ventasHasta')?.value || '';
    filtrosVentas.mesa = document.getElementById('ventasMesa')?.value || '';
    filtrosVentas.busqueda = document.getElementById('ventasBuscador')?.value || '';

    paginadorVentas?.filtrar({
        desde: filtrosVentas.desde,
        hasta: filtrosVentas.hasta,
        mesa: filtrosVentas.mesa
    });

    cargarPanelVentas();
}

function limpiarFiltrosVentas() {
    ['ventasDesde', 'ventasHasta', 'ventasBuscador'].forEach(id => {
        const campo = document.getElementById(id);
        if (campo) campo.value = '';
    });
    const mesa = document.getElementById('ventasMesa');
    if (mesa) mesa.value = '';

    paginadorVentas.busqueda = '';
    aplicarFiltrosVentas();
}

function aplicarRangoRapido(rango) {
    const hoy = new Date();
    const iso = (fecha) => fecha.toISOString().slice(0, 10);

    let desde = '';
    let hasta = '';

    if (rango === 'hoy') {
        desde = hasta = iso(hoy);
    } else if (rango === 'ayer') {
        const ayer = new Date(hoy);
        ayer.setDate(hoy.getDate() - 1);
        desde = hasta = iso(ayer);
    } else if (rango === 'semana') {
        const inicio = new Date(hoy);
        inicio.setDate(hoy.getDate() - 6);
        desde = iso(inicio);
        hasta = iso(hoy);
    } else if (rango === 'mes') {
        desde = iso(new Date(hoy.getFullYear(), hoy.getMonth(), 1));
        hasta = iso(hoy);
    }

    document.getElementById('ventasDesde').value = desde;
    document.getElementById('ventasHasta').value = hasta;
    aplicarFiltrosVentas();
}

function filaVenta(v) {
    return `
        <tr>
            <td class="text-muted fw-bold">#${v.id}</td>
            <td class="fw-semibold text-start" title="${escaparVentas(v.nombre || '')}">${escaparVentas(v.nombre || '-')}</td>
            <td class="text-start text-muted" title="${escaparVentas(v.detalle || '')}">${escaparVentas(v.detalle || 'Sin nota')}</td>
            <td class="td-ancho-auto"><span class="badge bg-primary rounded-3 px-3 py-2">Mesa ${v.numeroMesa}</span></td>
            <td class="fw-bold">S/ ${Number(v.precio || 0).toFixed(2)}</td>
            <td>${formatearFechaVenta(v.fecha)}</td>
        </tr>
    `;
}

// ---------------- indicadores y graficos ----------------

function parametrosVentas() {
    return `desde=${filtrosVentas.desde}&hasta=${filtrosVentas.hasta}`
        + `&busqueda=${encodeURIComponent(filtrosVentas.busqueda)}&mesa=${filtrosVentas.mesa || 0}`;
}

async function cargarPanelVentas() {
    actualizarTextoRango();

    try {
        const [resumen, porDia, top] = await Promise.all([
            fetch(`/ventas-restaurante/resumen?${parametrosVentas()}`).then(r => r.json()),
            fetch(`/ventas-restaurante/por-dia?${parametrosVentas()}`).then(r => r.json()),
            fetch(`/ventas-restaurante/top-productos?desde=${filtrosVentas.desde}&hasta=${filtrosVentas.hasta}&mesa=${filtrosVentas.mesa || 0}&limite=8`).then(r => r.json())
        ]);

        pintarKpisVentas(resumen);
        pintarGraficoVentasDia(porDia);
        pintarGraficoVentasTop(top);

    } catch (error) {
        console.error('No se pudo cargar el panel de ventas:', error);
    }
}

function pintarKpisVentas(resumen) {
    const soles = (valor) => `S/ ${Number(valor || 0).toFixed(2)}`;

    fijarTextoVentas('ventasKpiTotal', soles(resumen.totalVendido));
    fijarTextoVentas('ventasKpiItems', Number(resumen.totalItems || 0).toLocaleString('es-PE'));
    fijarTextoVentas('ventasKpiTicket', soles(resumen.ticketPromedio));
    fijarTextoVentas('ventasKpiMesas', resumen.mesasAtendidas || 0);
}

function pintarGraficoVentasDia(datos) {
    const lienzo = document.getElementById('chartVentasDia');
    if (!lienzo || typeof Chart === 'undefined') return;

    const etiquetas = datos.map(d => formatearDia(d.dia));
    const valores = datos.map(d => Number(d.total || 0));

    chartVentasDia?.destroy();
    chartVentasDia = new Chart(lienzo, {
        type: 'line',
        data: {
            labels: etiquetas,
            datasets: [{
                label: 'Vendido (S/)',
                data: valores,
                borderColor: '#7a1c1c',
                backgroundColor: 'rgba(122, 28, 28, .12)',
                fill: true,
                tension: .35,
                pointRadius: valores.length > 30 ? 0 : 3,
                borderWidth: 2
            }]
        },
        options: opcionesGrafico('S/ ')
    });
}

function pintarGraficoVentasTop(datos) {
    const lienzo = document.getElementById('chartVentasTop');
    if (!lienzo || typeof Chart === 'undefined') return;

    chartVentasTop?.destroy();
    chartVentasTop = new Chart(lienzo, {
        type: 'bar',
        data: {
            labels: datos.map(d => d.nombre),
            datasets: [{
                label: 'Vendido (S/)',
                data: datos.map(d => Number(d.total || 0)),
                backgroundColor: '#d6bfa3',
                borderColor: '#7a1c1c',
                borderWidth: 1,
                borderRadius: 6
            }]
        },
        options: {
            ...opcionesGrafico('S/ '),
            indexAxis: 'y'
        }
    });
}

function opcionesGrafico(prefijo = '') {
    return {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
            legend: { display: false },
            tooltip: {
                callbacks: {
                    label: (ctx) => `${prefijo}${Number(ctx.parsed.y ?? ctx.parsed.x ?? 0).toFixed(2)}`
                }
            }
        },
        scales: {
            x: { grid: { display: false } },
            y: { grid: { color: '#f1f5f9' }, beginAtZero: true }
        }
    };
}

function actualizarTextoRango() {
    const texto = document.getElementById('ventasRangoTexto');
    if (!texto) return;

    if (!filtrosVentas.desde && !filtrosVentas.hasta) {
        texto.textContent = 'Todo el histórico';
    } else {
        texto.textContent = `${filtrosVentas.desde || 'inicio'} → ${filtrosVentas.hasta || 'hoy'}`;
    }
}

async function cargarMesasVentas() {
    try {
        const res = await fetch('/ventas-restaurante/mesas');
        if (!res.ok) return;

        const mesas = await res.json();
        const select = document.getElementById('ventasMesa');
        if (!select) return;

        select.innerHTML = '<option value="">Todas</option>';
        mesas.forEach(m => {
            select.innerHTML += `<option value="${m}">Mesa ${m}</option>`;
        });
    } catch (error) {
        console.error('No se pudieron cargar las mesas:', error);
    }
}

// ---------------- exportaciones ----------------

function descargarPdfVentas() {
    const parametros = new URLSearchParams();
    if (filtrosVentas.desde) parametros.append('desde', filtrosVentas.desde);
    if (filtrosVentas.hasta) parametros.append('hasta', filtrosVentas.hasta);

    window.open(`/ventas-restaurante/report/pdf?${parametros.toString()}`, '_blank');
}

async function exportarVentasCsv() {
    try {
        // Se pide el periodo completo, no solo la pagina visible
        const res = await fetch(`/ventas-restaurante/paginado?page=0&size=200&${parametrosVentas()}`);
        const data = await res.json();

        const filas = [['ID', 'Platillo', 'Detalle', 'Mesa', 'Precio', 'Fecha']];
        (data.content || []).forEach(v => {
            filas.push([v.id, v.nombre || '', v.detalle || '', v.numeroMesa, Number(v.precio || 0).toFixed(2), formatearFechaVenta(v.fecha)]);
        });

        descargarCsv(filas, 'ventas-restaurante.csv');

        if (data.totalElements > (data.content || []).length) {
            Swal.fire({
                icon: 'info',
                title: 'Exportación parcial',
                text: `Se exportaron ${data.content.length} de ${data.totalElements} registros. Ajusta el rango de fechas para exportar menos registros por archivo.`,
                confirmButtonColor: '#7a1c1c'
            });
        }
    } catch (error) {
        console.error('Error exportando ventas:', error);
    }
}

function descargarCsv(filas, nombreArchivo) {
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

// ---------------- utilidades ----------------

function formatearFechaVenta(fecha) {
    if (!fecha) return '---';
    const d = new Date(fecha);
    if (isNaN(d)) return '---';

    return d.toLocaleString('es-PE', {
        day: '2-digit', month: '2-digit', year: 'numeric',
        hour: '2-digit', minute: '2-digit'
    });
}

function formatearDia(dia) {
    if (!dia) return '';
    // "2026-09-12" se interpreta como fecha local (new Date() la tomaria en UTC y restaria un dia en Peru)
    const soloFecha = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(dia));
    const d = soloFecha ? new Date(+soloFecha[1], +soloFecha[2] - 1, +soloFecha[3]) : new Date(dia);
    if (isNaN(d)) return String(dia);
    return d.toLocaleDateString('es-PE', { day: '2-digit', month: 'short' });
}

function fijarTextoVentas(id, valor) {
    const elemento = document.getElementById(id);
    if (elemento) elemento.textContent = valor;
}

function escaparVentas(texto) {
    return String(texto ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}
