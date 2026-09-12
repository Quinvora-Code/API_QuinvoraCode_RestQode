package com.loloyta.controller;

import com.loloyta.model.PedidoDetalle;
import com.loloyta.repository.PedidoDetalleRepository;
import com.loloyta.service.AutorizacionService;
import net.sf.jasperreports.engine.*;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import net.sf.jasperreports.engine.util.JRLoader;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/ventas-restaurante/report")
public class ReporteControllerRestaurante {

    /**
     * Fila del PDF. Mantiene las mismas propiedades que tenia la antigua entidad Venta,
     * porque la plantilla Jasper compilada lee esos nombres de campo.
     */
    public static class VentaReporteItem {
        private final Long id;
        private final String nombre;
        private final String detalle;
        private final BigDecimal precio;
        private final int numeroMesa;
        private final LocalDateTime fecha;

        public VentaReporteItem(PedidoDetalle d) {
            this.id = d.getId();
            this.nombre = d.getNombre();
            this.detalle = d.getNota();
            this.precio = d.getSubtotal();
            this.numeroMesa = d.getPedido().getNumeroMesa() == null ? 0 : d.getPedido().getNumeroMesa();
            this.fecha = d.getPedido().getFechaCierre();
        }

        public Long getId() { return id; }
        public String getNombre() { return nombre; }
        public String getDetalle() { return detalle; }
        public BigDecimal getPrecio() { return precio; }
        public int getNumeroMesa() { return numeroMesa; }
        public LocalDateTime getFecha() { return fecha; }
    }

    private final PedidoDetalleRepository detalleRepository;
    private final AutorizacionService autorizacionService;

    public ReporteControllerRestaurante(PedidoDetalleRepository detalleRepository, AutorizacionService autorizacionService) {
        this.detalleRepository = detalleRepository;
        this.autorizacionService = autorizacionService;
    }

    @GetMapping("/pdf")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> generarReporteVentas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) throws Exception {

        autorizacionService.validarPermiso("VENTAS_VER");

        LocalDateTime inicio = desde != null ? desde.atStartOfDay() : LocalDateTime.of(1970, 1, 1, 0, 0);
        LocalDateTime fin = hasta != null ? hasta.atTime(23, 59, 59) : LocalDateTime.of(2100, 12, 31, 23, 59, 59);

        List<VentaReporteItem> filas = detalleRepository.vendidosEntre(inicio, fin).stream()
                .map(VentaReporteItem::new)
                .toList();

        InputStream plantilla = getClass().getResourceAsStream("/reportes/Simple_Blue.jasper");
        Map<String, Object> parametros = new HashMap<>();
        parametros.put("autor", "Sistema Loloyta");

        JasperReport reporte = (JasperReport) JRLoader.loadObject(plantilla);
        JasperPrint impresion = JasperFillManager.fillReport(reporte, parametros, new JRBeanCollectionDataSource(filas));
        byte[] pdf = JasperExportManager.exportReportToPdf(impresion);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("filename", "reporte_ventas.pdf");
        return new ResponseEntity<>(pdf, headers, HttpStatus.OK);
    }
}
