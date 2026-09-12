let stompClient = null;

// Datos de la mesa que se esta atendiendo (vista del mozo)
let MESA_ID = 0;
let NUMERO_MESA = 0;
let NOMBRE_MESA = '';
let cuentaActual = null;          // resumen del pedido abierto que devuelve el servidor
let cartaDisponible = [];         // items de la carta con id, nombre y precio
let pendientesTemporales = 0;     // contador para ids de filas aun no enviadas

let modalMigrarInstance = null;
let mesaOrigenId = null;
let modalCobroInstance = null;

// ==================== CONEXIÓN WEBSOCKET ====================
function conectarWebSocket(esCocina) {
    if (stompClient !== null && stompClient.connected) {
        stompClient.disconnect();
    }
    const socket = new SockJS('/ws');
    stompClient = Stomp.over(socket);
    stompClient.debug = null;

    stompClient.connect({}, function () {
        // Comanda nueva o modificada
        stompClient.subscribe('/topic/recibirPedido', function (mensaje) {
            const comanda = JSON.parse(mensaje.body);
            if (esCocina) {
                refrescarKds();
            } else if (comanda.mesaId === MESA_ID) {
                pintarItemEnviado(comanda);
                recalcularTotalMesa();
            }
        });

        // Cambio de estado en cocina o cuenta cerrada
        stompClient.subscribe('/topic/estadoCambiado', function (mensaje) {
            const dato = JSON.parse(mensaje.body);
            if (esCocina) {
                refrescarKds();
                return;
            }
            if (dato.cerrado && cuentaActual && dato.pedidoId === cuentaActual.id) {
                cargarCuentaDesdeServidor();
                return;
            }
            if (dato.mesaId === MESA_ID) {
                pintarItemEnviado(dato);
            }
        });

        // Platillo quitado de la cuenta
        stompClient.subscribe('/topic/pedidoEliminado', function (mensaje) {
            const comanda = JSON.parse(mensaje.body);
            if (esCocina) {
                refrescarKds();
                return;
            }
            document.querySelector(`#tablaPedidos tr[data-id="${comanda.id}"]`)?.remove();
            recalcularTotalMesa();
        });

        // Errores de negocio (item no disponible, cocina ya lo tomo...)
        if (!esCocina) {
            stompClient.subscribe('/topic/erroresPedido', function (mensaje) {
                const error = JSON.parse(mensaje.body);
                Swal.fire({ icon: 'warning', title: 'No se pudo procesar', text: error.mensaje, confirmButtonColor: '#722F37' });
                cargarCuentaDesdeServidor();
            });
        }
    }, function (error) {
        console.error("Error WebSocket, reconectando...", error);
        setTimeout(() => conectarWebSocket(esCocina), 5000);
    });
}

// ==================== LÓGICA DE MESA (MOZO) ====================
function initMesa() {
    const mesaDatos = document.getElementById('mesaDatos');
    if (!mesaDatos) return;

    MESA_ID = parseInt(mesaDatos.getAttribute('data-id'), 10);
    NUMERO_MESA = parseInt(mesaDatos.getAttribute('data-numero'), 10);
    NOMBRE_MESA = mesaDatos.getAttribute('data-nombre');

    conectarWebSocket(false);
    cargarCartaMesa();
    cargarCuentaDesdeServidor();
}

function cargarCartaMesa() {
    fetch('/admin/carta/disponibles')
        .then(response => response.json())
        .then(data => {
            cartaDisponible = data;
            const botonesCarta = document.getElementById('botonesCarta');
            if (!botonesCarta) return;
            botonesCarta.innerHTML = '';

            data.forEach(item => {
                const boton = document.createElement('a');
                boton.href = '#';
                boton.className = 'btn-mesa';
                boton.onclick = (e) => {
                    e.preventDefault();
                    agregarItemPendiente(item);
                };
                boton.textContent = `${item.nombre} - S/ ${Number(item.precio).toFixed(2)}`;
                botonesCarta.appendChild(boton);
            });
        });
}

async function cargarCuentaDesdeServidor() {
    const tabla = document.getElementById('tablaPedidos');
    if (!tabla) return;

    try {
        const res = await fetch(`/api/pedidos/mesa/${MESA_ID}`);
        if (!res.ok) throw new Error(await res.text());
        const cuenta = await res.json();

        cuentaActual = cuenta.pedido;
        // Se conservan las filas que el mozo aun no envio a cocina
        tabla.querySelectorAll('tr.pedido-enviado').forEach(fila => fila.remove());
        (cuenta.items || []).forEach(pintarItemEnviado);
        recalcularTotalMesa();
    } catch (error) {
        console.error('No se pudo cargar la cuenta de la mesa:', error);
    }
}

