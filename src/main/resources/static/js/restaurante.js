let stompClient = null;
let NUMERO_MESA = 0;
let NOMBRE_MESA = '';
let totalPrecioMesa = 0;
let pedidosConfirmados = [];

let modalMigrarInstance = null;
let mesaOrigenId = null;

// ==================== CONEXIÓN WEBSOCKET ====================
function conectarWebSocket(esCocina) {
    if (stompClient !== null && stompClient.connected) {
        stompClient.disconnect();
    }
    const socket = new SockJS('/ws');
    stompClient = Stomp.over(socket);
    stompClient.debug = null; // Oculta logs excesivos

    stompClient.connect({}, function (frame) {
        console.log("WebSocket Conectado: " + frame);

        // Recibir Nuevos Pedidos
        stompClient.subscribe('/topic/recibirPedido', function (mensaje) {
            const pedido = JSON.parse(mensaje.body);
            if (esCocina) {
                refrescarKds();
            } else {
                if (pedido.numeroMesa === NUMERO_MESA) {
                    const filaTemporal = document.querySelector(`#tablaPedidos tr.pedido:not([data-id]) input[value='${pedido.nombre}']`)?.closest('tr');
                    if (filaTemporal) filaTemporal.remove();
                    agregarPedidoMesa(pedido.nombre, pedido.detalle, pedido.id, pedido.activo, pedido.precio);
                }
            }
        });

        // Cambios de Estado (Recibido/Preparando/Listo)
        stompClient.subscribe('/topic/estadoCambiado', function (mensaje) {
            const pedidoActualizado = JSON.parse(mensaje.body);
            if (esCocina) {
                refrescarKds();
            } else {
                const fila = document.querySelector(`#tablaPedidos tr[data-id='${pedidoActualizado.id}']`);
                if (fila) {
                    const btnEditar = fila.querySelector('.btn-editar');
                    const btnEliminar = fila.querySelector('.btn-danger');
                    if (btnEditar) btnEditar.disabled = !pedidoActualizado.activo;
                    if (btnEliminar) btnEliminar.disabled = !pedidoActualizado.activo;
                    fila.dataset.activo = pedidoActualizado.activo;
                    if (!pedidoActualizado.activo) {
                        fila.classList.remove('editable-row');
                        fila.querySelector('input[name="detalle"]').setAttribute('readonly', true);
                        if (btnEditar.innerText === 'Guardar') {
                            btnEditar.innerText = 'Editar';
                            btnEditar.onclick = function() { habilitarEdicion(this); };
                        }
                    }
                }
            }
        });

        // Pedidos Eliminados
        stompClient.subscribe('/topic/pedidoEliminado', function (mensaje) {
            const idEliminado = parseInt(mensaje.body);
            if (esCocina) {
                refrescarKds();
                return;
            }
            const fila = document.querySelector(`#tablaPedidos tr[data-id="${idEliminado}"]`);
            if (fila) fila.remove();
        });

    }, function(error) {
        console.error("Error WebSocket, reconectando...", error);
        setTimeout(() => conectarWebSocket(esCocina), 5000);
    });
}

// ==================== LÓGICA DE MESA (MOZO) ====================
function initMesa() {
    const mesaDatos = document.getElementById('mesaDatos');
    if(!mesaDatos) return;
    NUMERO_MESA = parseInt(mesaDatos.getAttribute('data-numero'));
    NOMBRE_MESA = mesaDatos.getAttribute('data-nombre');
    totalPrecioMesa = 0;
    pedidosConfirmados.length = 0;

    conectarWebSocket(false);
    cargarCartaMesa();
    cargarPedidosDesdeServidor();
}

function cargarCartaMesa() {
    fetch('/admin/carta/disponibles')
        .then(response => response.json())
        .then(data => {
            const botonesCarta = document.getElementById('botonesCarta');
            if(!botonesCarta) return;
            botonesCarta.innerHTML = '';
            data.forEach(item => {
                const boton = document.createElement('a');
                boton.href = '#';
                boton.className = 'btn-mesa';
                boton.onclick = (e) => {
                    e.preventDefault();
                    agregarPedidoMesa(item.nombre, '', null, true, item.precio);
                };
                boton.textContent = item.nombre + " - S/ " + item.precio.toFixed(2);
                botonesCarta.appendChild(boton);
            });
        });
}

function cargarPedidosDesdeServidor() {
    const tabla = document.getElementById('tablaPedidos');
    if(!tabla) return;
    tabla.innerHTML = '';
    fetch(`/mesa/${NUMERO_MESA}/pedidos`)
        .then(res => res.json())
        .then(data => {
            data.forEach(p => {
                agregarPedidoMesa(p.nombre, p.detalle, p.id, p.activo, p.precio);
            });
        });
}

