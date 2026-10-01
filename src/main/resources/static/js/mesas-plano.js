let mesasGlobal = [];
let historial = [];
let pasoActual = -1;
let arrastrandoId = null;
let offsetX = 0;
let offsetY = 0;

// --- LÓGICA VISTA MOZO ---
function cargarMesasMozo() {
    fetch('/api/mesas-restaurante')
        .then(res => res.json())
        .then(mesas => {
            const plano = document.getElementById('planoMozo');
            if(!plano) return;
            plano.innerHTML = '';

            mesas.forEach(mesa => {
                const btn = document.createElement('button');
                btn.className = 'btn btn-light shadow-sm text-center fw-bold d-flex justify-content-center align-items-center transition-hover';
                btn.style.position = 'absolute';
                btn.style.left = mesa.posicionX + 'px';
                btn.style.top = mesa.posicionY + 'px';
                btn.style.width = (mesa.ancho || 100) + 'px';
                btn.style.height = (mesa.alto || 100) + 'px';
                btn.style.border = '2px solid #d97757';
                btn.style.borderRadius = '15px';
                btn.style.color = '#722F37';
                btn.innerText = mesa.nombre;

                btn.onclick = () => window.location.href = `/mesa-atencion/${mesa.id}`;
                plano.appendChild(btn);
            });
        });
}

// --- LÓGICA VISTA ADMIN ---
function cargarMesasAdmin() {
    fetch('/api/mesas-restaurante')
        .then(res => res.json())
        .then(mesas => {
            mesasGlobal = mesas.map(m => ({...m, ancho: m.ancho || 100, alto: m.alto || 100}));
            historial = [JSON.parse(JSON.stringify(mesasGlobal))];
            pasoActual = 0;
            renderizarPlanoAdmin();
        });
}

function renderizarPlanoAdmin() {
    const plano = document.getElementById('planoRestaurante');
    if(!plano) return;
    plano.innerHTML = '';
    mesasGlobal.forEach(mesa => dibujarMesaAdmin(mesa));
    actualizarBotonesHistorial();
}

function actualizarBotonesHistorial() {
    const btnUndo = document.getElementById('btnUndo');
    const btnRedo = document.getElementById('btnRedo');
    if(btnUndo) btnUndo.disabled = pasoActual <= 0;
    if(btnRedo) btnRedo.disabled = pasoActual >= historial.length - 1;
}

function dibujarMesaAdmin(mesa) {
    const plano = document.getElementById('planoRestaurante');
    if(!plano) return;

    const div = document.createElement('div');
    div.id = 'mesa-' + mesa.id;
    div.className = 'mesa-admin shadow-sm text-center fw-bold d-flex flex-column justify-content-center align-items-center';
    div.style.position = 'absolute';
    div.style.left = mesa.posicionX + 'px';
    div.style.top = mesa.posicionY + 'px';
    div.style.width = mesa.ancho + 'px';
    div.style.height = mesa.alto + 'px';
    div.style.backgroundColor = '#fff';
    div.style.border = '2px solid #722F37';
    div.style.borderRadius = '15px';
    div.style.cursor = 'grab';
    div.style.userSelect = 'none';
    div.style.resize = 'both'; // Permite redimensionar como en Word
    div.style.overflow = 'hidden';

    div.innerHTML = `
        <span>${mesa.nombre}</span>
        <button class="btn btn-sm btn-danger mt-1 p-0 px-2" style="font-size:0.7rem; pointer-events:auto;" onclick="eliminarMesa(${mesa.id})">Eliminar</button>
    `;

    div.addEventListener('mousedown', (e) => {
        // Evitar arrastrar si se hace clic en el botón o en la esquina de redimensionar
        const isResizeHandle = e.offsetX > div.offsetWidth - 18 && e.offsetY > div.offsetHeight - 18;
        if(e.target.tagName === 'BUTTON' || isResizeHandle) return;

        arrastrandoId = mesa.id;
        div.style.cursor = 'grabbing';
        const rect = plano.getBoundingClientRect();
        offsetX = e.clientX - rect.left - div.offsetLeft;
        offsetY = e.clientY - rect.top - div.offsetTop;
    });

    plano.appendChild(div);
}

// Escuchadores globales de arrastre y soltado
document.addEventListener('mousemove', (e) => {
    if (!arrastrandoId) return;
    const plano = document.getElementById('planoRestaurante');
    const div = document.getElementById('mesa-' + arrastrandoId);
    if (!plano || !div) return;

    const rect = plano.getBoundingClientRect();
    let newX = e.clientX - rect.left - offsetX;
    let newY = e.clientY - rect.top - offsetY;

    newX = Math.max(0, Math.min(newX, plano.clientWidth - div.offsetWidth));
    newY = Math.max(0, Math.min(newY, plano.clientHeight - div.offsetHeight));

    div.style.left = newX + 'px';
    div.style.top = newY + 'px';
});

