/* =====================================================================
 *  TablaPaginada
 *  ---------------------------------------------------------------------
 *  Componente compartido por todas las vistas con listado:
 *
 *   - La paginacion la resuelve el servidor con un procedimiento almacenado
 *     (ver src/main/resources/db/migration/R__procedimientos_almacenados.sql), asi el navegador nunca
 *     recibe mas filas de las que puede mostrar.
 *   - El alto de la tabla es FIJO: aunque la pagina traiga un solo registro,
 *     el bloque mide lo mismo y el paginador no se mueve.
 *   - El numero de filas por pagina se calcula segun el alto disponible de
 *     la ventana, de modo que nunca haga falta hacer scroll dentro de la tabla.
 *   - El paginador queda siempre abajo del todo, no pegado al ultimo registro.
 *
 *  Uso tipico:
 *
 *      const paginador = TablaPaginada.crear({
 *          tabla: 'tablaProductosCrud',
 *          url: ({ page, size, busqueda }) =>
 *              `/api/productos/paginado?page=${page}&size=${size}&busqueda=${busqueda}`,
 *          render: (item) => `<tr>...</tr>`
 *      });
 *      paginador.cargar();
 * ===================================================================== */

const TablaPaginada = (() => {

    // Deben coincidir con las variables CSS de .tabla-paginada en app.css
    const ALTO_FILA = 52;
    const ALTO_CABECERA = 50;
    const ALTO_PIE = 62;
    const MARGEN_INFERIOR = 28;

    const MIN_FILAS = 3;
    const MAX_FILAS = 50;

    const instancias = new Set();

    class Paginada {

        constructor(config) {
            this.tablaId = config.tabla;
            this.url = config.url;
            this.render = config.render;
            this.mensajeVacio = config.mensajeVacio || 'No hay registros para mostrar.';
            this.iconoVacio = config.iconoVacio || 'bi-inbox';
            this.filasFijas = config.filasFijas || null;   // null => alto adaptativo
            // En vistas de reporte la tabla queda debajo de KPIs y graficos: ahi el alto
            // disponible da muy pocas filas, asi que cada vista puede subir su minimo.
            this.filasMinimas = config.filasMinimas || MIN_FILAS;
            this.onDatos = config.onDatos || null;
            this.transformar = config.transformar || null;   // ajusta cada fila antes de pintarla
            this.onError = config.onError || null;
            this.etiqueta = config.etiqueta || 'registros';

            this.page = 0;
            this.size = this.filasFijas || 10;
            this.totalPages = 1;
            this.totalElements = 0;
            this.busqueda = '';
            this.filtros = config.filtros ? { ...config.filtros } : {};
            this.contenido = [];

            this.peticionEnCurso = null;
            this.montado = false;
        }

        // ---------------- montaje ----------------

        montar() {
            const tabla = document.getElementById(this.tablaId);
            if (!tabla) return false;

            this.tabla = tabla;
            this.tbody = tabla.querySelector('tbody');
            this.columnas = tabla.querySelectorAll('thead th').length || 1;

            this.contenedor = tabla.closest('.table-card') || tabla.parentElement;
            this.contenedor.classList.add('tabla-paginada');

            this.cuerpo = tabla.closest('.table-responsive') || tabla.parentElement;
            this.cuerpo.classList.add('tabla-paginada-body');

            tabla.classList.add('tabla-paginada-tabla');

            this.pie = this.contenedor.querySelector('.tabla-paginada-footer');
            if (!this.pie) {
                this.pie = document.createElement('div');
                this.pie.className = 'tabla-paginada-footer';
                this.contenedor.appendChild(this.pie);
            }

            this.montado = true;
            instancias.add(this);
            return true;
        }

        vive() {
            return this.montado && document.body.contains(this.tabla);
        }

        destruir() {
            instancias.delete(this);
            this.montado = false;
        }

        // ---------------- alto adaptativo ----------------

        calcularFilas() {
            if (this.filasFijas) return this.filasFijas;

            const rect = this.contenedor.getBoundingClientRect();
            const disponible = window.innerHeight - rect.top - MARGEN_INFERIOR;
            const util = disponible - ALTO_CABECERA - ALTO_PIE;

            const filas = Math.floor(util / ALTO_FILA);
            return Math.max(this.filasMinimas, Math.min(filas, MAX_FILAS));
        }

        aplicarAlto() {
            const alto = (this.size * ALTO_FILA) + ALTO_CABECERA;
            this.cuerpo.style.height = `${alto}px`;
            this.cuerpo.style.minHeight = `${alto}px`;
        }

        // ---------------- datos ----------------

        async cargar(page = this.page) {
            if (!this.vive() && !this.montar()) return;

            const filas = this.calcularFilas();
            if (filas !== this.size) {
                this.size = filas;
                page = 0;
            }
            this.aplicarAlto();

            this.page = Math.max(0, page);

            const parametros = {
                page: this.page,
                size: this.size,
                busqueda: encodeURIComponent(this.busqueda || ''),
                ...this.filtros
            };

            // Cancela la peticion anterior: al escribir en el buscador se disparan varias
            if (this.peticionEnCurso) this.peticionEnCurso.abort();
            const control = new AbortController();
            this.peticionEnCurso = control;

            try {
                const respuesta = await fetch(this.url(parametros), { signal: control.signal });
                if (!respuesta.ok) {
                    const detalle = await respuesta.text();
                    throw new Error(detalle || `Error ${respuesta.status}`);
                }

                const datos = await respuesta.json();
                this.peticionEnCurso = null;

                this.contenido = datos.content || [];
                if (this.transformar) this.contenido = this.contenido.map(this.transformar);
                this.totalElements = datos.totalElements || 0;
                this.totalPages = datos.totalPages || 0;

                // Si se borraron registros y la pagina quedo fuera de rango, retrocede
                if (this.contenido.length === 0 && this.page > 0 && this.totalPages > 0) {
                    return this.cargar(Math.min(this.page - 1, this.totalPages - 1));
                }

                this.pintar();
                if (this.onDatos) this.onDatos(datos);

            } catch (error) {
                if (error.name === 'AbortError') return;
                this.peticionEnCurso = null;
                this.pintarError(error.message);
                if (this.onError) this.onError(error);
            }
        }

        recargar() {
            return this.cargar(this.page);
        }

        reiniciar() {
            return this.cargar(0);
        }

        buscar(texto) {
            this.busqueda = texto || '';
            return this.cargar(0);
        }

        filtrar(filtros) {
            this.filtros = { ...this.filtros, ...filtros };
            return this.cargar(0);
        }

        irAPagina(page) {
            if (page < 0 || page >= this.totalPages || page === this.page) return;
            this.cargar(page);
        }

        // ---------------- pintado ----------------

        pintar() {
            if (!this.tbody) return;

            if (this.contenido.length === 0) {
                this.tbody.innerHTML = `
                    <tr class="tabla-paginada-vacia">
                        <td colspan="${this.columnas}">
                            <div class="tabla-paginada-vacia-contenido">
                                <i class="bi ${this.iconoVacio}"></i>
                                <span>${this.mensajeVacio}</span>
                            </div>
                        </td>
                    </tr>`;
            } else {
                this.tbody.innerHTML = this.contenido
                    .map((item, indice) => this.render(item, indice + (this.page * this.size)))
                    .join('');
            }

            this.pintarPie();
        }

        pintarError(mensaje) {
            if (!this.tbody) return;
            this.tbody.innerHTML = `
                <tr class="tabla-paginada-vacia">
                    <td colspan="${this.columnas}">
                        <div class="tabla-paginada-vacia-contenido text-danger">
                            <i class="bi bi-exclamation-triangle"></i>
                            <span>No se pudo cargar la informacion.</span>
                            <small class="text-muted">${escaparTexto(mensaje || '')}</small>
                        </div>
                    </td>
                </tr>`;
            this.totalElements = 0;
            this.totalPages = 0;
            this.pintarPie();
        }

        pintarPie() {
            const desde = this.totalElements === 0 ? 0 : (this.page * this.size) + 1;
            const hasta = Math.min(desde + this.contenido.length - 1, this.totalElements);
            const totalPaginas = Math.max(this.totalPages, 1);

            this.pie.innerHTML = `
                <div class="tabla-paginada-info">
                    ${this.totalElements === 0
                        ? `Sin ${this.etiqueta}`
                        : `Mostrando <strong>${desde}-${hasta}</strong> de <strong>${this.totalElements}</strong> ${this.etiqueta}`}
                </div>
                <nav class="tabla-paginada-nav" aria-label="Paginacion">
                    <button type="button" class="pag-btn" data-pagina="${this.page - 1}"
                            ${this.page === 0 ? 'disabled' : ''} aria-label="Pagina anterior">
                        <i class="bi bi-chevron-left"></i>
                    </button>
                    ${this.botonesDePagina(totalPaginas)}
                    <button type="button" class="pag-btn" data-pagina="${this.page + 1}"
                            ${this.page >= totalPaginas - 1 ? 'disabled' : ''} aria-label="Pagina siguiente">
                        <i class="bi bi-chevron-right"></i>
                    </button>
                </nav>`;

            this.pie.querySelectorAll('button[data-pagina]').forEach(boton => {
                boton.addEventListener('click', () => this.irAPagina(parseInt(boton.dataset.pagina, 10)));
            });
        }

        /** Ventana de paginas alrededor de la actual, con puntos suspensivos. */
        botonesDePagina(totalPaginas) {
            const paginas = [];
            const actual = this.page;

            const agregar = (n) => paginas.push(`
                <button type="button" class="pag-btn ${n === actual ? 'activa' : ''}" data-pagina="${n}">
                    ${n + 1}
                </button>`);

            const puntos = () => paginas.push('<span class="pag-puntos">...</span>');

            if (totalPaginas <= 7) {
                for (let i = 0; i < totalPaginas; i++) agregar(i);
                return paginas.join('');
            }

            agregar(0);
            if (actual > 3) puntos();

            const inicio = Math.max(1, actual - 1);
            const fin = Math.min(totalPaginas - 2, actual + 1);
            for (let i = inicio; i <= fin; i++) agregar(i);

            if (actual < totalPaginas - 4) puntos();
            agregar(totalPaginas - 1);

            return paginas.join('');
        }
    }

    // Recalcula filas por pagina cuando cambia el tamano de la ventana
    let temporizadorResize = null;
    window.addEventListener('resize', () => {
        clearTimeout(temporizadorResize);
        temporizadorResize = setTimeout(() => {
            instancias.forEach(instancia => {
                if (!instancia.vive()) {
                    instancia.destruir();
                    return;
                }
                if (instancia.calcularFilas() !== instancia.size) instancia.cargar(0);
            });
        }, 250);
    });

    function escaparTexto(texto) {
        return String(texto ?? '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    return {
        crear(config) {
            const instancia = new Paginada(config);
            instancia.montar();
            return instancia;
        },
        escaparTexto
    };
})();

/** Antirebote para los buscadores que consultan al servidor. */
function conRetardo(funcion, espera = 350) {
    let temporizador = null;
    return (...args) => {
        clearTimeout(temporizador);
        temporizador = setTimeout(() => funcion(...args), espera);
    };
}
