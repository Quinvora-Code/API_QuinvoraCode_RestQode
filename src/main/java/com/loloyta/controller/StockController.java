package com.loloyta.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.loloyta.dto.PaginaDto;
import com.loloyta.repository.SpPaginacionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.loloyta.dto.StockAuditoriaProductoDto;
import com.loloyta.dto.StockAuditoriaRequestDto;
import com.loloyta.model.Stock;
import com.loloyta.service.StockService;

@RestController
@RequestMapping("/api/stock")
public class StockController {

    @Autowired
    private StockService stockService;

    @Autowired
    private SpPaginacionRepository spPaginacion;

    @GetMapping
    public List<Stock> listar() {
        return stockService.listar();
    }

    /**
     * Guarda la politica de reposicion de un producto en un almacen.
     * Con automatica = true el sistema calcula minimo y maximo con el consumo real.
     */
    @PutMapping("/politica")
    public Stock guardarPolitica(@RequestBody Map<String, Object> datos) {
        return stockService.guardarPolitica(
                numeroLargo(datos.get("productoId")),
                numeroLargo(datos.get("almacenId")),
                decimal(datos.get("stockMinimo")),
                decimal(datos.get("stockMaximo")),
                entero(datos.get("diasCobertura")),
                datos.get("automatica") == null ? Boolean.TRUE : Boolean.valueOf(String.valueOf(datos.get("automatica"))));
    }

    private static Long numeroLargo(Object valor) {
        if (valor == null || String.valueOf(valor).isBlank()) return null;
        return Long.valueOf(String.valueOf(valor).trim());
    }

    private static Integer entero(Object valor) {
        if (valor == null || String.valueOf(valor).isBlank()) return null;
        return Integer.valueOf(String.valueOf(valor).trim());
    }

    private static BigDecimal decimal(Object valor) {
        if (valor == null || String.valueOf(valor).isBlank()) return null;
        return new BigDecimal(String.valueOf(valor).trim());
    }

    /** Inventario actual paginado desde sp_stock_paginado. */
    @GetMapping("/paginado")
    public PaginaDto<Map<String, Object>> paginado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) Long almacenId) {

        return spPaginacion.paginar("sp_stock_paginado", page, size,
                SpPaginacionRepository.textoOpcional(busqueda),
                SpPaginacionRepository.idOpcional(almacenId));
    }

    /** Auditoria de stock paginada desde sp_stock_auditoria_paginado. */
    @GetMapping("/auditoria-paginada/{almacenId}")
    public PaginaDto<Map<String, Object>> auditoriaPaginada(
            @PathVariable Long almacenId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) Long proveedorId,
            @RequestParam(required = false, defaultValue = "false") Boolean sinProveedor) {

        return spPaginacion.paginar("sp_stock_auditoria_paginado", page, size,
                almacenId,
                SpPaginacionRepository.textoOpcional(busqueda),
                SpPaginacionRepository.idOpcional(proveedorId),
                Boolean.TRUE.equals(sinProveedor) ? 1 : 0);
    }

    @GetMapping("/almacen/{almacenId}")
    public List<Stock> listarPorAlmacen(@PathVariable Long almacenId) {
        return stockService.listarPorAlmacen(almacenId);
    }

    @GetMapping("/buscar")
    public Stock obtener(@RequestParam Long productoId, @RequestParam Long almacenId) {
        return stockService.obtenerPorProductoYAlmacen(productoId, almacenId);
    }

    @PostMapping("/asignar")
    public Stock asignarProductoAAlmacen(
            @RequestParam Long productoId,
            @RequestParam Long almacenId,
            @RequestParam(required = false) Long proveedorId) {

        return stockService.asignarProductoAAlmacen(productoId, almacenId, proveedorId);
    }

    @PatchMapping("/proveedor")
    public Stock actualizarProveedor(
            @RequestParam Long productoId,
            @RequestParam Long almacenId,
            @RequestParam(required = false) Long proveedorId) {

        return stockService.actualizarProveedor(productoId, almacenId, proveedorId);
    }

    @PostMapping("/aumentar")
    public Stock aumentar(
            @RequestParam Long productoId,
            @RequestParam Long almacenId,
            @RequestParam BigDecimal cantidad) {

        return stockService.aumentarStock(productoId, almacenId, cantidad);
    }

    @PostMapping("/disminuir")
    public Stock disminuir(
            @RequestParam Long productoId,
            @RequestParam Long almacenId,
            @RequestParam BigDecimal cantidad) {

        return stockService.disminuirStock(productoId, almacenId, cantidad);
    }
    
    @GetMapping("/auditoria/{almacenId}")
    public List<StockAuditoriaProductoDto> listarAuditoria(@PathVariable Long almacenId) {
        return stockService.listarAuditoriaPorAlmacen(almacenId);
    }

    @PostMapping("/auditoria/guardar")
    public void guardarAuditoria(@RequestBody StockAuditoriaRequestDto request) {
        stockService.guardarAuditoriaAsignacion(request);
    }

    @GetMapping("/stock-bajo")
    public List<Stock> listarStockBajo() {
        return stockService.listarStockBajo();
    }

    @GetMapping("/stock-bajo/almacen/{almacenId}")
    public List<Stock> listarStockBajoPorAlmacen(@PathVariable Long almacenId) {
        return stockService.listarStockBajoPorAlmacen(almacenId);
    }
}