/** Fila local: el mozo aun puede escribir la nota antes de enviarla a cocina. */
function agregarItemPendiente(item) {
    const tabla = document.getElementById('tablaPedidos');
    if (!tabla) return;

    pendientesTemporales++;
    const fila = document.createElement('tr');
    fila.className = 'pedido pedido-pendiente';
    fila.dataset.cartaId = item.id;
    fila.dataset.precio = item.precio;
    fila.innerHTML = `
        <td><span class="badge bg-secondary">Nuevo</span></td>
        <td><input type="text" name="producto" class="form-control" value="${escaparMesa(item.nombre)}" readonly></td>
        <td><input type="text" name="detalle" class="form-control" placeholder="Sin cebolla, etc."></td>
        <td>S/ ${Number(item.precio).toFixed(2)}</td>
        <td><span class="badge text-bg-light">Sin enviar</span></td>
        <td class="text-center">
            <button class="btn btn-sm btn-danger" onclick="this.closest('tr').remove(); recalcularTotalMesa();">Quitar</button>
        </td>
    `;
    tabla.appendChild(fila);
    recalcularTotalMesa();
}

const ETIQUETA_ESTADO_COCINA = {
    RECIBIDO: '<span class="badge text-bg-primary">Recibido</span>',
    PREPARANDO: '<span class="badge text-bg-warning">Preparando</span>',
    LISTO: '<span class="badge text-bg-success">Listo</span>'
};

/** Fila de un platillo ya registrado en la cuenta (crea o actualiza). */
function pintarItemEnviado(comanda) {
    const tabla = document.getElementById('tablaPedidos');
    if (!tabla || comanda.id == null || comanda.anulado) return;

    let fila = tabla.querySelector(`tr[data-id="${comanda.id}"]`);
    if (!fila) {
        fila = document.createElement('tr');
        fila.className = 'pedido pedido-enviado';
        fila.dataset.id = comanda.id;
        tabla.appendChild(fila);
    }

    const editable = comanda.activo === true;
    fila.dataset.activo = editable;
    fila.dataset.subtotal = comanda.subtotal ?? comanda.precio ?? 0;
    fila.innerHTML = `
        <td>#${comanda.id}</td>
        <td><input type="text" name="producto" class="form-control" value="${escaparMesa(comanda.nombre)}" readonly></td>
        <td><input type="text" name="detalle" class="form-control" value="${escaparMesa(comanda.detalle || '')}" readonly></td>
        <td>S/ ${Number(comanda.subtotal ?? comanda.precio ?? 0).toFixed(2)}</td>
        <td>${ETIQUETA_ESTADO_COCINA[comanda.estado] || ''}</td>
        <td class="text-center">
            <button class="btn btn-sm btn-primary btn-editar" onclick="habilitarEdicion(this)" ${editable ? '' : 'disabled'}>Editar</button>
            <button class="btn btn-sm btn-danger" onclick="quitarItemEnviado(${comanda.id})" ${editable ? '' : 'disabled'}>Eliminar</button>
        </td>
    `;
}

function habilitarEdicion(button) {
    const fila = button.closest('tr');
    if (fila.dataset.activo !== "true") {
        Swal.fire({ icon: 'info', title: 'En preparación', text: 'Cocina ya tomó este platillo; ya no se puede editar.' });
        return;
    }
    fila.classList.add('editable-row');
    fila.querySelector('input[name="detalle"]').removeAttribute('readonly');
    button.innerText = 'Guardar';
    button.onclick = function () { guardarEdicion(this); };
}

function guardarEdicion(button) {
    const fila = button.closest('tr');
    stompClient.send("/app/actualizarPedido", {}, JSON.stringify({
        id: parseInt(fila.dataset.id, 10),
        nombre: fila.querySelector('input[name="producto"]').value,
        detalle: fila.querySelector('input[name="detalle"]').value
    }));
    fila.classList.remove('editable-row');
    fila.querySelector('input[name="detalle"]').setAttribute('readonly', true);
    button.innerText = 'Editar';
    button.onclick = function () { habilitarEdicion(this); };
}

async function quitarItemEnviado(detalleId) {
    const confirmacion = await Swal.fire({
        title: '¿Quitar este platillo?',
        text: 'Se retirará de la cuenta y del panel de cocina.',
        icon: 'warning',
        showCancelButton: true,
        confirmButtonText: 'Sí, quitar',
        cancelButtonText: 'Cancelar',
        confirmButtonColor: '#dc2626'
    });
    if (confirmacion.isConfirmed) {
        stompClient.send("/app/eliminarPedido", {}, JSON.stringify(detalleId));
    }
}

function enviarPedidos() {
    if (!stompClient || !stompClient.connected) {
        Swal.fire({ icon: 'error', title: 'Sin conexión', text: 'La conexión en tiempo real no está lista. Intenta de nuevo.' });
        return;
    }

    const pendientes = document.querySelectorAll('#tablaPedidos tr.pedido-pendiente');
    if (pendientes.length === 0) {
        Swal.fire({ icon: 'info', title: 'Nada por enviar', text: 'Agrega platillos desde la carta.' });
        return;
    }

    pendientes.forEach(fila => {
        stompClient.send("/app/enviarPedido", {}, JSON.stringify({
            mesaId: MESA_ID,
            cartaId: parseInt(fila.dataset.cartaId, 10),
            detalle: fila.querySelector('input[name="detalle"]').value
        }));
        fila.remove();
    });

    Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: 'Enviado a cocina', showConfirmButton: false, timer: 1500 });
}