function agregarPedidoMesa(nombre, detalle = '', id = null, activo = true, precio = 0) {
    const tabla = document.getElementById('tablaPedidos');
    if(!tabla) return;
    if (id && document.querySelector(`#tablaPedidos tr[data-id="${id}"]`)) return;

    const fila = document.createElement('tr');
    fila.classList.add('pedido');
    if (id) fila.dataset.id = id;
    else fila.dataset.tempId = `temp-${Date.now()}`;

    fila.dataset.activo = activo;
    fila.innerHTML = `
        <td>${id ?? 'Temporal'}</td>
        <td><input type="text" name="producto" class="form-control" value="${nombre}" readonly></td>
        <td><input type="text" name="detalle" class="form-control" value="${detalle}" placeholder="Sin cebolla, etc." ${id ? 'readonly' : ''}></td>
        <td>S/ ${precio.toFixed(2)}</td>
        <td class="text-center">
            <button class="btn btn-sm btn-primary btn-editar" onclick="habilitarEdicion(this)" ${!activo ? 'disabled' : ''}>Editar</button>
            <button class="btn btn-sm btn-danger" onclick="marcarParaEliminar(this)" ${!activo ? 'disabled' : ''}>Eliminar</button>
        </td>
    `;
    tabla.appendChild(fila);

    if (id) {
        totalPrecioMesa += precio;
        document.getElementById("totalPrecio").textContent = totalPrecioMesa.toFixed(2);
        pedidosConfirmados.push({ nombre, detalle, precio, numeroMesa: NUMERO_MESA });
    }
}

function habilitarEdicion(button) {
    const fila = button.closest('tr');
    if (fila.dataset.activo === "false") {
        alert("No se puede editar un pedido en preparación.");
        return;
    }
    fila.classList.add('editable-row');
    fila.querySelector('input[name="detalle"]').removeAttribute('readonly');
    button.innerText = 'Guardar';
    button.onclick = function() { guardarEdicion(this); };
}

function guardarEdicion(button) {
    const fila = button.closest('tr');
    const id = fila.dataset.id;
    const nuevoNombre = fila.querySelector('input[name="producto"]').value;
    const nuevoDetalle = fila.querySelector('input[name="detalle"]').value;

    if (!id) {
        fila.classList.remove('editable-row');
        fila.querySelector('input[name="detalle"]').setAttribute('readonly', true);
        button.innerText = 'Editar';
        button.onclick = function() { habilitarEdicion(this); };
        return;
    }

    const pedidoObj = {
        id: parseInt(id),
        nombre: nuevoNombre,
        detalle: nuevoDetalle,
        numeroMesa: NUMERO_MESA,
        activo: fila.dataset.activo === "true"
    };

    stompClient.send("/app/actualizarPedido", {}, JSON.stringify(pedidoObj));

    fila.querySelector('input[name="detalle"]').setAttribute('readonly', true);
    fila.classList.remove('editable-row');
    button.innerText = 'Editar';
    button.onclick = function() { habilitarEdicion(this); };
}

function enviarPedidos() {
    if (!stompClient || !stompClient.connected) {
        alert("Conexión WebSocket no lista.");
        return;
    }
    const pedidos = document.querySelectorAll('.pedido');
    pedidos.forEach(pedido => {
        const id = pedido.dataset.id;
        const nombre = pedido.querySelector('input[name="producto"]').value;
        const detalle = pedido.querySelector('input[name="detalle"]').value;
        const precio = parseFloat(pedido.querySelector('td:nth-child(4)').innerText.replace('S/', '').trim());

        const pedidoObj = {
            id: id ? parseInt(id) : undefined,
            nombre,
            detalle,
            numeroMesa: NUMERO_MESA,
            precio,
            activo: pedido.dataset.activo === "true"
        };

        if (pedido.classList.contains('para-eliminar')) {
            if (id) stompClient.send("/app/eliminarPedido", {}, JSON.stringify(parseInt(id)));
            pedido.remove();
        } else if (!id) {
            stompClient.send("/app/enviarPedido", {}, JSON.stringify(pedidoObj));
        } else {
            stompClient.send("/app/actualizarPedido", {}, JSON.stringify(pedidoObj));
        }
    });
    alert("Pedidos procesados y enviados a cocina.");
}

function confirmarPago() {
    if (pedidosConfirmados.length === 0) {
        alert("No hay pedidos para confirmar.");
        return;
    }
    fetch('/ventas-restaurante/registrar', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(pedidosConfirmados)
    }).then(res => {
        if (res.ok) {
            fetch('/mesa/vaciarPedidos', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(NUMERO_MESA)
            }).then(resp => {
                if (resp.ok) {
                    alert("Pago confirmado. Se ha liberado la mesa.");
                    totalPrecioMesa = 0;
                    pedidosConfirmados.length = 0;
                    document.getElementById("totalPrecio").textContent = "0.00";
                    document.getElementById("tablaPedidos").innerHTML = "";
                }
            });
        } else {
            alert("Error al confirmar pago.");
        }
    });
}

function marcarParaEliminar(button) {
    const fila = button.closest('tr');
    fila.classList.add('para-eliminar');
    fila.style.opacity = 0.5;
    fila.querySelectorAll('button').forEach(btn => btn.disabled = true);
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

        const grid = document.getElementById('gridMesasMigrar');
        grid.innerHTML = '';

        mesas.forEach(mesa => {
            if (mesa.id == mesaOrigenId) return;

            // Como no usas un campo "estado", las mesas siempre se mostrarán disponibles por ahora
            const isOcupada = false;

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
        text: "Todos los pedidos activos se moverán a esta mesa.",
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

// Umbrales del contador de espera (deben coincidir con Cocina.MINUTOS_ALERTA / MINUTOS_CRITICO)
const KDS_SEG_ALERTA = 15 * 60;
const KDS_SEG_CRITICO = 30 * 60;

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