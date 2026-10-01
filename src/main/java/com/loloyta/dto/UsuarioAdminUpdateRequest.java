package com.loloyta.dto;

import java.util.List;

public class UsuarioAdminUpdateRequest {

    private String nombre;
    private String apellido;
    private String correo;
    private String dni;
    private String telefono;
    private String username;
    /** Solo se usa cuando el administrador quiere cambiarla; vacia deja la actual. */
    private String password;
    private Boolean activo;
    private Long rolId;
    private Boolean puedeSalidaEntreAlmacenes;
    private List<Long> almacenIds;

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getApellido() { return apellido; }
    public void setApellido(String apellido) { this.apellido = apellido; }

    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }

    public String getDni() { return dni; }
    public void setDni(String dni) { this.dni = dni; }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }

    public Long getRolId() { return rolId; }
    public void setRolId(Long rolId) { this.rolId = rolId; }
    
    public Boolean getPuedeSalidaEntreAlmacenes() {
        return puedeSalidaEntreAlmacenes;
    }

    public void setPuedeSalidaEntreAlmacenes(Boolean puedeSalidaEntreAlmacenes) {
        this.puedeSalidaEntreAlmacenes = puedeSalidaEntreAlmacenes;
    }

    public List<Long> getAlmacenIds() {
        return almacenIds;
    }

    public void setAlmacenIds(List<Long> almacenIds) {
        this.almacenIds = almacenIds;
    }
}