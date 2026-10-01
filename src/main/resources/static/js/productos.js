let productosCrud = [];          // solo la pagina visible
let modalProducto = null;
let modalCategoria = null;
let categoriasCrud = [];
let guardandoProducto = false;
let paginadorProductos = null;

function initProductos() {
    const modalElement = document.getElementById('modalProducto');
    const modalCategoriaElement = document.getElementById('modalCategoria');
    if (!modalElement) return;

    modalProducto = new bootstrap.Modal(modalElement);
    modalCategoria = modalCategoriaElement ? new bootstrap.Modal(modalCategoriaElement) : null;

    cargarCategorias();
    cargarUnidadesProducto();
    initTablaProductos();
    initEventosProducto();
	actualizarBotonLimpiarBuscadorProducto();
}

function initEventosProducto() {
	document.getElementById("buscadorProducto")
	    ?.addEventListener("input", () => {
	        buscarProductosEnServidor();
	        actualizarBotonLimpiarBuscadorProducto();
	    });
		document.getElementById("nombre")
		    ?.addEventListener("input", () => {
		        validarCampo("nombre");
		        validarNombreDuplicadoEnTiempoReal();
		    });

    document.getElementById("descripcion")
        ?.addEventListener("input", () => validarCampo("descripcion"));

    document.getElementById("categoria")
        ?.addEventListener("change", () => validarCampo("categoria"));

    document.getElementById("unidad")
        ?.addEventListener("input", () => validarCampo("unidad"));

    document.getElementById("stockMinimo")
        ?.addEventListener("input", () => validarCampo("stockMinimo"));

    document.getElementById("activo")
        ?.addEventListener("change", () => validarCampo("activo"));
		
		document.getElementById("categoriaBusqueda")
		    ?.addEventListener("input", () => {
		        actualizarBotonLimpiarBusquedaCategoria();
		        mostrarDropdownCategorias();
		        validarCampo("categoria");
		    });

		document.getElementById("categoriaBusqueda")
		    ?.addEventListener("focus", () => {
		        mostrarDropdownCategorias();
		    });

		document.getElementById("btnAgregarCategoria")
		    ?.addEventListener("click", () => abrirModalCategoria());

		document.getElementById("btnEditarCategoria")
		    ?.addEventListener("click", () => {
		        const id = document.getElementById("categoria")?.value;
		        const categoria = categoriasCrud.find(c => String(c.id) === String(id));
		        if (categoria) abrirModalCategoria(categoria);
		    });

		document.getElementById("btnGuardarCategoria")
		    ?.addEventListener("click", guardarCategoria);

		document.addEventListener("click", function(e) {
		    const chipButton = e.target.closest(".selected-category-chip button");
		    if (chipButton) {
		        e.preventDefault();
		        e.stopPropagation();
		        limpiarBusquedaCategoria();
		        return;
		    }

		    const wrapper = document.querySelector(".category-search-wrapper");
		    const dropdown = document.getElementById("categoriaDropdown");

		    if (!wrapper || !dropdown) return;

		    if (!wrapper.contains(e.target)) {
		        dropdown.classList.add("d-none");
		    }
		});
}


function validarNombreDuplicadoEnTiempoReal() {
    const input = document.getElementById("nombre");
    if (!input) return;

    const nombre = sanitizarTexto(input.value);
    const nombreNormalizado = normalizarTexto(nombre);
    const idActual = String(document.getElementById("productoId").value || "");

    if (!nombreNormalizado) return;

    // El listado esta paginado: la verificacion se hace contra toda la tabla en el servidor
    verificarNombreDuplicado(nombre, idActual).then(duplicado => {
        if (duplicado) {
            mostrarErrorCampo("nombre", "Ya existe un producto registrado con ese nombre.");
        } else if (validarCampo("nombre")) {
            mostrarCampoValido("nombre");
        }
    });

    return true;
}

async function verificarNombreDuplicado(nombre, idActual) {
    const limpio = (nombre || "").trim();
    if (!limpio) return false;

    try {
        let url = `/api/productos/existe-nombre?nombre=${encodeURIComponent(limpio)}`;
        if (idActual) url += `&id=${idActual}`;

        const res = await fetch(url);
        if (!res.ok) return false;

        const data = await res.json();
        return data.duplicado === true;
    } catch (error) {
        console.error("No se pudo verificar el nombre:", error);
        return false;
    }
}