function recalcularTotalMesa() {
    let total = 0;
    document.querySelectorAll('#tablaPedidos tr.pedido-enviado').forEach(f => total += Number(f.dataset.subtotal || 0));
    document.querySelectorAll('#tablaPedidos tr.pedido-pendiente').forEach(f => total += Number(f.dataset.precio || 0));
    const etiqueta = document.getElementById("totalPrecio");
    if (etiqueta) etiqueta.textContent = total.toFixed(2);
}

// ==================== COBRO ====================

function abrirCobro() {
    if (document.querySelectorAll('#tablaPedidos tr.pedido-pendiente').length > 0) {
        Swal.fire({ icon: 'warning', title: 'Hay platillos sin enviar', text: 'Envía o quita los platillos nuevos antes de cobrar.' });
        return;
    }
    if (!cuentaActual) {
        Swal.fire({ icon: 'info', title: 'Mesa libre', text: 'Esta mesa no tiene una cuenta abierta.' });
        return;
    }

    if (!modalCobroInstance) {
        modalCobroInstance = new bootstrap.Modal(document.getElementById('modalCobro'));
    }

    document.getElementById('cobroDescuento').value = '0';
    document.getElementById('cobroTipoComprobante').value = 'TICKET';
    document.getElementById('cobroTipoDocumento').value = 'SIN_DOCUMENTO';
    ['cobroNumeroDocumento', 'cobroNombreCliente', 'cobroDireccionCliente'].forEach(id => document.getElementById(id).value = '');
    document.getElementById('cobroPagos').innerHTML = '';
    document.getElementById('cobroAlerta').classList.add('d-none');

    agregarFilaPago('EFECTIVO', Number(cuentaActual.total));
    actualizarResumenCobro();
    actualizarCamposCliente();
    verificarCajaCobro();
    modalCobroInstance.show();
}

async function verificarCajaCobro() {
    const aviso = document.getElementById('cobroAvisoCaja');
    if (!aviso) return;
    try {
        const caja = await (await fetch('/api/caja/actual')).json();
        aviso.classList.toggle('d-none', caja.abierta === true);
    } catch (e) {
        aviso.classList.add('d-none');
    }
}

function totalACobrar() {
    const descuento = Number(document.getElementById('cobroDescuento').value || 0);
    return Math.max(Number(cuentaActual.total) - descuento, 0);
}

function agregarFilaPago(metodo = 'EFECTIVO', monto = null) {
    const contenedor = document.getElementById('cobroPagos');
    const restante = Math.max(totalACobrar() - sumaPagos(), 0);
    const fila = document.createElement('div');
    fila.className = 'row g-2 align-items-end mb-2 fila-pago';
    fila.innerHTML = `
        <div class="col-4">
            <select class="form-select pago-metodo" onchange="actualizarFilaPago(this)">
                ${['EFECTIVO','TARJETA','YAPE','PLIN','TRANSFERENCIA'].map(m => `<option value="${m}" ${m === metodo ? 'selected' : ''}>${m}</option>`).join('')}
            </select>
        </div>
        <div class="col-3">
            <input type="number" step="0.01" min="0" class="form-control pago-monto" placeholder="Monto"
                   value="${(monto ?? restante).toFixed(2)}" oninput="actualizarResumenCobro()">
        </div>
        <div class="col-4">
            <input type="number" step="0.01" min="0" class="form-control pago-recibido" placeholder="Recibido" oninput="actualizarResumenCobro()">
            <input type="text" class="form-control pago-referencia d-none" placeholder="N° de operación">
        </div>
        <div class="col-1">
            <button type="button" class="btn btn-outline-danger w-100" onclick="this.closest('.fila-pago').remove(); actualizarResumenCobro();">×</button>
        </div>
    `;
    contenedor.appendChild(fila);
    actualizarFilaPago(fila.querySelector('.pago-metodo'));
}

function actualizarFilaPago(select) {
    const fila = select.closest('.fila-pago');
    const efectivo = select.value === 'EFECTIVO';
    fila.querySelector('.pago-recibido').classList.toggle('d-none', !efectivo);
    fila.querySelector('.pago-referencia').classList.toggle('d-none', efectivo);
    actualizarResumenCobro();
}

function sumaPagos() {
    let suma = 0;
    document.querySelectorAll('#cobroPagos .pago-monto').forEach(i => suma += Number(i.value || 0));
    return suma;
}

function actualizarResumenCobro() {
    if (!cuentaActual) return;
    const total = totalACobrar();
    const pagado = sumaPagos();

    let vuelto = 0;
    document.querySelectorAll('#cobroPagos .fila-pago').forEach(fila => {
        if (fila.querySelector('.pago-metodo').value !== 'EFECTIVO') return;
        const recibido = Number(fila.querySelector('.pago-recibido').value || 0);
        const monto = Number(fila.querySelector('.pago-monto').value || 0);
        if (recibido > monto) vuelto += recibido - monto;
    });

    document.getElementById('cobroSubtotal').textContent = Number(cuentaActual.subtotal).toFixed(2);
    document.getElementById('cobroTotal').textContent = total.toFixed(2);
    document.getElementById('cobroPagado').textContent = pagado.toFixed(2);
    document.getElementById('cobroVuelto').textContent = vuelto.toFixed(2);

    const diferencia = Math.round((total - pagado) * 100) / 100;
    const estado = document.getElementById('cobroDiferencia');
    estado.textContent = diferencia === 0 ? 'Pagos completos' : (diferencia > 0 ? `Falta S/ ${diferencia.toFixed(2)}` : `Excede S/ ${Math.abs(diferencia).toFixed(2)}`);
    estado.className = 'fw-bold ' + (diferencia === 0 ? 'text-success' : 'text-danger');
}

