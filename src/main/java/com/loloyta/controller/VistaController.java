package com.loloyta.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class VistaController {
	
	@GetMapping("/")
    public String root() {
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/ordenes")
    public String verOrdenes() {
        return "ordenes";
    }

    @GetMapping("/stock")
    public String verStock(){return "stock";}

    @GetMapping("/index")
    public String verIndex(){return "index";}

    @GetMapping("/movimientos")
    public String verMovimientos(){return "movimientos";}

    @GetMapping("/anulaciones")
    public String verAnulaciones(){return "anulaciones";}
    
    @GetMapping("/salidas")
    public String salidas() {
        return "salidas"; 
    }
    
    @GetMapping("/productos")
    public String productos() {
        return "productos";
    }
    
    @GetMapping("/movimientos/detalle")
    public String detalleMovimiento() {
        return "detalle-movimiento";
    }
    
    @GetMapping("/mermas")
    public String mermas() {
        return "mermas";
    }
    
    @GetMapping("/almacenes")
    public String almacenes() {
        return "almacenes";
    }
    
    @GetMapping("/locales")
    public String locales() {
        return "locales";
    }
    
    @GetMapping("/proveedores")
    public String proveedores() {
        return "proveedores";
    }
    
    @GetMapping("/stock-auditoria")
    public String stockAuditoria() {
        return "stock-auditoria";
    }
    
    @GetMapping("/usuarios")
    public String usuarios() {
        return "usuarios";
    }

    @GetMapping("/roles")
    public String roles() {
        return "roles";
    }

    @GetMapping("/unidades")
    public String verUnidades(){
        return "unidades";
    }

    @GetMapping("/configuracion")
    public String verConfiguracion(){
        return "configuracion";
    }

    @GetMapping("/reservas")
    public String verReservas(){
        return "reservas";
    }

    @GetMapping("/turnos")
    public String verTurnos(){
        return "turnos";
    }

    @GetMapping("/auditoria")
    public String verAuditoria(){
        return "auditoria";
    }

    @GetMapping("/sesiones")
    public String verSesiones(){
        return "sesiones";
    }

    @GetMapping("/caja")
    public String verCaja(){
        return "caja";
    }

    @GetMapping("/clientes")
    public String verClientes(){
        return "clientes";
    }

    @GetMapping("/reportes")
    public String verCentroReportes(){
        return "reportes";
    }

    @GetMapping("/gastos-productos")
    public String gastosProductos() {
        return "gastos-productos";
    }

    @GetMapping("/gastos-proveedores")
    public String gastosProveedores() {
        return "gastos-proveedores";
    }

    @GetMapping("/perfil")
    public String perfil() {
        return "perfil";
    }
    
    


}