function initTablaProductos() {
    paginadorProductos = TablaPaginada.crear({
        tabla: 'tablaProductosCrud',
        etiqueta: 'productos',
        mensajeVacio: 'No hay productos que coincidan con la búsqueda.',
        iconoVacio: 'bi-box-seam',
        url: ({ page, size, busqueda }) =>
            `/api/productos/paginado?page=${page}&size=${size}&busqueda=${busqueda}`,
        render: filaProducto,
        onDatos: (data) => { productosCrud = data.content || []; }
    });

    paginadorProductos.cargar();
}

/** Recarga manteniendo la página actual (tras guardar o cambiar estado). */
async function cargarProductosCrud() {
    if (paginadorProductos) await paginadorProductos.recargar();
}

const buscarProductosEnServidor = conRetardo(() => {
    const texto = document.getElementById("buscadorProducto")?.value || "";
    paginadorProductos?.buscar(texto);
});

function filaProducto(p) {
    const producto = {
        id: p.id,
        nombre: p.nombre,
        descripcion: p.descripcion,
        unidadMedida: p.unidadMedida,
        precioActual: p.precioActual,
        stockMinimo: p.stockMinimo,
        activo: p.activo,
        categoria: p.categoriaId ? { id: p.categoriaId, nombre: p.categoriaNombre } : null
    };

    return `
        <tr class="row-soft-enter">
            <td>${p.id}</td>
            <td title="${escapeHtml(p.categoriaNombre || "")}">${escapeHtml(p.categoriaNombre || "")}</td>
            <td class="fw-semibold" title="${escapeHtml(p.nombre || "")}">${escapeHtml(p.nombre || "")}</td>
            <td title="${escapeHtml(p.descripcion || "")}">${escapeHtml(p.descripcion || "")}</td>
            <td>${escapeHtml(p.unidadMedida || "")}</td>
            <td>${formatearMoneda(p.precioActual)}</td>
            <td>${p.stockMinimo ?? 0}</td>
            <td class="td-ancho-auto">
                ${p.activo
                    ? '<span class="badge badge-soft-success">Activo</span>'
                    : '<span class="badge badge-soft-danger">Inactivo</span>'}
            </td>
            <td class="td-acciones">
                <div class="d-flex justify-content-center gap-2">
                    <button class="btn btn-sm btn-warning" onclick='editarProducto(${JSON.stringify(producto)})'>✏️</button>
                    <button class="btn btn-sm btn-outline-secondary" title="Historial de precios"
                            onclick='verHistorialPrecios(${p.id}, ${JSON.stringify(p.nombre || "")})'>
                        <i class="bi bi-graph-up"></i>
                    </button>
                    <button
                        class="btn btn-sm ${p.activo ? "btn-danger" : "btn-success"}"
                        onclick='toggleActivo(${p.id}, ${!!p.activo})'>
                        ${p.activo ? "Desactivar" : "Activar"}
                    </button>
                </div>
            </td>
        </tr>
    `;
}

function filtrarProductos() {
    buscarProductosEnServidor();
}

function abrirModal() {
	
	const banner = document.getElementById("productoSuccessBanner");
	if (banner) banner.classList.add("d-none");
    limpiarFormularioProducto();
    limpiarErroresProducto();
    ocultarAlertaFormulario();
    modalProducto.show();
}

function formatearMoneda(valor) {
    const numero = Number(valor || 0);
    return `S/ ${numero.toFixed(2)}`;
}

function editarProducto(p) {
    limpiarErroresProducto();
    ocultarAlertaFormulario();

    const productoId = document.getElementById("productoId");
    const nombre = document.getElementById("nombre");
    const descripcion = document.getElementById("descripcion");
    const categoria = document.getElementById("categoria");
    const categoriaBusqueda = document.getElementById("categoriaBusqueda");
    const unidad = document.getElementById("unidad");
    const stockMinimo = document.getElementById("stockMinimo");
    const activo = document.getElementById("activo");
    const precioActual = document.getElementById("precioActual");

    if (productoId) productoId.value = p.id || "";
    if (nombre) nombre.value = p.nombre || "";
    if (descripcion) descripcion.value = p.descripcion || "";
    if (categoria) categoria.value = p.categoria?.id || "";
    if (categoriaBusqueda) categoriaBusqueda.value = p.categoria?.nombre || "";
    if (unidad) unidad.value = p.unidadMedida || "";
    if (stockMinimo) stockMinimo.value = p.stockMinimo ?? "";
    if (activo) activo.value = String(p.activo);
    if (precioActual) precioActual.value = p.precioActual ?? "";

    const visual = document.getElementById("categoriaSeleccionadaVisual");
    if (visual && p.categoria?.nombre) {
        visual.innerHTML = `
            <div class="selected-category-chip">
                <i class="bi bi-tag"></i>
                <span>${escapeHtml(p.categoria.nombre)}</span>
                <button type="button" onclick="limpiarBusquedaCategoria()" aria-label="Quitar categoría">
                    <i class="bi bi-x-lg"></i>
                </button>
            </div>
        `;
    }

    actualizarBotonLimpiarBusquedaCategoria();
    modalProducto.show();
}

