/* =====================================================================
 *  Un clic, una sola vez
 *  ---------------------------------------------------------------------
 *  Evita el doble registro por doble clic. Al pulsar un boton se bloquea
 *  y se libera recien cuando termina lo que haya disparado: la peticion
 *  al servidor, o el dialogo de confirmacion si lo hubo.
 *
 *  Los botones de registro muestran ademas un indicador de carga. Los de
 *  accion de las tablas solo se bloquean, sin animacion, porque son
 *  chicos y el cambio de tamano se notaria.
 *
 *  Es un guardia central a proposito: hay mas de 140 manejadores en el
 *  sistema y protegerlos uno por uno seria imposible de mantener.
 *
 *  Para dejar un boton fuera: data-sin-bloqueo
 *  Para forzar el tipo:       data-boton="registro" | "accion"
 * ===================================================================== */

(() => {
    const ESPERA_MINIMA = 250;    // ms que el boton queda bloqueado aunque no pase nada
    const LIMITE = 15000;         // ms tras los cuales se libera igual, pase lo que pase
    const REVISION = 120;         // cada cuanto se comprueba si ya puede liberarse

    const guardias = new Set();
    const pendientes = new WeakSet();   // ya reservados, aunque todavia no bloqueados
    let peticionesVivas = 0;
    let revisor = null;

    // ---- se cuentan las peticiones para saber cuando el trabajo termino ----
    const fetchOriginal = window.fetch;
    window.fetch = function (...args) {
        peticionesVivas++;
        let peticion;
        try {
            peticion = fetchOriginal.apply(this, args);
        } catch (error) {
            peticionesVivas--;
            throw error;
        }
        return peticion.finally(() => { peticionesVivas--; });
    };

    function esBotonDeRegistro(boton) {
        if (boton.dataset.boton) return boton.dataset.boton === "registro";
        if (boton.classList.contains("btn-sm")) return false;
        if (boton.closest(".td-acciones")) return false;
        // Los de solo icono no llevan animacion: cambiarles el contenido los deforma
        return boton.textContent.trim().length > 0;
    }

    function seDebeIgnorar(boton) {
        return boton.hasAttribute("data-sin-bloqueo")
            || boton.hasAttribute("data-bs-dismiss")
            || boton.hasAttribute("data-bs-toggle")
            || boton.classList.contains("btn-close")
            || boton.closest(".swal2-container") !== null;
    }

    function bloquear(boton, desde) {
        const guardia = {
            boton,
            eraDisabled: boton.disabled,
            contenido: null,
            ancho: null,
            desde
        };

        if (esBotonDeRegistro(boton)) {
            // Se fija el ancho para que el boton no se encoja con el spinner
            guardia.ancho = boton.style.width;
            boton.style.width = boton.offsetWidth + "px";
            guardia.contenido = boton.innerHTML;
            boton.innerHTML = '<span class="spinner-border spinner-border-sm" role="status" aria-hidden="true"></span>';
        }

        boton.disabled = true;
        boton.setAttribute("aria-busy", "true");
        guardias.add(guardia);

        if (!revisor) revisor = setInterval(revisar, REVISION);
    }

    function liberar(guardia) {
        const boton = guardia.boton;
        guardias.delete(guardia);
        pendientes.delete(boton);

        if (boton.isConnected) {
            if (guardia.contenido !== null) {
                boton.innerHTML = guardia.contenido;
                boton.style.width = guardia.ancho || "";
            }
            boton.disabled = guardia.eraDisabled;
            boton.removeAttribute("aria-busy");
        }

        if (guardias.size === 0 && revisor) {
            clearInterval(revisor);
            revisor = null;
        }
    }

    /** Hay un dialogo abierto: el trabajo todavia no termino. */
    function hayDialogoAbierto() {
        return document.querySelector(".swal2-container") !== null;
    }

    function revisar() {
        for (const guardia of [...guardias]) {
            const transcurrido = Date.now() - guardia.desde;

            // El boton desaparecio (se repinto la tabla): no hay nada que liberar
            if (!guardia.boton.isConnected) {
                liberar(guardia);
                continue;
            }
            if (transcurrido >= LIMITE) {
                liberar(guardia);
                continue;
            }
            if (transcurrido >= ESPERA_MINIMA && peticionesVivas === 0 && !hayDialogoAbierto()) {
                liberar(guardia);
            }
        }
    }

    document.addEventListener("click", evento => {
        const boton = evento.target.closest("button, a.btn, [role='button']");
        if (!boton || boton.disabled || seDebeIgnorar(boton)) return;

        // Ya se pulso y todavia no termina: este clic no llega a ningun lado.
        // Hace falta cortarlo aqui porque el bloqueo recien se aplica al final
        // del turno, y varios clics seguidos caben en el mismo turno.
        if (pendientes.has(boton)) {
            evento.preventDefault();
            evento.stopImmediatePropagation();
            return;
        }

        pendientes.add(boton);
        const desde = Date.now();

        // Se bloquea despues de que el navegador haga lo suyo: deshabilitar un
        // boton de submit en pleno clic cancela el envio del formulario, y el
        // manejador en linea ni siquiera llegaria a ejecutarse.
        setTimeout(() => bloquear(boton, desde), 0);
    }, true);
})();