document.addEventListener('mouseup', () => {
    // 1. Terminar arrastre
    if (arrastrandoId) {
        const div = document.getElementById('mesa-' + arrastrandoId);
        if(div) {
            div.style.cursor = 'grab';
            registrarCambioMemoria(arrastrandoId, parseInt(div.style.left), parseInt(div.style.top), div.offsetWidth, div.offsetHeight);
        }
        arrastrandoId = null;
    }

    // 2. Comprobar redimensionamiento (resize)
    const plano = document.getElementById('planoRestaurante');
    if (plano) {
        document.querySelectorAll('.mesa-admin').forEach(div => {
            const id = parseInt(div.id.split('-')[1]);
            const mesa = mesasGlobal.find(m => m.id === id);
            if (mesa && (div.offsetWidth !== mesa.ancho || div.offsetHeight !== mesa.alto)) {
                registrarCambioMemoria(id, parseInt(div.style.left), parseInt(div.style.top), div.offsetWidth, div.offsetHeight);
            }
        });
    }
});

function registrarCambioMemoria(id, x, y, ancho, alto) {
    let cambiado = false;
    mesasGlobal = mesasGlobal.map(m => {
        if (m.id === id) {
            if(m.posicionX !== x || m.posicionY !== y || m.ancho !== ancho || m.alto !== alto) cambiado = true;
            return { ...m, posicionX: x, posicionY: y, ancho: ancho, alto: alto };
        }
        return m;
    });

    if(cambiado) {
        historial = historial.slice(0, pasoActual + 1); // Borrar el futuro si sobreescribimos
        historial.push(JSON.parse(JSON.stringify(mesasGlobal)));
        pasoActual++;
        actualizarBotonesHistorial();
    }
}

// --- CONTROLES DE HISTORIAL Y GUARDADO ---

function deshacer() {
    if (pasoActual > 0) {
        pasoActual--;
        mesasGlobal = JSON.parse(JSON.stringify(historial[pasoActual]));
        renderizarPlanoAdmin();
    }
}

function rehacer() {
    if (pasoActual < historial.length - 1) {
        pasoActual++;
        mesasGlobal = JSON.parse(JSON.stringify(historial[pasoActual]));
        renderizarPlanoAdmin();
    }
}

async function restablecer() {
    const ok = await confirmarSwalPlano(
        "¿Descartar los cambios?",
        "El plano volverá a como estaba la última vez que se guardó.",
        "Sí, descartar");

    if (ok) cargarMesasAdmin();
}

async function cancelarTodo() {
    const ok = await confirmarSwalPlano(
        "¿Salir sin guardar?",
        "Se perderá todo lo que hayas movido desde el último guardado.",
        "Sí, salir");

    if (ok) window.location.reload();
}

async function guardarPlano() {
    try {
        mostrarCargandoPlano("Guardando el plano...");

        const res = await fetch('/api/mesas-restaurante/guardar-plano', {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(mesasGlobal)
        });

        if (!res.ok) {
            throw new Error(await leerMensajeErrorPlano(res) || "No se pudo guardar el plano.");
        }

        cargarMesasAdmin(); // Reinicia el historial
        mostrarExitoPlano("Plano guardado correctamente.");
    } catch (error) {
        cerrarCargandoPlano();
        mostrarErrorPlano(error.message || "No se pudo guardar el plano.");
    }
}

function crearNuevaMesa() {
    fetch('/api/mesas-restaurante', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({})
    }).then(() => cargarMesasAdmin());
}

async function eliminarMesa(id) {
    const ok = await confirmarSwalPlano(
        "¿Eliminar la mesa?",
        "Se borra de forma permanente y no se puede deshacer.",
        "Sí, eliminar");

    if (!ok) return;

    try {
        mostrarCargandoPlano("Eliminando la mesa...");

        const res = await fetch(`/api/mesas-restaurante/${id}`, { method: 'DELETE' });
        if (!res.ok) {
            throw new Error(await leerMensajeErrorPlano(res) || "No se pudo eliminar la mesa.");
        }

        await cargarMesasAdmin();
        mostrarExitoPlano("Mesa eliminada.");
    } catch (error) {
        cerrarCargandoPlano();
        mostrarErrorPlano(error.message || "No se pudo eliminar la mesa.");
    }
}

/* ---------------------------------------------------------------------
 *  Avisos del editor de plano
 * ------------------------------------------------------------------- */

function mostrarCargandoPlano(titulo = "Procesando...") {
    Swal.fire({
        title: titulo,
        text: "Por favor espera",
        allowOutsideClick: false,
        allowEscapeKey: false,
        showConfirmButton: false,
        didOpen: () => Swal.showLoading()
    });
}

function cerrarCargandoPlano() {
    Swal.close();
}

function mostrarExitoPlano(mensaje = "Operación realizada correctamente") {
    Swal.fire({
        title: "¡Buen trabajo!",
        text: mensaje,
        icon: "success",
        timer: 1800,
        showConfirmButton: false
    });
}

function mostrarErrorPlano(mensaje = "Ocurrió un error") {
    Swal.fire({
        title: "Error",
        text: mensaje,
        icon: "error",
        confirmButtonText: "Entendido"
    });
}

async function confirmarSwalPlano(titulo, texto, confirmText = "Sí, continuar") {
    const result = await Swal.fire({
        title: titulo,
        text: texto,
        icon: "question",
        showCancelButton: true,
        confirmButtonText: confirmText,
        cancelButtonText: "Volver",
        reverseButtons: true,
        focusCancel: true
    });

    return result.isConfirmed;
}

async function leerMensajeErrorPlano(response) {
    try {
        const texto = await response.text();
        return texto || null;
    } catch {
        return null;
    }
}