function actualizarCamposCliente() {
    const tipoComprobante = document.getElementById('cobroTipoComprobante').value;
    const tipoDocumento = document.getElementById('cobroTipoDocumento');

    if (tipoComprobante === 'FACTURA') tipoDocumento.value = 'RUC';
    const sinDocumento = tipoDocumento.value === 'SIN_DOCUMENTO';
    document.getElementById('cobroBloqueCliente').classList.toggle('d-none', sinDocumento);
}

async function buscarClienteCobro() {
    const tipo = document.getElementById('cobroTipoDocumento').value;
    const numero = document.getElementById('cobroNumeroDocumento').value.trim();
    if (!numero) return;

    try {
        const res = await fetch(`/api/clientes/buscar?tipo=${tipo}&numero=${encodeURIComponent(numero)}`);
        const data = await res.json();
        if (data.encontrado) {
            document.getElementById('cobroNombreCliente').value = data.cliente.nombre || '';
            document.getElementById('cobroDireccionCliente').value = data.cliente.direccion || '';
            return;
        }
        if (tipo === 'RUC') {
            const sunat = await fetch(`/api/proveedores/consultar-ruc/${numero}`);
            if (sunat.ok) {
                const datos = await sunat.json();
                document.getElementById('cobroNombreCliente').value = datos.razonSocial || datos.nombre || '';
                document.getElementById('cobroDireccionCliente').value = datos.direccion || '';
            }
        }
    } catch (error) {
        console.error('No se pudo buscar el cliente:', error);
    }
}

async function confirmarCobro() {
    const alerta = document.getElementById('cobroAlerta');
    alerta.classList.add('d-none');

    const pagos = [];
    document.querySelectorAll('#cobroPagos .fila-pago').forEach(fila => {
        const metodo = fila.querySelector('.pago-metodo').value;
        pagos.push({
            metodo,
            monto: Number(fila.querySelector('.pago-monto').value || 0),
            montoRecibido: metodo === 'EFECTIVO' && fila.querySelector('.pago-recibido').value
                ? Number(fila.querySelector('.pago-recibido').value) : null,
            referencia: metodo === 'EFECTIVO' ? null : fila.querySelector('.pago-referencia').value
        });
    });

    const cuerpo = {
        pagos,
        descuento: Number(document.getElementById('cobroDescuento').value || 0),
        comprobante: {
            tipo: document.getElementById('cobroTipoComprobante').value,
            tipoDocumento: document.getElementById('cobroTipoDocumento').value,
            numeroDocumento: document.getElementById('cobroNumeroDocumento').value,
            nombre: document.getElementById('cobroNombreCliente').value,
            direccion: document.getElementById('cobroDireccionCliente').value
        }
    };

    const boton = document.getElementById('btnConfirmarCobro');
    boton.disabled = true;
    try {
        const res = await fetch(`/api/pedidos/${cuentaActual.id}/cobrar`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(cuerpo)
        });
        const texto = await res.text();
        if (!res.ok) throw new Error(texto || 'No se pudo cobrar.');

        const resultado = JSON.parse(texto);
        const pedidoId = cuentaActual.id;
        modalCobroInstance.hide();

        const accion = await Swal.fire({
            icon: 'success',
            title: 'Cobro registrado',
            html: `Comprobante <b>${resultado.comprobanteNumero}</b>` +
                  (Number(resultado.vuelto) > 0 ? `<br>Vuelto: <b>S/ ${Number(resultado.vuelto).toFixed(2)}</b>` : ''),
            showCancelButton: true,
            confirmButtonText: 'Imprimir',
            cancelButtonText: 'Listo',
            confirmButtonColor: '#722F37'
        });
        if (accion.isConfirmed) imprimirComprobante(pedidoId);

        cuentaActual = null;
        document.getElementById('tablaPedidos').innerHTML = '';
        recalcularTotalMesa();
    } catch (error) {
        alerta.textContent = error.message;
        alerta.classList.remove('d-none');
    } finally {
        boton.disabled = false;
    }
}

