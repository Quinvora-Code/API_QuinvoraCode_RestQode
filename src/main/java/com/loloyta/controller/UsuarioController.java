package com.loloyta.controller;

import java.util.List;
import java.util.Map;

import com.loloyta.service.AuthService;
import com.loloyta.dto.PaginaDto;
import com.loloyta.repository.SpPaginacionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.loloyta.dto.UsuarioAdminUpdateRequest;
import com.loloyta.dto.UsuarioCreateRequest;
import com.loloyta.dto.UsuarioPerfilUpdateRequest;
import com.loloyta.dto.UsuarioResponse;
import com.loloyta.service.AutorizacionService;
import com.loloyta.service.UsuarioService;

@RestController
@RequestMapping("/api/usuarios")
@CrossOrigin("*")
public class UsuarioController {

	@Autowired
	private AuthService authService;
    @Autowired
    private UsuarioService usuarioService;
    @Autowired
    private AutorizacionService autorizacionService;

    @Autowired
    private SpPaginacionRepository spPaginacion;

    @GetMapping
    public List<UsuarioResponse> listar() {
    	autorizacionService.validarPermiso("USUARIOS_VER");
        return usuarioService.listarVisibles();
    }

    /** Listado paginado desde sp_usuarios_paginado. */
    @GetMapping("/paginado")
    public PaginaDto<Map<String, Object>> paginado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String busqueda) {

        autorizacionService.validarPermiso("USUARIOS_VER");
        return spPaginacion.paginar("sp_usuarios_paginado", page, size,
                SpPaginacionRepository.textoOpcional(busqueda));
    }

    @GetMapping("/{id}")
    public UsuarioResponse obtener(@PathVariable Long id) {
    	autorizacionService.validarPermiso("USUARIOS_VER");
        return usuarioService.obtenerVisiblePorId(id);
    }

    @PutMapping("/{id}/admin")
    public UsuarioResponse actualizarComoDueno(@PathVariable Long id,
                                               @RequestBody UsuarioAdminUpdateRequest request) {
    	autorizacionService.validarPermiso("USUARIOS_EDITAR");
    	return usuarioService.actualizarComoAdministrador(
    	        id,
    	        request.getRolId(),
    	        request.getNombre(),
    	        request.getApellido(),
    	        request.getCorreo(),
    	        request.getDni(),
    	        request.getTelefono(),
    	        request.getUsername(),
    	        request.getPassword(),
    	        request.getActivo(),
    	        request.getPuedeSalidaEntreAlmacenes(),
    	        request.getAlmacenIds()
    	);
    }

    @PutMapping("/{id}/perfil")
    public UsuarioResponse actualizarPerfilPropio(@PathVariable Long id,
                                                  @RequestBody UsuarioPerfilUpdateRequest request) {
        return usuarioService.actualizarPerfilPropio(
                id,
                request.getNombre(),
                request.getApellido(),
                request.getCorreo(),
                request.getDni(),
                request.getTelefono(),
                request.getUsername(),
                request.getPassword()
        );
    }

    @PatchMapping("/{id}/estado")
    public UsuarioResponse cambiarEstado(@PathVariable Long id,
                                         @RequestParam Boolean activo) {
    	autorizacionService.validarPermiso("USUARIOS_DESACTIVAR");
        return usuarioService.cambiarEstado(id, activo);
    }
    
    
    @PostMapping
    public UsuarioResponse crear(@RequestBody UsuarioCreateRequest request) {
    	autorizacionService.validarPermiso("USUARIOS_EDITAR");
    	autorizacionService.validarPermiso("USUARIOS_EDITAR");
    	return usuarioService.crear(
    	        request.getNombre(),
    	        request.getApellido(),
    	        request.getCorreo(),
    	        request.getDni(),
    	        request.getTelefono(),
    	        request.getUsername(),
    	        request.getPassword(),
    	        request.getActivo(),
    	        request.getRolId(),
    	        request.getPuedeSalidaEntreAlmacenes(),
    	        request.getAlmacenIds()
    	);
    }

	@GetMapping("/mi-perfil")
	public ResponseEntity<?> obtenerMiPerfil() {
		try {
			var u = authService.obtenerUsuarioAutenticado();

			java.util.Map<String, Object> perfil = new java.util.HashMap<>();
			perfil.put("nombre", u.getNombre());
			perfil.put("apellido", u.getApellido());
			perfil.put("username", u.getUsername());
			perfil.put("correo", u.getCorreo());
			perfil.put("dni", u.getDni());
			perfil.put("telefono", u.getTelefono());
			perfil.put("rolNombre", u.getRol() != null ? u.getRol().getNombre() : "Sin rol");

			return ResponseEntity.ok(perfil);
		} catch (Exception e) {
			return ResponseEntity.badRequest().body("Error al cargar la información del perfil.");
		}
	}
}