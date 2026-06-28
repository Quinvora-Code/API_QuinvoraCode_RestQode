async function inicializarVistaPerfil() {
    try {
        const nombreCompletoEl = document.getElementById('perfilNombreCompleto');
        if (!nombreCompletoEl) return; // Si no estamos en la vista de perfil, salimos

        nombreCompletoEl.textContent = "Cargando datos reales...";

        const res = await fetch('/api/usuarios/mi-perfil', { credentials: 'include' });

        if (!res.ok) {
            throw new Error("No se pudo obtener la información del servidor.");
        }

        const data = await res.json();

        const nombre = (data.nombre || "").trim();
        const apellido = (data.apellido || "").trim();
        const nombreCompleto = [nombre, apellido].filter(Boolean).join(" ") || "Usuario Sin Nombre";

        let iniciales = "U";
        if (nombre || apellido) {
            iniciales = [nombre, apellido].filter(Boolean).map(x => x.charAt(0).toUpperCase()).join("").slice(0, 2);
        } else if (data.username) {
            iniciales = data.username.charAt(0).toUpperCase();
        }

        document.getElementById('perfilAvatar').textContent = iniciales;
        document.getElementById('perfilNombreCompleto').textContent = nombreCompleto;
        document.getElementById('perfilRol').textContent = data.rolNombre || "Sin rol asignado";
        document.getElementById('perfilUsername').textContent = data.username || "-";
        document.getElementById('perfilCorreo').textContent = data.correo || "No registrado";
        document.getElementById('perfilDni').textContent = data.dni || "No registrado";
        document.getElementById('perfilTelefono').textContent = data.telefono || "No registrado";

    } catch (error) {
        console.error("Error cargando el perfil real:", error);
        const nombreCompletoEl = document.getElementById('perfilNombreCompleto');
        if (nombreCompletoEl) {
            nombreCompletoEl.textContent = "Error de conexión";
        }

        const sesion = JSON.parse(sessionStorage.getItem("sesionUsuario") || "null");
        if (sesion) {
            const elUser = document.getElementById('perfilUsername');
            const elRol = document.getElementById('perfilRol');
            if (elUser) elUser.textContent = sesion.username || "-";
            if (elRol) elRol.textContent = sesion.rol || "-";
        }
    }
}