function limpiarFormularioProducto() {
    const productoId = document.getElementById("productoId");
    const nombre = document.getElementById("nombre");
    const descripcion = document.getElementById("descripcion");
    const categoria = document.getElementById("categoria");
    const categoriaBusqueda = document.getElementById("categoriaBusqueda");
    const categoriaSeleccionadaVisual = document.getElementById("categoriaSeleccionadaVisual");
    const unidad = document.getElementById("unidad");
    const stockMinimo = document.getElementById("stockMinimo");
    const activo = document.getElementById("activo");
    const precioActual = document.getElementById("precioActual");

    if (productoId) productoId.value = "";
    if (nombre) nombre.value = "";
    if (descripcion) descripcion.value = "";
    if (categoria) categoria.value = "";
    if (categoriaBusqueda) categoriaBusqueda.value = "";
    if (categoriaSeleccionadaVisual) categoriaSeleccionadaVisual.innerHTML = "";
    if (unidad) unidad.value = "";
    if (stockMinimo) stockMinimo.value = "";
    if (activo) activo.value = "true";
    if (precioActual) precioActual.value = "";

    actualizarBotonLimpiarBusquedaCategoria();
}

function limpiarErroresProducto() {
    ["nombre", "descripcion", "categoria", "unidad", "precioActual", "stockMinimo", "activo"].forEach(id => {
        const el = document.getElementById(id);
        if (!el) return;
        el.classList.remove("is-invalid", "is-valid", "input-valid-soft", "input-invalid-soft");

        const feedback = el.parentElement.querySelector(".invalid-feedback");
        if (feedback) feedback.textContent = "";
    });
}

function mostrarErrorCampo(id, mensaje) {
    if (id === "categoria") {
        const input = document.getElementById("categoriaBusqueda");
        const error = document.getElementById("categoriaError");

        if (input) {
            input.classList.remove("is-valid", "input-valid-soft");
            input.classList.add("is-invalid", "input-invalid-soft");
        }

        if (error) error.textContent = mensaje;
        return;
    }

    const el = document.getElementById(id);
    if (!el) return;

    el.classList.remove("is-valid", "input-valid-soft");
    el.classList.add("is-invalid", "input-invalid-soft");

    const feedback = el.parentElement.querySelector(".invalid-feedback");
    if (feedback) feedback.textContent = mensaje;
}

function mostrarCampoValido(id) {
    if (id === "categoria") {
        const input = document.getElementById("categoriaBusqueda");
        const error = document.getElementById("categoriaError");

        if (input) {
            input.classList.remove("is-invalid", "input-invalid-soft");
            input.classList.add("is-valid", "input-valid-soft");
        }

        if (error) error.textContent = "";
        return;
    }

    const el = document.getElementById(id);
    if (!el) return;

    el.classList.remove("is-invalid", "input-invalid-soft");
    el.classList.add("is-valid", "input-valid-soft");
}

function mostrarAlertaFormulario(mensaje) {
    const alert = document.getElementById("productoFormAlert");
    if (!alert) return;

    alert.textContent = mensaje;
    alert.classList.remove("d-none");
    alert.classList.add("fade-slide-in");
}

function ocultarAlertaFormulario() {
    const alert = document.getElementById("productoFormAlert");
    if (!alert) return;

    alert.textContent = "";
    alert.classList.add("d-none");
    alert.classList.remove("fade-slide-in");
}