async function imprimirComprobante(pedidoId) {
    try {
        const [datos, empresa] = await Promise.all([
            fetch(`/api/pedidos/${pedidoId}/impresion`).then(r => r.json()),
            fetch('/api/configuracion/empresa').then(r => r.ok ? r.json() : {})
        ]);
        const comprobante = (datos.comprobantes || [])[0] || {};
        const filas = (datos.items || []).map(i =>
            `<tr><td>${escaparMesa(i.nombre)}</td><td style="text-align:right">${Number(i.subtotal).toFixed(2)}</td></tr>`).join('');

        const ventana = window.open('', '_blank', 'width=380,height=640');
        ventana.document.write(`
            <html><head><title>${comprobante.numero || 'Comprobante'}</title>
            <style>body{font-family:monospace;font-size:12px;margin:12px}h3,p{margin:2px 0;text-align:center}
            table{width:100%;border-collapse:collapse}td{padding:2px 0}hr{border:0;border-top:1px dashed #000}</style></head>
            <body>
                <h3>${escaparMesa(empresa.nombreComercial || empresa.razonSocial || 'Loloyta')}</h3>
                ${empresa.ruc ? `<p>RUC ${empresa.ruc}</p>` : ''}
                ${empresa.direccion ? `<p>${escaparMesa(empresa.direccion)}</p>` : ''}
                <hr><p><b>${comprobante.tipo || ''} ${comprobante.numero || ''}</b></p>
                <p>Mesa ${datos.pedido.numeroMesa ?? '-'} · ${new Date(comprobante.fechaEmision || Date.now()).toLocaleString('es-PE')}</p>
                ${comprobante.clienteNombre ? `<p>${escaparMesa(comprobante.clienteNombre)} ${comprobante.clienteDocumento || ''}</p>` : ''}
                <hr><table>${filas}</table><hr>
                <table>
                    <tr><td>Op. gravada</td><td style="text-align:right">${Number(comprobante.opGravada || 0).toFixed(2)}</td></tr>
                    <tr><td>IGV ${Number(comprobante.igvPorcentaje || 0)}%</td><td style="text-align:right">${Number(comprobante.igv || 0).toFixed(2)}</td></tr>
                    <tr><td><b>TOTAL S/</b></td><td style="text-align:right"><b>${Number(comprobante.total || datos.pedido.total).toFixed(2)}</b></td></tr>
                </table>
                <hr><p>¡Gracias por su visita!</p>
                <script>window.onload = () => { window.print(); }<\/script>
            </body></html>`);
        ventana.document.close();
    } catch (error) {
        Swal.fire({ icon: 'error', title: 'No se pudo imprimir', text: error.message });
    }
}

function escaparMesa(texto) {
    return String(texto ?? '')
        .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}


// ==================== LÓGICA DE COCINA ====================

async function abrirModalMigrarMesa() {
    // CORRECCIÓN 1: Tomamos el ID real de la mesa desde el HTML que ya tienes generado por Thymeleaf
    mesaOrigenId = document.getElementById('mesaDatos').getAttribute('data-id');

    if (!modalMigrarInstance) {
        modalMigrarInstance = new bootstrap.Modal(document.getElementById('modalMigrarMesa'));
    }

    try {
        const response = await fetch('/api/mesas-restaurante');
        const mesas = await response.json();
        const estados = await (await fetch('/api/pedidos/mesas/estado')).json();
        const ocupadas = new Set(estados.map(e => e.mesaId));

        const grid = document.getElementById('gridMesasMigrar');
        grid.innerHTML = '';

        mesas.forEach(mesa => {
            if (mesa.id == mesaOrigenId) return;

            const isOcupada = ocupadas.has(mesa.id);

            const div = document.createElement('div');
            div.className = `mesa-migrar-item ${isOcupada ? 'ocupada' : 'disponible'}`;
            div.innerHTML = `
                <span>${mesa.numero}</span>
                ${!isOcupada ? `<div class="overlay-text">Migrar aquí</div>` : ''}
            `;

            if (!isOcupada) {
                div.onclick = () => procesarMigracion(mesa.id, mesa.numero);
            }

            grid.appendChild(div);
        });

        modalMigrarInstance.show();
    } catch (error) {
        console.error("Error cargando mesas para migración:", error);
    }
}

async function procesarMigracion(mesaDestinoId, mesaDestinoNumero) {
    const result = await Swal.fire({
        title: `¿Migrar a la Mesa ${mesaDestinoNumero}?`,
        text: "La cuenta abierta completa se moverá a esta mesa.",
        icon: 'question',
        showCancelButton: true,
        confirmButtonText: 'Sí, migrar',
        cancelButtonText: 'Cancelar'
    });

    if (!result.isConfirmed) return;

    try {
        const response = await fetch(`/api/mesas-restaurante/migrar`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                mesaOrigenId: parseInt(mesaOrigenId),
                mesaDestinoId: parseInt(mesaDestinoId)
            })
        });

        if (!response.ok) throw new Error('Error en la migración');

        modalMigrarInstance.hide();

        await Swal.fire({
            title: '¡Migración Exitosa!',
            text: `El pedido fue movido a la Mesa ${mesaDestinoNumero}`,
            icon: 'success',
            timer: 1500,
            showConfirmButton: false
        });

        window.location.href = `/mesa-atencion/${mesaDestinoId}`;

    } catch (error) {
        Swal.fire('Error', 'No se pudo migrar la mesa.', 'error');
    }
}



// ==================== KDS DE COCINA ====================

// Variables globales para KDS
let cocinaCurrentPage = 0;
const cocinaPageSize = 8;
let cocinaTotalPages = 1;
let cocinaFiltroEstado = 'RECIBIDO';   // RECIBIDO | PREPARANDO | LISTO
let cocinaSoloUrgentes = false;        // filtro "Urgentes" (ignora el filtro de estado)
let cocinaIntervaloTimers = null;
let cocinaRefrescoPendiente = null;

