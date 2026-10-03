package com.loloyta.integracion;

import com.jayway.jsonpath.JsonPath;
import com.loloyta.config.auditoria.UsuarioActual;
import com.loloyta.model.*;
import com.loloyta.repository.*;
import com.loloyta.service.PedidoService;
import com.loloyta.service.StockLoteService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/**
 * Prueba de extremo a extremo del punto de venta contra SQL Server real, sobre una base vacia
 * (loloyta_test) que Flyway construye desde V1: valida tambien la instalacion desde cero.
 *
 * Solo corre si se pide explicitamente, porque necesita SQL Server local. La base se crea antes
 * con la collation del sistema y la clave se toma de DB_PASSWORD (o config/application-local.properties):
 *   CREATE DATABASE loloyta_test COLLATE Modern_Spanish_100_CI_AI;
 *   ./mvnw test -Dtest=FlujoRestauranteIntegracionTest -Dintegracion.sqlserver=true
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:sqlserver://${DB_HOST:localhost}:${DB_PORT:1433};databaseName=loloyta_test;encrypt=true;trustServerCertificate=true"
})
@EnabledIfSystemProperty(named = "integracion.sqlserver", matches = "true")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FlujoRestauranteIntegracionTest {

    private static final String CLAVE_CAJERO = "Cajero#2026";

    @Autowired private WebApplicationContext contexto;
    @Autowired private RolRepository rolRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private CategoriaRepository categoriaRepository;
    @Autowired private AlmacenesRepository almacenesRepository;
    @Autowired private ProductoRepository productoRepository;
    @Autowired private UnidadMedidaRepository unidadMedidaRepository;
    @Autowired private StockRepository stockRepository;
    @Autowired private CartaRepository cartaRepository;
    @Autowired private MesaRestauranteRepository mesaRepository;
    @Autowired private StockLoteService stockLoteService;
    @Autowired private PedidoService pedidoService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbc;

    private MockMvc mvc;
    private MockHttpSession sesionAdmin;
    private Long adminId;
    private Almacenes almacen;
    private Producto lomo;
    private Carta lomoSaltado;
    private Carta lomoGigante;
    private MesaRestaurante mesa1;
    private MesaRestaurante mesa2;
    private MesaRestaurante mesa3;

    @BeforeAll
    void prepararDatos() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).build();

        Rol rolAdmin = new Rol();
        rolAdmin.setNombre("ADMINISTRADOR");
        rolAdmin.setDescripcion("Rol de prueba");
        rolAdmin.setEsSistema(true);
        rolAdmin.setActivo(true);
        rolAdmin = rolRepository.save(rolAdmin);

        adminId = crearUsuario("admin.test", rolAdmin).getId();
        crearUsuario("cajero.test", rolAdmin);

        sesionAdmin = new MockHttpSession();
        sesionAdmin.setAttribute(UsuarioActual.SESSION_USER_ID, adminId);

        Categorias carnes = new Categorias();
        carnes.setNombre("CARNES");
        carnes.setActivo(true);
        carnes = categoriaRepository.save(carnes);

        almacen = new Almacenes("Almacen Cocina", LocalDateTime.now(), true, "Local");
        almacen.setSedeId(1L);
        almacen = almacenesRepository.save(almacen);

        lomo = new Producto();
        lomo.setNombre("LOMO FINO");
        lomo.setCategoria(carnes);
        lomo.setUnidad(unidadMedidaRepository.findByCodigoIgnoreCase("KG").orElseThrow());
        lomo.setUnidadMedida("KG");
        lomo.setStockMinimo(new BigDecimal("1"));
        lomo.setPrecioActual(new BigDecimal("30"));
        lomo.setActivo(true);
        lomo = productoRepository.save(lomo);

        stockRepository.save(new Stock(almacen, lomo, null, new BigDecimal("10"), LocalDateTime.now()));
        stockLoteService.crearLote(lomo.getId(), almacen.getId(), new BigDecimal("10"), new BigDecimal("30"));

        lomoSaltado = crearCarta("Lomo Saltado", "35.00");
        lomoGigante = crearCarta("Lomo Gigante", "90.00");

        mesa1 = mesaRepository.save(new MesaRestaurante(1, "Mesa 1", 10, 10, true));
        mesa2 = mesaRepository.save(new MesaRestaurante(2, "Mesa 2", 120, 10, true));
        mesa3 = mesaRepository.save(new MesaRestaurante(3, "Mesa 3", 230, 10, true));
    }

    @Test
    void cicloCompletoDeUnaCuenta() throws Exception {
        // ---------- 1. Instalacion desde cero ----------
        assertEquals(7, jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version IS NOT NULL AND success = 1", Integer.class),
                "Deben aplicarse V1 a V7 sobre la base vacia");
        // V1 no se puede tocar nunca mas: produccion ya la aplico con este checksum
        assertEquals(1353826602L, jdbc.queryForObject(
                "SELECT checksum FROM flyway_schema_history WHERE version = '1'", Long.class),
                "V1 es inmutable: si cambia, Flyway se niega a arrancar en produccion");
        assertEquals(27, jdbc.queryForObject("SELECT COUNT(*) FROM sys.procedures WHERE name LIKE 'sp[_]%'", Integer.class),
                "Deben instalarse los 27 procedimientos almacenados");
        assertEquals("Modern_Spanish_100_CI_AI", jdbc.queryForObject(
                "SELECT CAST(DATABASEPROPERTYEX(DB_NAME(), 'Collation') AS NVARCHAR(128))", String.class),
                "Collation sin distinguir mayusculas ni tildes");
        assertEquals("America/Lima", java.util.TimeZone.getDefault().getID(),
                "Las fechas se guardan en hora de Peru, no en la del servidor");

        // ---------- 2. Configuracion: descontar insumos del almacen de cocina ----------
        parametro("inventario.descontar_por_receta", "true");
        parametro("inventario.almacen_restaurante_id", String.valueOf(almacen.getId()));

        // ---------- 3. Receta: 200 G de lomo con 10% de merma por porcion ----------
        Long gramos = unidadMedidaRepository.findByCodigoIgnoreCase("G").orElseThrow().getId();
        String ficha = ok(put("/api/recetas/carta/" + lomoSaltado.getId()), """
                {"rendimiento": 1, "activo": true,
                 "ingredientes": [{"productoId": %d, "unidadMedidaId": %d, "cantidad": 200, "mermaPorcentaje": 10}]}
                """.formatted(lomo.getId(), gramos));
        // 200 g * 1.10 = 0.22 kg * S/ 30 = S/ 6.60 ; margen 35.00 - 6.60 = 28.40
        assertEquals(0, new BigDecimal("6.60").compareTo(decimal(ficha, "$.costoPorcion")), "Costo por porcion");
        assertEquals(0, new BigDecimal("28.40").compareTo(decimal(ficha, "$.margen")), "Margen por porcion");

        // ---------- 4. El mozo envia dos platillos (canal WebSocket) ----------
        UsuarioActual.ejecutarComo(adminId, () -> pedidoService.agregarItem(mesa1.getId(), lomoSaltado.getId(), null, null, "sin cebolla"));
        UsuarioActual.ejecutarComo(adminId, () -> pedidoService.agregarItem(mesa1.getId(), lomoSaltado.getId(), null, new BigDecimal("0.01"), null));

        String cuenta = ok(get("/api/pedidos/mesa/" + mesa1.getId()), null);
        Integer pedidoId = JsonPath.read(cuenta, "$.pedido.id");
        assertEquals(0, new BigDecimal("70.00").compareTo(decimal(cuenta, "$.pedido.total")),
                "El precio debe salir de la carta, nunca del navegador");

        // ---------- 5. Caja abierta con S/ 100 ----------
        ok(post("/api/caja/abrir"), "{\"montoInicial\": 100}");

        // ---------- 6. Validaciones de cobro ----------
        String errorFactura = error(post("/api/pedidos/" + pedidoId + "/cobrar"), """
                {"pagos": [{"metodo": "EFECTIVO", "monto": 70}], "comprobante": {"tipo": "FACTURA", "tipoDocumento": "DNI", "numeroDocumento": "12345678", "nombre": "X"}}
                """);
        assertTrue(errorFactura.contains("RUC"), "La factura exige RUC: " + errorFactura);

        String errorMonto = error(post("/api/pedidos/" + pedidoId + "/cobrar"), """
                {"pagos": [{"metodo": "EFECTIVO", "monto": 60}], "comprobante": {"tipo": "TICKET"}}
                """);
        assertTrue(errorMonto.contains("no coinciden"), "Los pagos deben cuadrar con el total: " + errorMonto);

        // ---------- 7. Cobro mixto: S/ 50 en efectivo (entrega 60) + S/ 20 por Yape, con boleta ----------
        String cobro = ok(post("/api/pedidos/" + pedidoId + "/cobrar"), """
                {"pagos": [{"metodo": "EFECTIVO", "monto": 50, "montoRecibido": 60},
                           {"metodo": "YAPE", "monto": 20, "referencia": "OP-555"}],
                 "descuento": 0,
                 "comprobante": {"tipo": "BOLETA", "tipoDocumento": "SIN_DOCUMENTO"}}
                """);
        assertEquals("B001-00000001", JsonPath.read(cobro, "$.comprobanteNumero"));
        assertEquals(0, new BigDecimal("10").compareTo(decimal(cobro, "$.vuelto")), "Vuelto");
        assertEquals("CERRADO", jdbc.queryForObject("SELECT estado FROM pedidos WHERE id = ?", String.class, pedidoId));

        Map<String, Object> igv = jdbc.queryForMap("SELECT op_gravada, igv, total FROM comprobantes WHERE pedido_id = ?", pedidoId);
        assertEquals(0, new BigDecimal("59.32").compareTo((BigDecimal) igv.get("op_gravada")), "Base imponible = 70 / 1.18");
        assertEquals(0, new BigDecimal("10.68").compareTo((BigDecimal) igv.get("igv")), "IGV");

        String cobroDoble = error(post("/api/pedidos/" + pedidoId + "/cobrar"), """
                {"pagos": [{"metodo": "EFECTIVO", "monto": 70}], "comprobante": {"tipo": "TICKET"}}
                """);
        assertTrue(cobroDoble.contains("ya fue"), "Una cuenta no se cobra dos veces: " + cobroDoble);

        // ---------- 8. Insumos descontados despues del cobro (0.22 kg x 2 = 0.44 kg) ----------
        assertEquals(0, new BigDecimal("9.560").compareTo(
                jdbc.queryForObject("SELECT cantidad FROM stock WHERE producto_id = ? AND almacen_id = ?", BigDecimal.class, lomo.getId(), almacen.getId())),
                "Stock despues del consumo");
        assertEquals(0, new BigDecimal("9.560").compareTo(
                jdbc.queryForObject("SELECT SUM(cantidad_disponible) FROM stock_lote WHERE producto_id = ?", BigDecimal.class, lomo.getId())),
                "Saldo en lotes (FIFO)");
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM movimientos WHERE tipo = 'CONSUMO' AND referencia_tipo = 'PEDIDO' AND referencia_id = ?", Integer.class, pedidoId),
                "Movimiento de consumo con referencia generica al pedido");

        // ---------- 9. Arqueo: 100 inicial + 50 efectivo = 150 esperado ----------
        String caja = ok(get("/api/caja/actual"), null);
        assertEquals(0, new BigDecimal("70").compareTo(decimal(caja, "$.totalCobrado")));
        assertEquals(0, new BigDecimal("150").compareTo(decimal(caja, "$.efectivoEsperado")));
        String cierre = ok(post("/api/caja/cerrar"), "{\"montoContado\": 150}");
        assertEquals(0, BigDecimal.ZERO.compareTo(decimal(cierre, "$.diferencia")), "Caja cuadrada");

        // ---------- 10. Venta con stock insuficiente: se cobra igual y deja aviso ----------
        String fichaGigante = ok(put("/api/recetas/carta/" + lomoGigante.getId()), """
                {"rendimiento": 1, "activo": true, "ingredientes": [{"productoId": %d, "unidadMedidaId": %d, "cantidad": 50000, "mermaPorcentaje": 0}]}
                """.formatted(lomo.getId(), gramos));
        assertNotNull(fichaGigante);
        UsuarioActual.ejecutarComo(adminId, () -> pedidoService.agregarItem(mesa2.getId(), lomoGigante.getId(), null, null, null));
        Integer pedidoGigante = JsonPath.read(ok(get("/api/pedidos/mesa/" + mesa2.getId()), null), "$.pedido.id");
        ok(post("/api/pedidos/" + pedidoGigante + "/cobrar"), """
                {"pagos": [{"metodo": "TARJETA", "monto": 90, "referencia": "VISA-1"}], "comprobante": {"tipo": "TICKET"}}
                """);
        assertEquals("CERRADO", jdbc.queryForObject("SELECT estado FROM pedidos WHERE id = ?", String.class, pedidoGigante),
                "La falta de insumos nunca bloquea la venta");
        assertEquals(0, new BigDecimal("9.560").compareTo(
                jdbc.queryForObject("SELECT cantidad FROM stock WHERE producto_id = ?", BigDecimal.class, lomo.getId())),
                "Sin stock suficiente no se descuenta parcialmente ni queda negativo");
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM notificaciones WHERE tipo = 'STOCK_RECETA_INSUFICIENTE' AND referencia_id = ?", Integer.class, pedidoGigante));

        // ---------- 11. Almacen independiente: con el descuento apagado no se toca el stock ----------
        parametro("inventario.descontar_por_receta", "false");
        UsuarioActual.ejecutarComo(adminId, () -> pedidoService.agregarItem(mesa3.getId(), lomoSaltado.getId(), null, null, null));
        Integer pedidoSinDescuento = JsonPath.read(ok(get("/api/pedidos/mesa/" + mesa3.getId()), null), "$.pedido.id");
        ok(post("/api/pedidos/" + pedidoSinDescuento + "/cobrar"), """
                {"pagos": [{"metodo": "EFECTIVO", "monto": 35}], "comprobante": {"tipo": "TICKET"}}
                """);
        assertEquals(0, new BigDecimal("9.560").compareTo(
                jdbc.queryForObject("SELECT cantidad FROM stock WHERE producto_id = ?", BigDecimal.class, lomo.getId())));
        assertEquals("T001-00000002", jdbc.queryForObject(
                "SELECT numero FROM comprobantes WHERE pedido_id = ?", String.class, pedidoSinDescuento), "Correlativo de tickets");

        // ---------- 12. Auditoria con autor ----------
        assertTrue(jdbc.queryForObject(
                "SELECT COUNT(*) FROM auditoria_log WHERE tabla IN ('pedidos','pagos','comprobantes') AND usuario_id = ?", Integer.class, adminId) >= 3,
                "Cobros y comprobantes quedan auditados con el usuario");
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM auditoria_log WHERE datos_nuevos LIKE '%password%'", Integer.class),
                "La auditoria nunca guarda contraseñas");

        // ---------- 13. Bloqueo por intentos fallidos ----------
        String ultimoIntento = "";
        for (int i = 0; i < 5; i++) {
            ultimoIntento = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\": \"cajero.test\", \"password\": \"incorrecta\"}"))
                    .andReturn().getResponse().getContentAsString();
        }
        assertTrue(ultimoIntento.contains("bloqueada"), "Al quinto intento se bloquea: " + ultimoIntento);
        String conClaveCorrecta = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"cajero.test\", \"password\": \"" + CLAVE_CAJERO + "\"}"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(conClaveCorrecta.contains("bloqueada"), "Bloqueada aun con la clave correcta: " + conClaveCorrecta);

        // ---------- 14. Centro de reportes: cobros por metodo y rentabilidad ----------
        BigDecimal cobradoEnBase = jdbc.queryForObject("SELECT SUM(monto) FROM pagos", BigDecimal.class);
        String resumenPagos = ok(get("/api/reportes/centro/pagos/resumen"), null);
        Number totalCobrado = JsonPath.read(resumenPagos, "$.totalCobrado");
        Number efectivo = JsonPath.read(resumenPagos, "$.efectivo");
        Number digital = JsonPath.read(resumenPagos, "$.digital");
        assertEquals(0, cobradoEnBase.compareTo(new BigDecimal(totalCobrado.toString())), resumenPagos);
        assertEquals(totalCobrado.doubleValue(), efectivo.doubleValue() + digital.doubleValue(), 0.001, resumenPagos);
        Integer filasPagos = JsonPath.read(ok(get("/api/reportes/centro/pagos/datos?page=0&size=10"), null), "$.totalElements");
        assertTrue(filasPagos >= 3, "Un grupo por dia y metodo (EFECTIVO, YAPE, TARJETA...)");

        String rentabilidad = ok(get("/api/reportes/centro/rentabilidad/datos?page=0&size=10"), null);
        Integer platillos = JsonPath.read(rentabilidad, "$.totalElements");
        assertEquals(jdbc.queryForObject("SELECT COUNT(*) FROM carta", Integer.class), platillos);
        assertEquals("Lomo Saltado", JsonPath.read(rentabilidad, "$.content[0].cartaNombre"), "Ordenado por margen: " + rentabilidad);
        assertTrue(((Number) JsonPath.read(rentabilidad, "$.content[" + (platillos - 1) + "].margen")).doubleValue() < 0,
                "Lomo Gigante cuesta mas de lo que se vende");
        String resumenRentabilidad = ok(get("/api/reportes/centro/rentabilidad/resumen?busqueda=saltado"), null);
        assertEquals(1, (Integer) JsonPath.read(resumenRentabilidad, "$.platillos"), resumenRentabilidad);

        // ---------- 15. Cada procedimiento almacenado responde desde su pantalla ----------
        String[] listados = {
                "/api/productos/paginado", "/admin/carta/paginado", "/api/stock/paginado",
                "/api/stock/auditoria-paginada/" + almacen.getId(), "/api/locales/paginado", "/api/proveedores/paginado",
                "/api/usuarios/paginado", "/api/clientes/paginado", "/api/caja/turnos", "/api/reservas/paginado",
                "/api/turnos/paginado", "/api/auditoria/paginado", "/api/reportes/gastos-productos",
                "/ventas-restaurante/paginado", "/ventas-restaurante/resumen", "/ventas-restaurante/por-dia",
                "/ventas-restaurante/top-productos"};
        for (String ruta : listados) {
            ok(get(ruta).param("page", "0").param("size", "5"), null);
        }
        for (String tipo : new String[]{"inventario", "movimientos", "gastos", "mermas", "ventas", "pagos"}) {
            ok(get("/api/reportes/centro/" + tipo + "/datos").param("page", "0").param("size", "5"), null);
            ok(get("/api/reportes/centro/" + tipo + "/resumen"), null);
        }

        String productosJson = ok(get("/api/productos/paginado").param("page", "0").param("size", "5"), null);
        assertTrue(String.valueOf((Object) JsonPath.read(productosJson, "$.content[0].fechaCreacion"))
                .matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}.*"), "Fechas ISO locales: " + productosJson);
        String porDia = ok(get("/ventas-restaurante/por-dia"), null);
        assertTrue(String.valueOf((Object) JsonPath.read(porDia, "$[0].dia")).matches("\\d{4}-\\d{2}-\\d{2}"),
                "Dia como fecha ISO sin hora: " + porDia);

        // Collation Modern_Spanish_100_CI_AI: "LÓMO saltado" encuentra "Lomo Saltado" (3 platillos cobrados)
        Integer conTilde = JsonPath.read(ok(get("/api/reportes/centro/ventas/datos")
                .param("page", "0").param("size", "5").param("busqueda", "LÓMO saltado"), null), "$.totalElements");
        assertEquals(3, conTilde, "La busqueda no distingue mayusculas ni tildes");

        // ---------- 16. Compra sugerida: el sistema propone y el usuario decide ----------
        // Politica manual: maximo 20 kg. Quedan 9.560, asi que deberia sugerir 10.44
        ok(put("/api/stock/politica"), """
                {"productoId": %d, "almacenId": %d, "stockMinimo": 12, "stockMaximo": 20, "automatica": false}
                """.formatted(lomo.getId(), almacen.getId()));

        String sugerencia = ok(get("/api/ordenes-compra/sugerencia").param("almacenId", String.valueOf(almacen.getId())), null);
        assertEquals(1, (Integer) JsonPath.read(sugerencia, "$.lineas"), sugerencia);
        assertEquals("LOMO FINO", JsonPath.read(sugerencia, "$.grupos[0].items[0].productoNombre"));
        assertEquals(0, new BigDecimal("10.440").compareTo(decimal(sugerencia, "$.grupos[0].items[0].cantidadSugerida")),
                "Stock objetivo 20 menos las 9.560 que quedan: " + sugerencia);
        assertTrue(String.valueOf((Object) JsonPath.read(sugerencia, "$.grupos[0].items[0].justificacion")).contains("a mano"),
                "La sugerencia explica de donde sale el numero");
        assertEquals("Sin proveedor asignado", JsonPath.read(sugerencia, "$.grupos[0].proveedorNombre"),
                "El lomo no tiene proveedor: debe quedar agrupado aparte y avisado");

        // La sugerencia NO crea ninguna orden: solo calcula
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ordenes_compra", Integer.class),
                "El sistema nunca crea la orden por su cuenta");

        // Un borrador sin confirmar (orden PENDIENTE) no debe tapar la sugerencia:
        // el stock entra recien al confirmar la orden
        jdbc.update("INSERT INTO ordenes_compra (estado, fecha, almacen_id, origen, fecha_creacion) "
                + "VALUES ('PENDIENTE', SYSDATETIME(), ?, 'MANUAL', SYSDATETIME())", almacen.getId());
        Long ordenBorrador = jdbc.queryForObject("SELECT MAX(id) FROM ordenes_compra", Long.class);
        jdbc.update("INSERT INTO detalle_orden_compra (cantidad, precio_unitario, importe_total, orden_compra_id, producto_id, fecha_creacion) "
                + "VALUES (500, 30, 15000, ?, ?, SYSDATETIME())", ordenBorrador, lomo.getId());

        String conBorrador = ok(get("/api/ordenes-compra/sugerencia").param("almacenId", String.valueOf(almacen.getId())), null);
        assertEquals(1, (Integer) JsonPath.read(conBorrador, "$.lineas"),
                "Una orden pendiente es un borrador: no cuenta como mercadería en camino");

        // Con el maximo por encima del stock deja de sugerirse
        ok(put("/api/stock/politica"), """
                {"productoId": %d, "almacenId": %d, "stockMinimo": 1, "stockMaximo": 5, "automatica": false}
                """.formatted(lomo.getId(), almacen.getId()));
        String sinFaltantes = ok(get("/api/ordenes-compra/sugerencia").param("almacenId", String.valueOf(almacen.getId())), null);
        assertEquals(0, (Integer) JsonPath.read(sinFaltantes, "$.lineas"), sinFaltantes);
        assertTrue(String.valueOf((Object) JsonPath.read(sinFaltantes, "$.avisos[0]"))
                .contains("punto de reposición"), sinFaltantes);

        // Politica automatica: usa el consumo real de los ultimos dias
        ok(put("/api/stock/politica"), """
                {"productoId": %d, "almacenId": %d, "automatica": true}
                """.formatted(lomo.getId(), almacen.getId()));
        String automatica = ok(get("/api/ordenes-compra/sugerencia").param("almacenId", String.valueOf(almacen.getId())), null);
        assertTrue(((Integer) JsonPath.read(automatica, "$.productosRevisados")) >= 1, automatica);

        // ---------- 17. Proveedor por producto: se elige en la orden y queda congelado ----------
        jdbc.update("INSERT INTO proveedores (nombre, ruc, activo, fecha_creacion) VALUES ('Carnes del Norte', '20100000001', 1, SYSDATETIME())");
        Long carnesDelNorte = jdbc.queryForObject("SELECT id FROM proveedores WHERE ruc = '20100000001'", Long.class);
        jdbc.update("INSERT INTO proveedores (nombre, ruc, activo, fecha_creacion) VALUES ('Friaje SAC', '20100000002', 1, SYSDATETIME())");
        Long friaje = jdbc.queryForObject("SELECT id FROM proveedores WHERE ruc = '20100000002'", Long.class);

        // El almacenero arma la orden y le pone proveedor a la linea, no a la cabecera
        String cabecera = ok(post("/api/ordenes-compra"), """
                {"estado": "PENDIENTE", "almacenes": {"id": %d}}
                """.formatted(almacen.getId()));
        Integer ordenConProveedor = JsonPath.read(cabecera, "$.id");

        ok(post("/api/detalle-orden-compra"), """
                {"ordenCompra": {"id": %d}, "producto": {"id": %d}, "cantidad": 5,
                 "precioUnitario": 32.50, "metodoPago": "EFECTIVO", "proveedor": {"id": %d}}
                """.formatted(ordenConProveedor, lomo.getId(), carnesDelNorte));

        ok(patch("/api/ordenes-compra/" + ordenConProveedor + "/estado").param("estado", "CONFIRMADA"), null);

        assertEquals(carnesDelNorte, jdbc.queryForObject(
                "SELECT proveedor_id FROM movimientos WHERE orden_compra_id = ? AND tipo = 'INGRESO'",
                Long.class, ordenConProveedor),
                "El proveedor de la linea queda congelado en el movimiento");
        assertEquals(carnesDelNorte, jdbc.queryForObject(
                "SELECT proveedor_id FROM stock WHERE almacen_id = ? AND producto_id = ?",
                Long.class, almacen.getId(), lomo.getId()),
                "Auditoria de Stock se queda con el proveedor al que realmente se le compro");

        // "Productos que ofrece" lista lo asignado en Inventario Actual, con el dato
        // de la ultima compra al costado
        String ofrece = ok(get("/api/proveedores/" + carnesDelNorte + "/productos")
                .param("almacenId", String.valueOf(almacen.getId())), null);
        assertEquals("LOMO FINO", JsonPath.read(ofrece, "$[0].productoNombre"), ofrece);
        assertEquals("Almacen Cocina", JsonPath.read(ofrece, "$[0].almacenNombre"), ofrece);
        assertEquals(0, new BigDecimal("32.5000").compareTo(decimal(ofrece, "$[0].precioUltimaCompra")),
                "Muestra el precio que se pago en esa compra: " + ofrece);
        assertTrue((Boolean) JsonPath.read(ofrece, "$[0].ultimaCompraEsDeEste"), ofrece);

        // Filtrado por un almacen donde no se compro nada: la tabla sale vacia
        Almacenes barra = new Almacenes("Almacen Barra", LocalDateTime.now(), true, "Local");
        barra.setSedeId(1L);
        Long otroAlmacen = almacenesRepository.save(barra).getId();
        assertEquals(0, ((java.util.List<?>) JsonPath.read(
                ok(get("/api/proveedores/" + carnesDelNorte + "/productos")
                        .param("almacenId", String.valueOf(otroAlmacen)), null), "$")).size(),
                "El filtro por almacen separa lo asignado en cada uno");

        // Un producto asignado pero nunca comprado tambien aparece, sin fecha
        Long sinCompras = jdbc.queryForObject("SELECT MAX(id) FROM proveedores WHERE ruc = '20100000001'", Long.class);
        jdbc.update("UPDATE stock SET proveedor_id = ? WHERE almacen_id = ? AND producto_id = ?",
                sinCompras, otroAlmacen, lomo.getId());
        jdbc.update("INSERT INTO stock (cantidad, almacen_id, producto_id, proveedor_id, politica_automatica, fecha_creacion) "
                + "SELECT 0, ?, ?, ?, 1, SYSDATETIME() WHERE NOT EXISTS "
                + "(SELECT 1 FROM stock WHERE almacen_id = ? AND producto_id = ?)",
                otroAlmacen, lomo.getId(), sinCompras, otroAlmacen, lomo.getId());
        String sinHistorial = ok(get("/api/proveedores/" + carnesDelNorte + "/productos")
                .param("almacenId", String.valueOf(otroAlmacen)), null);
        assertEquals(1, ((java.util.List<?>) JsonPath.read(sinHistorial, "$")).size(),
                "Lo asignado se ve aunque nunca se le haya comprado: " + sinHistorial);
        assertNull(JsonPath.read(sinHistorial, "$[0].fechaUltimaCompra"), sinHistorial);
        assertFalse((Boolean) JsonPath.read(sinHistorial, "$[0].ultimaCompraEsDeEste"), sinHistorial);

        // Se le compra el mismo producto a otro proveedor: el historico viejo no se toca
        String segunda = ok(post("/api/ordenes-compra"), """
                {"estado": "PENDIENTE", "almacenes": {"id": %d}}
                """.formatted(almacen.getId()));
        Integer ordenSegunda = JsonPath.read(segunda, "$.id");
        ok(post("/api/detalle-orden-compra"), """
                {"ordenCompra": {"id": %d}, "producto": {"id": %d}, "cantidad": 3,
                 "precioUnitario": 41.00, "metodoPago": "EFECTIVO", "proveedor": {"id": %d}}
                """.formatted(ordenSegunda, lomo.getId(), friaje));
        ok(patch("/api/ordenes-compra/" + ordenSegunda + "/estado").param("estado", "CONFIRMADA"), null);

        assertEquals(carnesDelNorte, jdbc.queryForObject(
                "SELECT proveedor_id FROM movimientos WHERE orden_compra_id = ?", Long.class, ordenConProveedor),
                "La compra vieja sigue diciendo a quien se le compro entonces");
        assertEquals(1, ((java.util.List<?>) JsonPath.read(
                ok(get("/api/proveedores/" + carnesDelNorte + "/productos"), null), "$")).size(),
                "En el almacen de cocina el lomo paso a Friaje; a Carnes del Norte solo le queda el otro almacen");
        assertEquals("LOMO FINO", JsonPath.read(
                ok(get("/api/proveedores/" + friaje + "/productos"), null), "$[0].productoNombre"),
                "Ahora aparece en la lista del proveedor nuevo");

        // ---------- 18. Anular un documento confirmado: el stock vuelve, el rastro queda ----------
        BigDecimal stockAntesDeAnular = jdbc.queryForObject(
                "SELECT cantidad FROM stock WHERE almacen_id = ? AND producto_id = ?",
                BigDecimal.class, almacen.getId(), lomo.getId());

        // Sin el permiso no se entra, aunque se conozca la URL
        Rol rolAlmacenero = new Rol();
        rolAlmacenero.setNombre("ALMACENERO");
        rolAlmacenero.setDescripcion("Rol de prueba sin permiso de anular");
        rolAlmacenero.setEsSistema(false);
        rolAlmacenero.setActivo(true);
        rolAlmacenero = rolRepository.save(rolAlmacenero);
        Long almaceneroId = crearUsuario("almacenero.test", rolAlmacenero).getId();

        MockHttpSession sesionDelAdmin = sesionAdmin;
        sesionAdmin = new MockHttpSession();
        sesionAdmin.setAttribute(UsuarioActual.SESSION_USER_ID, almaceneroId);
        assertTrue(error(get("/api/anulaciones/anulables"), null).contains("permisos"),
                "Un rol sin MOVIMIENTOS_ANULAR no entra al modulo");
        sesionAdmin = sesionDelAdmin;

        // La ultima compra (3 unidades a Friaje) aparece como anulable
        String anulables = ok(get("/api/anulaciones/anulables").param("tipo", "ORDEN_COMPRA"), null);
        assertTrue(((Integer) JsonPath.read(anulables, "$.totalElements")) >= 1, anulables);

        // El motivo es obligatorio
        assertTrue(error(post("/api/anulaciones"), """
                {"documentoTipo": "ORDEN_COMPRA", "documentoId": %d, "motivo": "ups"}
                """.formatted(ordenSegunda)).contains("motivo"), "Sin motivo no se anula");

        ok(post("/api/anulaciones"), """
                {"documentoTipo": "ORDEN_COMPRA", "documentoId": %d, "motivo": "El proveedor facturo de mas"}
                """.formatted(ordenSegunda));

        assertEquals(0, stockAntesDeAnular.subtract(new BigDecimal("3")).compareTo(
                jdbc.queryForObject("SELECT cantidad FROM stock WHERE almacen_id = ? AND producto_id = ?",
                        BigDecimal.class, almacen.getId(), lomo.getId())),
                "El stock vuelve a como estaba antes de esa compra");
        assertEquals("ANULADA", jdbc.queryForObject(
                "SELECT estado FROM ordenes_compra WHERE id = ?", String.class, ordenSegunda));

        // El movimiento no se borra: queda marcado, y al lado su ajuste
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM movimientos WHERE orden_compra_id = ? AND anulado = 1",
                Integer.class, ordenSegunda),
                "El movimiento original sigue ahi, marcado como anulado");
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM movimientos WHERE tipo = 'AJUSTE' AND referencia_tipo = 'ANULACION_ORDEN_COMPRA' AND referencia_id = ?",
                Integer.class, ordenSegunda),
                "Y se agrego el ajuste que explica la devolucion");

        // No se puede anular dos veces
        assertTrue(error(post("/api/anulaciones"), """
                {"documentoTipo": "ORDEN_COMPRA", "documentoId": %d, "motivo": "Otra vez no"}
                """.formatted(ordenSegunda)).contains("ya fue anulado"), "Un documento se anula una sola vez");

        // Queda constancia de quien y por que
        String historialAnulaciones = ok(get("/api/anulaciones/historial"), null);
        assertEquals("El proveedor facturo de mas", JsonPath.read(historialAnulaciones, "$[0].motivo"), historialAnulaciones);

        // Dos compras del mismo producto a precios distintos: cada una tiene su lote
        assertEquals(2, jdbc.queryForObject(
                "SELECT COUNT(DISTINCT lote_id) FROM detalle_orden_compra WHERE orden_compra_id IN (?, ?) AND lote_id IS NOT NULL",
                Integer.class, ordenConProveedor, ordenSegunda),
                "Cada linea de compra recuerda el lote que creo");
        assertEquals(0, new BigDecimal("41.00").compareTo(jdbc.queryForObject(
                "SELECT costo_unitario FROM stock_lote WHERE lote_id = "
                + "(SELECT lote_id FROM detalle_orden_compra WHERE orden_compra_id = ?)",
                BigDecimal.class, ordenSegunda)),
                "El lote de la segunda compra guarda su propio costo");

        // Al anular la ultima compra, el precio del producto vuelve al anterior
        assertEquals(0, new BigDecimal("32.5000").compareTo(jdbc.queryForObject(
                "SELECT precio_actual FROM productos WHERE id = ?", BigDecimal.class, lomo.getId())),
                "La compra anulada costaba 41; el precio vuelve a los 32.50 de la compra previa");

        // El ajuste se valoriza con lo que costo esa compra (41), no con el
        // precio al que volvio el producto (32.50)
        assertEquals(0, new BigDecimal("41.0000").compareTo(jdbc.queryForObject(
                "SELECT precio_unitario FROM movimientos WHERE tipo = 'AJUSTE' AND referencia_id = ?",
                BigDecimal.class, ordenSegunda)),
                "La mercaderia que salio costaba 41: asi debe valorizarse el ajuste");

        // El listado avisa cuanto se movio despues de cada documento
        String conActividad = ok(get("/api/anulaciones/anulables").param("tipo", "ORDEN_COMPRA"), null);
        assertTrue(((Integer) JsonPath.read(conActividad, "$.content[0].movimientosPosteriores")) > 0,
                "La primera compra tiene movimientos encima: el supervisor debe verlo antes de anular: " + conActividad);

        // Pasado el plazo ya no se anula: se corrige con un ajuste de inventario
        parametro("anulacion.horas_limite", "0");
        assertTrue(error(post("/api/anulaciones"), """
                {"documentoTipo": "ORDEN_COMPRA", "documentoId": %d, "motivo": "Fuera de plazo"}
                """.formatted(ordenConProveedor)).contains("ajuste de inventario"),
                "Fuera del plazo el sistema manda a hacer un ajuste");
    }

    // ---------------- apoyo ----------------

    private Usuario crearUsuario(String username, Rol rol) {
        Usuario u = new Usuario();
        u.setNombre("Prueba");
        u.setApellido(username);
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode(CLAVE_CAJERO));
        u.setRol(rol);
        u.setActivo(true);
        return usuarioRepository.save(u);
    }

    private Carta crearCarta(String nombre, String precio) {
        Carta carta = new Carta();
        carta.setNombre(nombre);
        carta.setTipo(Carta.TipoItem.PLATILLO);
        carta.setPrecio(new BigDecimal(precio));
        carta.setDisponible(true);
        return cartaRepository.save(carta);
    }

    private void parametro(String clave, String valor) throws Exception {
        ok(put("/api/configuracion/parametros/" + clave), "{\"valor\": \"" + valor + "\"}");
    }

    private String ok(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder peticion, String cuerpo) throws Exception {
        MvcResult r = ejecutar(peticion, cuerpo);
        assertEquals(200, r.getResponse().getStatus(), "Respuesta: " + r.getResponse().getContentAsString());
        return r.getResponse().getContentAsString();
    }

    private String error(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder peticion, String cuerpo) throws Exception {
        MvcResult r = ejecutar(peticion, cuerpo);
        assertEquals(400, r.getResponse().getStatus(), "Se esperaba un error de negocio");
        return r.getResponse().getContentAsString();
    }

    private MvcResult ejecutar(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder peticion, String cuerpo) throws Exception {
        peticion.session(sesionAdmin).characterEncoding("UTF-8");
        if (cuerpo != null) peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        return mvc.perform(peticion).andReturn();
    }

    private static BigDecimal decimal(String json, String ruta) {
        Object valor = JsonPath.read(json, ruta);
        return new BigDecimal(String.valueOf(valor));
    }
}
