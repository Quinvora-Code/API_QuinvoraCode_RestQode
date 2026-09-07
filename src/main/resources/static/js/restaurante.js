let stompClient = null;
let NUMERO_MESA = 0;
let NOMBRE_MESA = '';
let totalPrecioMesa = 0;
let pedidosConfirmados = [];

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