// Umbrales del contador de espera
let KDS_SEG_ALERTA = 15 * 60;
let KDS_SEG_CRITICO = 30 * 60;

/** Los minutos de alerta se configuran en Sistema > Configuracion. */
async function cargarUmbralesKds() {
    try {
        const umbrales = await (await fetch('/api/configuracion/kds')).json();
        KDS_SEG_ALERTA = Number(umbrales.minutosAlerta || 15) * 60;
        KDS_SEG_CRITICO = Number(umbrales.minutosCritico || 30) * 60;
    } catch (e) {
        console.warn('Se usan los umbrales por defecto del KDS');
    }
}

const KDS_ESTADOS = {
    RECIBIDO: {
        label: 'Recibido',
        siguiente: 'PREPARANDO',
        accion: '<i class="bi bi-fire me-2"></i>Marcar Seleccionados como PREPARANDO',
        claseBoton: 'btn btn-warning btn-lg fw-bold px-4 shadow-sm text-dark'
    },
    PREPARANDO: {
        label: 'Preparando',
        siguiente: 'LISTO',
        accion: '<i class="bi bi-check2-all me-2"></i>Marcar Seleccionados como LISTOS',
        claseBoton: 'btn btn-success btn-lg fw-bold px-4 shadow-sm'
    },
    LISTO: {
        label: 'Listo',
        siguiente: 'PREPARANDO',
        accion: '<i class="bi bi-arrow-counterclockwise me-2"></i>Devolver a PREPARANDO',
        claseBoton: 'btn btn-outline-dark btn-lg fw-bold px-4 shadow-sm'
    }
};

// Función de arranque (Llamada por la imagen invisible del HTML)
function initCocinaKDS() {
    cocinaCurrentPage = 0;
    cocinaFiltroEstado = 'RECIBIDO';
    cocinaSoloUrgentes = false;
    cargarUmbralesKds();
    conectarWebSocket(true);
    pintarFiltrosKds();
    cargarMesasEnSelect();
    cargarPaginaCocina();
    iniciarContadoresKds();
}

// Recarga la vista cuando llega un cambio por WebSocket (con pequeño anti-rebote)
function refrescarKds() {
    if (!document.getElementById('tablaCocinaPaginada')) return;
    clearTimeout(cocinaRefrescoPendiente);
    cocinaRefrescoPendiente = setTimeout(cargarPaginaCocina, 400);
}

// 1. Cargar las mesas disponibles en el Dropdown
async function cargarMesasEnSelect() {
    try {
        const response = await fetch('/api/mesas-restaurante');
        const mesas = await response.json();
        const select = document.getElementById('filtroMesaSelect');

        // Mantener la opción "Todas las mesas" y limpiar el resto
        select.innerHTML = '<option value="">Todas las mesas</option>';

        mesas.forEach(m => {
            select.innerHTML += `<option value="${m.numero}">Mesa ${m.numero}</option>`;
        });
    } catch (error) {
        console.error("Error cargando mesas en filtro:", error);
    }
}

// 2. Traer los pedidos paginados
function cargarPaginaCocina() {
    const selectMesa = document.getElementById('filtroMesaSelect');
    if (!selectMesa) return;
    const numeroMesa = selectMesa.value;

    let url = `/api/cocina/paginados?page=${cocinaCurrentPage}&size=${cocinaPageSize}`;
    if (cocinaSoloUrgentes) {
        url += `&urgentes=true`;
    } else {
        url += `&estado=${cocinaFiltroEstado}`;
    }
    if (numeroMesa !== "") {
        url += `&mesa=${numeroMesa}`;
    }

    fetch(url)
        .then(res => res.json())
        .then(data => {
            renderizarTablaCocina(data.content);
            actualizarPaginadorCocina(data);
        })
        .catch(err => console.error("Error obteniendo pedidos:", err));

    actualizarBadgeUrgentes();
}

