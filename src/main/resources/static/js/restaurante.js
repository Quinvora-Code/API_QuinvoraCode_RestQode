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
                agregarOActualizarPedidoCocina(pedido);
            } else {
                if (pedido.numeroMesa === NUMERO_MESA) {
                    const filaTemporal = document.querySelector(`#tablaPedidos tr.pedido:not([data-id]) input[value='${pedido.nombre}']`)?.closest('tr');
                    if (filaTemporal) filaTemporal.remove();
                    agregarPedidoMesa(pedido.nombre, pedido.detalle, pedido.id, pedido.activo, pedido.precio);
                }
            }
        });

        // Cambios de Estado (Recibido/Preparando)
        stompClient.subscribe('/topic/estadoCambiado', function (mensaje) {
            const pedidoActualizado = JSON.parse(mensaje.body);
            if (esCocina) {
                const fila = document.querySelector(`#tablaCocina tr[data-id="${pedidoActualizado.id}"]`);
                if (fila) {
                    const select = fila.querySelector('select[name="estado"]');
                    if (select) select.value = pedidoActualizado.activo.toString();
                    fila.dataset.activo = pedidoActualizado.activo.toString();
                }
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
            const selector = esCocina ? `#tablaCocina tr[data-id="${idEliminado}"]` : `#tablaPedidos tr[data-id="${idEliminado}"]`;
            const fila = document.querySelector(selector);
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
function initCocina() {
    conectarWebSocket(true);
}

function agregarOActualizarPedidoCocina(pedido) {
    const tbody = document.getElementById('tablaCocina');
    if(!tbody) return;
    let filaExistente = document.querySelector(`#tablaCocina tr[data-id="${pedido.id}"]`);
    if (filaExistente) {
        filaExistente.querySelector('td:nth-child(2)').innerText = pedido.nombre;
        filaExistente.querySelector('td:nth-child(3)').innerText = pedido.detalle;
        filaExistente.querySelector('td:nth-child(4)').innerText = pedido.numeroMesa;
        const select = filaExistente.querySelector('select[name="estado"]');
        if (select) select.value = pedido.activo.toString();
        filaExistente.dataset.activo = pedido.activo.toString();
    } else {
        const fila = document.createElement('tr');
        fila.setAttribute('data-id', pedido.id);
        fila.setAttribute('data-activo', pedido.activo);
        fila.innerHTML = `
            <td>${pedido.id}</td>
            <td>${pedido.nombre}</td>
            <td>${pedido.detalle}</td>
            <td>${pedido.numeroMesa}</td>
            <td>
                <select class="form-select" name="estado">
                    <option value="true" ${pedido.activo ? 'selected' : ''}>Recibido</option>
                    <option value="false" ${!pedido.activo ? 'selected' : ''}>Preparando</option>
                </select>
            </td>
        `;
        tbody.appendChild(fila);
    }
}

function guardarCambiosCocina() {
    document.querySelectorAll("#tablaCocina tr").forEach(tr => {
        const id = tr.getAttribute("data-id");
        const selectEstado = tr.querySelector("select[name=estado]");
        if(!selectEstado) return;
        const estadoSeleccionado = selectEstado.value === "true";
        const estadoActual = tr.dataset.activo === "true";

        if (estadoSeleccionado !== estadoActual) {
            fetch(`/cocina/${id}`, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ activo: estadoSeleccionado })
            }).then(response => {
                if (response.ok) {
                    tr.dataset.activo = estadoSeleccionado.toString();
                }
            });
        }
    });
    alert("Cambios de estado de cocina actualizados en el sistema.");
}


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



// Variables globales para KDS
let cocinaCurrentPage = 0;
const cocinaPageSize = 8;
let cocinaTotalPages = 1;
let cocinaEstadoActivo = true; // true = Pendientes

// Función de arranque (Llamada por la imagen invisible del HTML)
function initCocinaKDS() {
    cocinaCurrentPage = 0;
    cocinaEstadoActivo = true;
    cargarMesasEnSelect();
    cargarPaginaCocina();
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
    const numeroMesa = document.getElementById('filtroMesaSelect').value;

    let url = `/api/cocina/paginados?page=${cocinaCurrentPage}&size=${cocinaPageSize}&activo=${cocinaEstadoActivo}`;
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
}

// 3. Pintar la tabla
function renderizarTablaCocina(pedidos) {
    const tbody = document.getElementById('tablaCocinaPaginada');
    if(!tbody) return;

    tbody.innerHTML = '';
    document.getElementById('checkAll').checked = false;

    if (pedidos.length === 0) {
        tbody.innerHTML = `<tr><td colspan="5" class="text-center text-muted fs-5 py-5"><i class="bi bi-inbox fs-2 d-block mb-2"></i>No hay pedidos en esta vista.</td></tr>`;
        return;
    }

    pedidos.forEach(p => {
        const detalle = p.detalle ? p.detalle : '<span class="text-muted">Ninguno</span>';
        const colorDetalle = p.detalle ? 'text-danger fw-bold' : '';

        tbody.innerHTML += `
            <tr onclick="toggleFila(this)" style="cursor: pointer; height: 60px;">
                <td class="text-center align-middle" onclick="event.stopPropagation()">
                    <input class="form-check-input kds-checkbox item-check" type="checkbox" value="${p.id}" onchange="verificarCheck(this)" style="width: 20px; height: 20px;">
                </td>
                <td class="text-muted fw-bold align-middle">#${p.id}</td>
                <td class="align-middle"><span class="badge bg-primary fs-6 px-3 py-2 rounded-3 shadow-sm">Mesa ${p.numeroMesa}</span></td>
                <td class="fw-bold fs-5 align-middle">${p.nombre}</td>
                <td class="${colorDetalle} align-middle">${detalle}</td>
            </tr>
        `;
    });
}

// 4. Cambiar Filtros y Páginas
function aplicarFiltroEstado(esActivo) {
    cocinaEstadoActivo = esActivo;

    const btnPendientes = document.getElementById('btnPendientes');
    const btnPreparados = document.getElementById('btnPreparados');
    const btnAccion = document.getElementById('btnAccionMasiva');

    if (esActivo) {
        btnPendientes.className = 'btn btn-dark px-4 fw-bold shadow-sm';
        btnPreparados.className = 'btn btn-outline-secondary px-4 fw-bold';
        btnAccion.className = 'btn btn-success btn-lg fw-bold px-4 shadow-sm';
        btnAccion.innerHTML = '<i class="bi bi-check2-all me-2"></i>Marcar Seleccionados como LISTOS';
    } else {
        btnPreparados.className = 'btn btn-dark px-4 fw-bold shadow-sm';
        btnPendientes.className = 'btn btn-outline-secondary px-4 fw-bold';
        btnAccion.className = 'btn btn-warning btn-lg fw-bold px-4 shadow-sm text-dark';
        btnAccion.innerHTML = '<i class="bi bi-arrow-counterclockwise me-2"></i>Devolver a PENDIENTES';
    }

    cocinaCurrentPage = 0;
    cargarPaginaCocina();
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

    const nuevoEstado = !cocinaEstadoActivo;

    fetch('/api/cocina/estado-masivo', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ ids: seleccionados, activo: nuevoEstado })
    })
        .then(res => {
            if (res.ok) {
                if(typeof Swal !== 'undefined') {
                    Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: 'Actualizado', showConfirmButton: false, timer: 1500 });
                }
                cargarPaginaCocina();
            }
        });
}