function validarCampo(id) {
    const valor = obtenerDatosFormularioProducto()[id];
    let mensaje = "";

    if (id === "nombre") {
        if (!valor) mensaje = "El nombre es obligatorio.";
        else if (valor.length < 2) mensaje = "Debe tener al menos 2 caracteres.";
        else if (valor.length > 80) mensaje = "No debe superar 80 caracteres.";
        else if (!/^[A-Za-zÁÉÍÓÚáéíóúÑñ0-9().,\-\/ ]+$/.test(valor)) {
            mensaje = "Contiene caracteres no permitidos.";
        }
    }

    if (id === "descripcion") {
        if (valor && valor.length > 180) mensaje = "No debe superar 180 caracteres.";
    }

	if (id === "categoria") {
	    const categoriaId = document.getElementById("categoria")?.value || "";
	    if (!categoriaId) mensaje = "Selecciona una categoría.";
	}

    if (id === "unidad") {
        if (!valor) mensaje = "La unidad es obligatoria.";
        else if (valor.length < 1) mensaje = "Ingresa una unidad válida.";
        else if (valor.length > 20) mensaje = "No debe superar 20 caracteres.";
        else if (!/^[A-Za-zÁÉÍÓÚáéíóúÑñ0-9 ]+$/.test(valor)) {
            mensaje = "Solo letras, números y espacios.";
        }
    }
	
	if (id === "precioActual") {
	    if (valor === "" || valor === null || valor === undefined) {
	        mensaje = "El precio es obligatorio.";
	    } else if (isNaN(valor)) {
	        mensaje = "Debe ser un número válido.";
	    } else if (Number(valor) < 0) {
	        mensaje = "No puede ser negativo.";
	    } else if (Number(valor) > 999999.99) {
	        mensaje = "El precio es demasiado alto.";
	    }
	}

    if (id === "stockMinimo") {
        if (valor === "" || valor === null || valor === undefined) {
            mensaje = "El stock mínimo es obligatorio.";
        } else if (isNaN(valor)) {
            mensaje = "Debe ser un número válido.";
        } else if (Number(valor) < 0) {
            mensaje = "No puede ser negativo.";
        } else if (Number(valor) > 999999.99) {
            mensaje = "El valor es demasiado alto.";
        }
    }

    if (mensaje) {
        mostrarErrorCampo(id, mensaje);
        return false;
    }

    mostrarCampoValido(id);
    return true;
}

function actualizarBotonLimpiarBusquedaCategoria() {
    const input = document.getElementById("categoriaBusqueda");
    const btn = document.getElementById("limpiarBusquedaCategoria");
    if (!input || !btn) return;

    btn.classList.toggle("d-none", !input.value.trim());
}

function limpiarBusquedaCategoria() {
    const input = document.getElementById("categoriaBusqueda");
    const hidden = document.getElementById("categoria");
    const visual = document.getElementById("categoriaSeleccionadaVisual");
    const dropdown = document.getElementById("categoriaDropdown");

    if (input) input.value = "";
    if (hidden) hidden.value = "";
    if (visual) visual.innerHTML = "";
    if (dropdown) dropdown.classList.add("d-none");

    actualizarBotonLimpiarBusquedaCategoria();
    actualizarBotonEditarCategoria();
    limpiarErrorCategoriaVisual();
    input?.focus();
}

function mostrarDropdownCategorias() {
    const input = document.getElementById("categoriaBusqueda");
    const dropdown = document.getElementById("categoriaDropdown");
    if (!input || !dropdown) return;

    const texto = normalizarTexto(input.value || "");

    const categoriasFiltradas = [...categoriasCrud]
        .filter(c => normalizarTexto(c.nombre || "").includes(texto))
        .sort((a, b) => Number(b.activo === false) - Number(a.activo === false));

    if (categoriasFiltradas.length === 0) {
        dropdown.innerHTML = `<div class="category-empty">No se encontraron categorías.</div>`;
        dropdown.classList.remove("d-none");
        return;
    }

    dropdown.innerHTML = categoriasFiltradas.map(c => {
        const inactiva = c.activo === false;
        const contenido = `
            <span class="${inactiva ? 'category-name-inactive' : ''}">${escapeHtml(c.nombre)}</span>
            ${inactiva ? `<button type="button" class="category-activate-btn" onclick="event.stopPropagation(); activarCategoriaDesdeDropdown(${c.id});">Activar</button>` : ''}
        `;

        return `
            <div class="category-option ${inactiva ? 'category-option-inactive' : ''} ${inactiva ? '' : 'cursor-pointer'}" ${inactiva ? '' : `onclick="seleccionarCategoria(${c.id})"`}>
                ${contenido}
            </div>
        `;
    }).join("");

    dropdown.classList.remove("d-none");
}