// 3. Pintar la tabla
function renderizarTablaCocina(pedidos) {
    const tbody = document.getElementById('tablaCocinaPaginada');
    if(!tbody) return;

    tbody.innerHTML = '';
    document.getElementById('checkAll').checked = false;

    if (pedidos.length === 0) {
        const mensaje = cocinaSoloUrgentes
            ? 'No hay pedidos urgentes. ¡Cocina al día!'
            : 'No hay pedidos en esta vista.';
        tbody.innerHTML = `<tr><td colspan="7" class="text-center text-muted fs-5 py-5"><i class="bi bi-inbox fs-2 d-block mb-2"></i>${mensaje}</td></tr>`;
        return;
    }

    pedidos.forEach(p => {
        const detalle = p.detalle ? p.detalle : '<span class="text-muted">Ninguno</span>';
        const colorDetalle = p.detalle ? 'text-danger fw-bold' : '';
        const estado = p.estado || 'RECIBIDO';
        const congelado = estado === 'LISTO';
        const segundos = (p.segundosEspera === null || p.segundosEspera === undefined) ? null : p.segundosEspera;

        tbody.innerHTML += `
            <tr onclick="toggleFila(this)" style="cursor: pointer; height: 60px;" class="${claseFilaKds(segundos, congelado)}">
                <td class="text-center align-middle" onclick="event.stopPropagation()">
                    <input class="form-check-input kds-checkbox item-check" type="checkbox" value="${p.id}" onchange="verificarCheck(this)" style="width: 20px; height: 20px;">
                </td>
                <td class="text-muted fw-bold align-middle">#${p.id}</td>
                <td class="align-middle"><span class="badge bg-primary fs-6 px-3 py-2 rounded-3 shadow-sm">Mesa ${p.numeroMesa}</span></td>
                <td class="fw-bold fs-5 align-middle">${p.nombre}</td>
                <td class="${colorDetalle} align-middle">${detalle}</td>
                <td class="align-middle" onclick="event.stopPropagation()">
                    <select class="kds-estado-select kds-estado-${estado}" onchange="cambiarEstadoPedido(${p.id}, this.value)">
                        ${['RECIBIDO', 'PREPARANDO', 'LISTO'].map(e =>
                            `<option value="${e}" ${e === estado ? 'selected' : ''}>${KDS_ESTADOS[e].label}</option>`
                        ).join('')}
                    </select>
                </td>
                <td class="align-middle">
                    <span class="kds-tiempo ${claseTiempoKds(segundos)} ${congelado ? 'kds-tiempo-congelado' : ''}"
                          data-kds-timer="1"
                          data-segundos="${segundos === null ? '' : segundos}"
                          data-inicio-ms="${Date.now()}"
                          data-congelado="${congelado}">
                        ${congelado ? '<i class="bi bi-check2"></i>' : '<i class="bi bi-hourglass-split"></i>'}
                        <span class="kds-tiempo-valor">${formatearEspera(segundos)}</span>
                    </span>
                </td>
            </tr>
        `;
    });
}

// 3.1 Contador en tiempo real (verde < 15 min, amarillo 15-30 min, rojo > 30 min)
function formatearEspera(segundos) {
    if (segundos === null || segundos === undefined) return '--:--';
    const total = Math.max(0, Math.floor(segundos));
    const horas = Math.floor(total / 3600);
    const minutos = Math.floor((total % 3600) / 60);
    const segs = total % 60;

    if (horas > 0) return `${horas}h ${String(minutos).padStart(2, '0')}m`;
    return `${String(minutos).padStart(2, '0')}:${String(segs).padStart(2, '0')}`;
}

function claseTiempoKds(segundos) {
    if (segundos === null || segundos === undefined) return 'kds-tiempo-sin-dato';
    if (segundos >= KDS_SEG_CRITICO) return 'kds-tiempo-rojo';
    if (segundos >= KDS_SEG_ALERTA) return 'kds-tiempo-amarillo';
    return 'kds-tiempo-verde';
}

function claseFilaKds(segundos, congelado) {
    if (congelado || segundos === null || segundos === undefined) return '';
    if (segundos >= KDS_SEG_CRITICO) return 'kds-fila-critica';
    if (segundos >= KDS_SEG_ALERTA) return 'kds-fila-alerta';
    return '';
}

let cocinaTicks = 0;

function iniciarContadoresKds() {
    clearInterval(cocinaIntervaloTimers);
    cocinaTicks = 0;
    cocinaIntervaloTimers = setInterval(actualizarContadoresKds, 1000);
}

function actualizarContadoresKds() {
    const tbody = document.getElementById('tablaCocinaPaginada');
    if (!tbody) {
        // El cocinero navegó a otra vista: detenemos el contador
        clearInterval(cocinaIntervaloTimers);
        cocinaIntervaloTimers = null;
        return;
    }

    // Cada 30s refrescamos el conteo de urgentes (pedidos que acaban de cruzar el umbral)
    if (++cocinaTicks % 30 === 0) actualizarBadgeUrgentes();

    tbody.querySelectorAll('[data-kds-timer]').forEach(span => {
        if (span.dataset.segundos === '' || span.dataset.congelado === 'true') return;

        const base = parseInt(span.dataset.segundos, 10);
        const transcurrido = Math.floor((Date.now() - parseInt(span.dataset.inicioMs, 10)) / 1000);
        const segundos = base + transcurrido;

        span.querySelector('.kds-tiempo-valor').textContent = formatearEspera(segundos);

        const clase = claseTiempoKds(segundos);
        if (!span.classList.contains(clase)) {
            span.classList.remove('kds-tiempo-verde', 'kds-tiempo-amarillo', 'kds-tiempo-rojo', 'kds-tiempo-sin-dato');
            span.classList.add(clase);

            const fila = span.closest('tr');
            fila.classList.remove('kds-fila-alerta', 'kds-fila-critica');
            const claseFila = claseFilaKds(segundos, false);
            if (claseFila) fila.classList.add(claseFila);
        }
    });
}

// 3.2 Cambio de estado de un solo platillo
function cambiarEstadoPedido(id, estado) {
    fetch(`/cocina/${id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ estado: estado })
    }).then(res => {
        if (!res.ok) throw new Error('Error al actualizar el estado');
        if (typeof Swal !== 'undefined') {
            Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: `Pedido #${id}: ${KDS_ESTADOS[estado].label}`, showConfirmButton: false, timer: 1200 });
        }
        cargarPaginaCocina();
    }).catch(err => {
        console.error(err);
        cargarPaginaCocina();
    });
}

// 3.3 Contador de urgentes del filtro
function actualizarBadgeUrgentes() {
    fetch('/api/cocina/urgentes/count')
        .then(res => res.json())
        .then(data => {
            const badge = document.getElementById('badgeUrgentes');
            if (!badge) return;
            if (data.total > 0) {
                badge.textContent = data.total;
                badge.style.display = 'inline-block';
            } else {
                badge.style.display = 'none';
            }
        })
        .catch(() => {});
}

// 4. Cambiar Filtros y Páginas
function aplicarFiltroEstado(estado) {
    cocinaFiltroEstado = estado;
    cocinaSoloUrgentes = false;
    cocinaCurrentPage = 0;
    pintarFiltrosKds();
    cargarPaginaCocina();
}

function aplicarFiltroUrgentes() {
    cocinaSoloUrgentes = !cocinaSoloUrgentes;
    cocinaCurrentPage = 0;
    pintarFiltrosKds();
    cargarPaginaCocina();
}

// Resalta el filtro activo y ajusta el botón de acción masiva
function pintarFiltrosKds() {
    const botones = {
        RECIBIDO: document.getElementById('btnRecibido'),
        PREPARANDO: document.getElementById('btnPreparando'),
        LISTO: document.getElementById('btnListo')
    };
    const btnUrgentes = document.getElementById('btnUrgentes');
    const btnAccion = document.getElementById('btnAccionMasiva');
    if (!btnAccion) return;

    Object.keys(botones).forEach(estado => {
        const activo = !cocinaSoloUrgentes && cocinaFiltroEstado === estado;
        botones[estado].className = activo
            ? 'btn btn-dark px-4 fw-bold shadow-sm'
            : 'btn btn-outline-secondary px-4 fw-bold';
    });

    btnUrgentes.className = cocinaSoloUrgentes
        ? 'btn btn-danger px-4 fw-bold shadow-sm'
        : 'btn btn-outline-danger px-4 fw-bold';

    if (cocinaSoloUrgentes) {
        // En urgentes conviven RECIBIDO y PREPARANDO: la acción útil es cerrarlos
        btnAccion.className = KDS_ESTADOS.PREPARANDO.claseBoton;
        btnAccion.innerHTML = KDS_ESTADOS.PREPARANDO.accion;
    } else {
        const config = KDS_ESTADOS[cocinaFiltroEstado];
        btnAccion.className = config.claseBoton;
        btnAccion.innerHTML = config.accion;
    }
}

function aplicarFiltroMesa() {
    cocinaCurrentPage = 0;
    cargarPaginaCocina();
}

function cambiarPagina(delta) {
    const nuevaPagina = cocinaCurrentPage + delta;
    if (nuevaPagina >= 0 && nuevaPagina < cocinaTotalPages) {
        cocinaCurrentPage = nuevaPagina;
        cargarPaginaCocina();
    }
}

function actualizarPaginadorCocina(data) {
    cocinaTotalPages = data.totalPages || 1;
    document.getElementById('lblPaginaActual').innerText = data.number + 1;
    document.getElementById('lblTotalPaginas').innerText = cocinaTotalPages;
    document.getElementById('btnPrev').disabled = data.first;
    document.getElementById('btnNext').disabled = data.last;
}

// 5. Selección y Envío Masivo
function toggleAll(source) {
    document.querySelectorAll('.item-check').forEach(cb => {
        cb.checked = source.checked;
        verificarCheck(cb);
    });
}

function toggleFila(tr) {
    const cb = tr.querySelector('.item-check');
    cb.checked = !cb.checked;
    verificarCheck(cb);
}

function verificarCheck(cb) {
    const tr = cb.closest('tr');
    if (cb.checked) {
        tr.style.backgroundColor = '#e0f2fe';
    } else {
        tr.style.backgroundColor = '';
    }
}

function procesarSeleccionados() {
    const seleccionados = Array.from(document.querySelectorAll('.item-check:checked')).map(cb => parseInt(cb.value));

    if (seleccionados.length === 0) {
        if(typeof Swal !== 'undefined') {
            Swal.fire({ icon: 'warning', title: 'Atención', text: 'Selecciona al menos un pedido.', confirmButtonColor: '#1a2b4c' });
        } else {
            alert('Selecciona al menos un pedido.');
        }
        return;
    }

    const nuevoEstado = cocinaSoloUrgentes
        ? 'LISTO'
        : KDS_ESTADOS[cocinaFiltroEstado].siguiente;

    fetch('/api/cocina/estado-masivo', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ ids: seleccionados, estado: nuevoEstado })
    })
        .then(res => {
            if (res.ok) {
                if(typeof Swal !== 'undefined') {
                    Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: `Marcados como ${KDS_ESTADOS[nuevoEstado].label}`, showConfirmButton: false, timer: 1500 });
                }
                cargarPaginaCocina();
            }
        });
}