async function activarCategoriaDesdeDropdown(id) {
    const categoria = categoriasCrud.find(c => String(c.id) === String(id));
    if (!categoria) return;

    try {
        const res = await fetch(`/api/categorias/${id}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                nombre: categoria.nombre,
                descripcion: categoria.descripcion || "",
                activo: true
            })
        });

        if (!res.ok) {
            const texto = await res.text();
            throw new Error(texto || 'No se pudo activar la categoría.');
        }

        await cargarCategorias();
        const input = document.getElementById('categoriaBusqueda');
        if (input) input.value = categoria.nombre;
        seleccionarCategoria(id);
        mostrarToast('Categoría activada correctamente.', 'success');
    } catch (error) {
        console.error('Error activando categoría:', error);
        mostrarToast('No se pudo activar la categoría.', 'danger');
    }
}

function seleccionarCategoria(id) {
    const categoria = categoriasCrud.find(c => String(c.id) === String(id));
    if (!categoria) return;

    const hidden = document.getElementById("categoria");
    const input = document.getElementById("categoriaBusqueda");
    const visual = document.getElementById("categoriaSeleccionadaVisual");
    const dropdown = document.getElementById("categoriaDropdown");

    if (hidden) hidden.value = categoria.id;
    if (input) input.value = categoria.nombre;

    if (visual) {
        visual.innerHTML = `
            <div class="selected-category-chip">
                <i class="bi bi-tag"></i>
                <span>${escapeHtml(categoria.nombre)}</span>
                <button type="button" onclick="limpiarBusquedaCategoria()" aria-label="Quitar categoría">
                    <i class="bi bi-x-lg"></i>
                </button>
            </div>
        `;
    }

    if (dropdown) dropdown.classList.add("d-none");

    actualizarBotonLimpiarBusquedaCategoria();
    actualizarBotonEditarCategoria();
    validarCampo("categoria");
}

function actualizarBotonEditarCategoria() {
    const btn = document.getElementById("btnEditarCategoria");
    const categoriaId = document.getElementById("categoria")?.value || "";
    if (!btn) return;

    const categoriaExiste = !!categoriaId && !!categoriasCrud.find(c => String(c.id) === String(categoriaId));
    btn.classList.toggle("d-none", !categoriaExiste);
}

function limpiarErrorCategoriaVisual() {
    const input = document.getElementById("categoriaBusqueda");
    const error = document.getElementById("categoriaError");

    if (input) {
        input.classList.remove("is-invalid", "input-invalid-soft", "is-valid", "input-valid-soft");
    }

    if (error) {
        error.textContent = "";
    }
}

function obtenerDatosFormularioProducto() {
    return {
        nombre: sanitizarTexto(document.getElementById("nombre")?.value),
        descripcion: sanitizarTexto(document.getElementById("descripcion")?.value),
        categoria: document.getElementById("categoria")?.value || "",
        unidad: sanitizarTexto(document.getElementById("unidad")?.value),
        precioActual: document.getElementById("precioActual")?.value,
        stockMinimo: document.getElementById("stockMinimo")?.value,
        activo: document.getElementById("activo")?.value
    };
}

function validarFormularioProducto() {
    ocultarAlertaFormulario();

    const campos = ["nombre", "descripcion", "categoria", "unidad","precioActual", "stockMinimo", "activo"];
    let esValido = true;

    campos.forEach(id => {
        if (!validarCampo(id)) esValido = false;
    });

    const datos = obtenerDatosFormularioProducto();

	const idActual = String(document.getElementById("productoId").value || "");
	const nombreNormalizado = normalizarTexto(datos.nombre || "");

	// La comprobacion definitiva de duplicados la hace el servidor al guardar

    if (!esValido && !document.querySelector("#formProducto .is-invalid")) {
        mostrarAlertaFormulario("Hay campos por corregir antes de guardar.");
    }

    return esValido;
}

async function guardarProducto() {
    if (guardandoProducto) return;

	const formularioValido = validarFormularioProducto();
	const nombreValido = validarNombreDuplicadoEnTiempoReal();

	if (!formularioValido || !nombreValido) {
	    mostrarToast("Revisa los campos marcados antes de guardar.", "warning");
	    return;
	}

    guardandoProducto = true;
    setGuardandoUI(true);

    try {
        let id = document.getElementById("productoId").value;
        let categoriaId = document.getElementById("categoria").value;

		let body = {
		    nombre: sanitizarTexto(document.getElementById("nombre").value),
		    descripcion: sanitizarTexto(document.getElementById("descripcion").value),
		    categoria: categoriaId ? { id: parseInt(categoriaId) } : null,
		    unidadMedida: sanitizarTexto(document.getElementById("unidad").value),
		    precioActual: parseFloat(document.getElementById("precioActual").value),
		    stockMinimo: parseFloat(document.getElementById("stockMinimo").value),
		    activo: document.getElementById("activo").value === "true"
		};

        let res;

        if (id) {
            res = await fetch(`/api/productos/${id}`, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(body)
            });
        } else {
            res = await fetch(`/api/productos/create`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(body)
            });
        }

        let texto = await res.text();

        if (!res.ok) {
            console.error("Error backend:", texto);

            // El servidor valida los duplicados contra toda la tabla: se muestra su mensaje
            const mensaje = (texto || "").trim() || "No se pudo guardar el producto. Verifica los datos e inténtalo nuevamente.";
            if (mensaje.toLowerCase().includes("nombre")) {
                mostrarErrorCampo("nombre", mensaje);
            }
            mostrarAlertaFormulario(mensaje);
            mostrarToast(mensaje, "danger");
            return;
        }

		modalProducto.hide();
		await cargarProductosCrud();

		mostrarSuccessBanner(
		    id ? "Producto actualizado correctamente" : "Producto registrado correctamente",
		    id
		        ? "Los cambios del producto fueron guardados correctamente."
		        : "El nuevo producto ya forma parte del catálogo."
		);

		mostrarToast(
		    id ? "Producto actualizado correctamente." : "Producto registrado correctamente.",
		    "success"
		);

		resaltarPrimeraFilaProducto();

    } catch (error) {
        console.error("Error guardando producto:", error);
        mostrarAlertaFormulario("Ocurrió un problema inesperado al guardar.");
        mostrarToast("Ocurrió un error al guardar.", "danger");
    } finally {
        guardandoProducto = false;
        setGuardandoUI(false);
    }
}

function setGuardandoUI(guardando) {
    const btn = document.getElementById("btnGuardarProducto");
    if (!btn) return;

    btn.disabled = guardando;
    btn.innerHTML = guardando ? "Guardando..." : "Guardar";
}

async function toggleActivo(id, estadoActual) {
    const accion = estadoActual ? "desactivar" : "activar";

    const confirmacion = await Swal.fire({
        title: estadoActual ? "¿Desactivar el producto?" : "¿Activar el producto?",
        text: estadoActual
            ? "Dejará de aparecer para registrar ingresos, salidas y mermas."
            : "Volverá a estar disponible en todas las pantallas.",
        icon: "question",
        showCancelButton: true,
        confirmButtonText: estadoActual ? "Sí, desactivar" : "Sí, activar",
        cancelButtonText: "Volver",
        reverseButtons: true,
        focusCancel: true
    });

    if (!confirmacion.isConfirmed) return;

    const res = await fetch(`/api/productos/${id}/toggle-activo`, {
        method: 'PATCH'
    });

    if (!res.ok) {
        mostrarToast(`No se pudo ${accion} el producto.`, "warning");
        return;
    }

    await cargarProductosCrud();
    mostrarToast(`Producto ${accion === "activar" ? "activado" : "desactivado"} correctamente.`, "success");
}

async function cargarCategorias() {
    try {
        let res = await fetch('/api/categorias');
        let data = await res.json();

        if (!res.ok || !Array.isArray(data)) {
            console.error("Error cargando categorías:", data);
            mostrarToast("No se pudieron cargar las categorías.", "warning");
            return;
        }

        categoriasCrud = data;

        let select = document.getElementById("categoria");
        if (select) {
            select.innerHTML = `<option value="">Seleccione una categoría</option>`;
            data.forEach(c => {
                const text = c.activo === false ? `${c.nombre} (inactiva)` : c.nombre;
                select.innerHTML += `<option value="${c.id}">${escapeHtml(text)}</option>`;
            });
        }

        const btnEditarCategoria = document.getElementById("btnEditarCategoria");
        const categoriaId = document.getElementById("categoria")?.value || "";
        if (btnEditarCategoria) {
            const editarVisible = !!categoriaId && !!categoriasCrud.find(c => String(c.id) === String(categoriaId));
            btnEditarCategoria.classList.toggle("d-none", !editarVisible);
        }
    } catch (error) {
        console.error("Error cargando categorías:", error);
        mostrarToast("No se pudieron cargar las categorías.", "warning");
    }
}

function abrirModalCategoria(categoria = null) {
    if (!modalCategoria) return;

    const id = categoria?.id || "";
    const nombre = categoria?.nombre || "";
    const descripcion = categoria?.descripcion || "";
    const activo = categoria?.activo !== false;

    document.getElementById("categoriaIdForm").value = id;
    document.getElementById("categoriaNombre").value = nombre;
    document.getElementById("categoriaDescripcion").value = descripcion;
    document.getElementById("categoriaActivo").value = String(activo);
    document.getElementById("categoriaNombreError").textContent = "";
    document.getElementById("categoriaNombre").classList.remove("is-invalid");

    modalCategoria.show();
}

function validarCategoriaFormulario() {
    const nombreInput = document.getElementById("categoriaNombre");
    const error = document.getElementById("categoriaNombreError");
    const nombre = sanitizarTexto(nombreInput?.value || "");
    const idActual = document.getElementById("categoriaIdForm")?.value || "";

    if (!nombre) {
        nombreInput?.classList.add("is-invalid");
        if (error) error.textContent = "El nombre es obligatorio.";
        return false;
    }

    if (nombre.length < 2 || nombre.length > 60) {
        nombreInput?.classList.add("is-invalid");
        if (error) error.textContent = "Debe tener entre 2 y 60 caracteres.";
        return false;
    }

    const yaExiste = categoriasCrud.some(c =>
        String(c.id) !== String(idActual) &&
        normalizarTexto(c.nombre || "") === normalizarTexto(nombre)
    );

    if (yaExiste) {
        nombreInput?.classList.add("is-invalid");
        if (error) error.textContent = "Ya existe una categoría con ese nombre.";
        return false;
    }

    nombreInput?.classList.remove("is-invalid");
    if (error) error.textContent = "";
    return true;
}

async function guardarCategoria() {
    if (!validarCategoriaFormulario()) return;

    const id = document.getElementById("categoriaIdForm")?.value || "";
    const payload = {
        nombre: sanitizarTexto(document.getElementById("categoriaNombre")?.value || ""),
        descripcion: sanitizarTexto(document.getElementById("categoriaDescripcion")?.value || ""),
        activo: document.getElementById("categoriaActivo")?.value === "true"
    };

    try {
        const url = id ? `/api/categorias/${id}` : "/api/categorias/create";
        const method = id ? "PUT" : "POST";

        const res = await fetch(url, {
            method,
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });

        if (!res.ok) {
            const texto = await res.text();
            throw new Error(texto || "No se pudo guardar la categoría.");
        }

        const data = await res.json();
        modalCategoria?.hide();
        await cargarCategorias();

        const categoriaSeleccionada = categoriasCrud.find(c => String(c.id) === String(data.id));
        if (categoriaSeleccionada) {
            seleccionarCategoria(categoriaSeleccionada.id);
        }

        mostrarToast(id ? "Categoría actualizada correctamente." : "Categoría creada correctamente.", "success");
    } catch (error) {
        console.error("Error guardando categoría:", error);
        const errorEl = document.getElementById("categoriaNombreError");
        if (errorEl) errorEl.textContent = "No se pudo guardar la categoría. Revisa los datos.";
        mostrarToast("No se pudo guardar la categoría.", "danger");
    }
}

function sanitizarTexto(valor) {
    return (valor || "")
        .replace(/\s+/g, " ")
        .trim();
}

function normalizarTexto(valor) {
    return sanitizarTexto(valor)
        .toLowerCase()
        .normalize("NFD")
        .replace(/[\u0300-\u036f]/g, "");
}

function escapeHtml(text) {
    return String(text)
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

function actualizarBotonLimpiarBuscadorProducto() {
    const input = document.getElementById("buscadorProducto");
    const btn = document.getElementById("limpiarBuscadorProducto");

    if (!input || !btn) return;

    btn.classList.toggle("d-none", !input.value.trim());
}

function limpiarBuscadorProducto() {
    const input = document.getElementById("buscadorProducto");
    if (!input) return;

    input.value = "";
    filtrarProductos();
    actualizarBotonLimpiarBuscadorProducto();
    input.focus();
}

function mostrarToast(mensaje, tipo = "success") {
    const container = document.getElementById("toastContainer");
    if (!container) return;

    const id = "toast-" + Date.now();

    const bgClass = {
        success: "text-bg-success",
        danger: "text-bg-danger",
        warning: "text-bg-warning",
        info: "text-bg-primary"
    }[tipo] || "text-bg-success";

    container.innerHTML += `
        <div id="${id}" class="toast align-items-center ${bgClass} border-0" role="alert">
            <div class="d-flex">
                <div class="toast-body">${escapeHtml(mensaje)}</div>
                <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast"></button>
            </div>
        </div>
    `;

    const toastEl = document.getElementById(id);
    const toast = new bootstrap.Toast(toastEl, { delay: 2600 });
    toast.show();

    toastEl.addEventListener("hidden.bs.toast", () => toastEl.remove());
}

function mostrarSuccessBanner(mensaje = "Producto guardado correctamente", detalle = "El registro se actualizó sin errores.") {
    const banner = document.getElementById("productoSuccessBanner");
    if (!banner) return;

    banner.innerHTML = `
        <div class="success-banner-content">
            <i class="bi bi-check-circle-fill"></i>
            <div>
                <div class="success-banner-title">${escapeHtml(mensaje)}</div>
                <div class="success-banner-text">${escapeHtml(detalle)}</div>
            </div>
        </div>
    `;

    banner.classList.remove("d-none");

    setTimeout(() => {
        banner.classList.add("d-none");
    }, 3200);
}

function resaltarPrimeraFilaProducto() {
    const fila = document.querySelector("#tablaProductosCrud tbody tr");
    if (!fila) return;

    fila.classList.add("table-success");

    setTimeout(() => {
        fila.classList.remove("table-success");
    }, 2200);
}

// ---------------- Unidades de medida ----------------

async function cargarUnidadesProducto() {
    const select = document.getElementById("unidad");
    if (!select) return;
    try {
        const unidades = await (await fetch("/api/unidades?soloActivas=true")).json();
        select.innerHTML = '<option value="">Seleccione unidad</option>' +
            unidades.map(u => `<option value="${escapeHtml(u.codigo)}">${escapeHtml(u.codigo)} - ${escapeHtml(u.nombre)}</option>`).join("");
    } catch (error) {
        console.error("No se pudieron cargar las unidades de medida:", error);
    }
}

// ---------------- Historial de precios ----------------

let chartHistorialPrecios = null;

async function verHistorialPrecios(productoId, nombre) {
    document.getElementById("historialPreciosProducto").textContent = nombre;
    const tbody = document.getElementById("tablaHistorialPrecios");
    tbody.innerHTML = '<tr><td colspan="5" class="text-center text-muted">Cargando...</td></tr>';
    bootstrap.Modal.getOrCreateInstance(document.getElementById("modalHistorialPrecios")).show();

    try {
        const historial = await (await fetch(`/api/productos/${productoId}/historial-precios`)).json();
        const origen = { MANUAL: "Edición manual", ORDEN_COMPRA: "Orden de compra", CARGA_INICIAL: "Precio inicial" };

        tbody.innerHTML = historial.length ? historial.map(h => {
            const anterior = h.precioAnterior == null ? null : Number(h.precioAnterior);
            const nuevo = Number(h.precioNuevo);
            const variacion = anterior ? ((nuevo - anterior) / anterior) * 100 : null;
            const color = variacion == null ? "" : (variacion > 0 ? "text-danger" : "text-success");
            return `<tr>
                <td>${new Date(h.fecha).toLocaleString("es-PE")}</td>
                <td>${origen[h.origen] || h.origen}${h.referenciaId ? ` #${h.referenciaId}` : ""}</td>
                <td class="text-end">${anterior == null ? "-" : formatearMoneda(anterior)}</td>
                <td class="text-end fw-semibold">${formatearMoneda(nuevo)}</td>
                <td class="text-end ${color}">${variacion == null ? "-" : (variacion > 0 ? "+" : "") + variacion.toFixed(1) + "%"}</td>
            </tr>`;
        }).join("") : '<tr><td colspan="5" class="text-center text-muted">Sin cambios registrados.</td></tr>';

        const lienzo = document.getElementById("chartHistorialPrecios");
        if (lienzo && typeof Chart !== "undefined") {
            const cronologico = [...historial].reverse();
            chartHistorialPrecios?.destroy();
            chartHistorialPrecios = new Chart(lienzo, {
                type: "line",
                data: {
                    labels: cronologico.map(h => new Date(h.fecha).toLocaleDateString("es-PE")),
                    datasets: [{ data: cronologico.map(h => Number(h.precioNuevo)), borderColor: "#7a1c1c",
                                 backgroundColor: "rgba(122,28,28,.1)", fill: true, tension: .3, stepped: true }]
                },
                options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }
            });
        }
    } catch (error) {
        tbody.innerHTML = `<tr><td colspan="5" class="text-center text-danger">No se pudo cargar el historial.</td></tr>`;
    }
}
