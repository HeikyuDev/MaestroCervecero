package com.github.heikyudev.maestrocervecero.integracion;

import com.github.heikyudev.maestrocervecero.persistence.entity.ingreso_insumo.AjusteInsumoEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.ingreso_insumo.IngresoInsumoEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.ingreso_insumo.LoteInsumoEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.ingreso_insumo.TipoAjuste;
import com.github.heikyudev.maestrocervecero.persistence.entity.ingreso_insumo.TipoIngreso;
import com.github.heikyudev.maestrocervecero.persistence.entity.orden_compra.OrdenCompraEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.usuario.Rol;
import com.github.heikyudev.maestrocervecero.persistence.enums.EstadoSolicitud;
import com.github.heikyudev.maestrocervecero.persistence.enums.EstadoTransaccion;
import com.github.heikyudev.maestrocervecero.persistence.enums.UnidadDeMedida;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.validation.BindingResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Compras y stock de punta a punta por los Controllers: alta de proveedor, orden de compra, ingreso de insumo por
 * compra (con la finalización automática de la orden y su reapertura al anular), ingreso directo y ajuste de stock.
 */
class ComprasStockIntegracionTest extends IntegracionBase {

    private static final String CUIT = "20123456789";
    private static final String CUIT_GUARDADO = "20-12345678-9";
    private static final String LOTE_COMPRA = "MAL-OC-1";

    private Long idMalta;
    private Long idPlanificacion;

    @BeforeEach
    void prepararMaestros() {
        idMalta = crearMalta("Malta Pale Compras Integracion");
        Long idReceta = crearReceta("Pale Ale Compras Integracion", idMalta,
                crearLupulo("Lupulo Compras Integracion"), crearLevadura("Levadura Compras Integracion"));
        idPlanificacion = crearPlanificacion(idReceta);
    }

    @Test
    @DisplayName("CP-INT-COM-01: proveedor, orden de compra e ingreso total por el Controller: se crea el lote de insumo con la cantidad en kg y el costo por kg, y la orden queda Finalizada automáticamente")
    void ingresoTotal_debeCrearElStockYFinalizarLaOrden() throws Exception {
        OrdenDeCompra orden = registrarProveedorYOrden();

        registrarIngresoPorCompra(orden, 2)
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();

        LoteInsumoEntity lote = loteInsumoDe(idMalta, LOTE_COMPRA);
        assertThat(lote.getCantidadActual()).isEqualTo(50.0);
        assertThat(lote.getCantidadReservada()).isZero();
        assertThat(lote.getCostoUnitarioPPP()).isEqualByComparingTo("40");
        IngresoInsumoEntity ingreso = ingresosDelLote(lote.getId()).getFirst();
        assertThat(ingreso.getTipoIngreso()).isEqualTo(TipoIngreso.COMPRA);
        assertThat(ingreso.getEstado()).isEqualTo(EstadoTransaccion.REGISTRADO);
        assertThat(ingreso.getCantidadRecibida()).isEqualTo(50.0);
        assertThat(ingreso.getDetalleCompra().getId()).isEqualTo(orden.idDetalle());
        OrdenCompraEntity ordenFinal = entityManager.find(OrdenCompraEntity.class, orden.idOrden());
        assertThat(ordenFinal.getEstado()).isEqualTo(EstadoSolicitud.FINALIZADA);
        assertThat(ordenFinal.getFechaFinalizacion()).isNotNull();
        assertThat(ordenFinal.getMotivoFinalizacion()).isNull();
    }

    @Test
    @DisplayName("CP-INT-COM-02: anular el ingreso que completó la orden la reabre (Pendiente, sin fecha de finalización), revierte el stock y deja el ingreso Anulado")
    void anularIngreso_debeReabrirLaOrdenYRevertirElStock() throws Exception {
        OrdenDeCompra orden = registrarProveedorYOrden();
        registrarIngresoPorCompra(orden, 2).andExpect(status().is3xxRedirection());
        Long idLote = loteInsumoDe(idMalta, LOTE_COMPRA).getId();
        Long idIngreso = ingresosDelLote(idLote).getFirst().getId();

        mockMvc.perform(post("/ingresos-insumo/" + idIngreso + "/anular").with(como(Rol.ENCARGADO_DE_DEPOSITO)).with(csrf())
                        .param("motivo", "Mercaderia devuelta al proveedor"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();

        assertThat(loteInsumo(idLote).getCantidadActual()).isZero();
        IngresoInsumoEntity ingreso = entityManager.find(IngresoInsumoEntity.class, idIngreso);
        assertThat(ingreso.getEstado()).isEqualTo(EstadoTransaccion.ANULADO);
        assertThat(ingreso.getMotivoAnulacion()).isEqualTo("Mercaderia devuelta al proveedor");
        OrdenCompraEntity ordenFinal = entityManager.find(OrdenCompraEntity.class, orden.idOrden());
        assertThat(ordenFinal.getEstado()).isEqualTo(EstadoSolicitud.PENDIENTE);
        assertThat(ordenFinal.getFechaFinalizacion()).isNull();
    }

    @Test
    @DisplayName("CP-INT-COM-03: un ingreso que supera las unidades pendientes del ítem se rechaza en el formulario y no crea lote de insumo ni ingreso; la orden sigue Pendiente")
    void ingresoQueSuperaLoPendiente_debeRechazarse() throws Exception {
        OrdenDeCompra orden = registrarProveedorYOrden();

        registrarIngresoPorCompra(orden, 3)
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrorCode("ingresoForm", "cantidadPresentaciones", "reglaNegocio"));
        sincronizar();

        assertThat(contar("SELECT COUNT(*) FROM lote_insumo WHERE insumo_id = ?", idMalta)).isZero();
        assertThat(contar("SELECT COUNT(*) FROM ingreso_insumo WHERE detalle_compra_id = ?", orden.idDetalle())).isZero();
        assertThat(entityManager.find(OrdenCompraEntity.class, orden.idOrden()).getEstado()).isEqualTo(EstadoSolicitud.PENDIENTE);
    }

    @Test
    @DisplayName("CP-INT-COM-04: un ingreso directo por el Controller crea el lote de insumo con la cantidad y el costo informados, sin orden de compra")
    void ingresoDirecto_debeCrearElStock() throws Exception {
        LocalDate vencimiento = LocalDate.now().plusMonths(8);

        mockMvc.perform(post("/ingresos-insumo/directo").with(como(Rol.ENCARGADO_DE_DEPOSITO)).with(csrf())
                        .param("idInsumo", idMalta.toString())
                        .param("identificacionLoteProveedor", "MAL-DIR-1")
                        .param("cantidadRecibida", "120.5")
                        .param("costoUnitario", "35.25")
                        .param("fechaIngreso", LocalDate.now().toString())
                        .param("fechaVencimiento", vencimiento.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("tipo", "success"));
        sincronizar();

        LoteInsumoEntity lote = loteInsumoDe(idMalta, "MAL-DIR-1");
        assertThat(lote.getCantidadActual()).isEqualTo(120.5);
        assertThat(lote.getCostoUnitarioPPP()).isEqualByComparingTo("35.25");
        assertThat(lote.getFechaVencimiento()).isEqualTo(vencimiento);
        IngresoInsumoEntity ingreso = ingresosDelLote(lote.getId()).getFirst();
        assertThat(ingreso.getTipoIngreso()).isEqualTo(TipoIngreso.DIRECTO);
        assertThat(ingreso.getDetalleCompra()).isNull();
        assertThat(ingreso.getEstado()).isEqualTo(EstadoTransaccion.REGISTRADO);
    }

    @Test
    @DisplayName("CP-INT-COM-05: un ajuste de egreso por el Controller descuenta la cantidad del lote de insumo y queda Registrado")
    void ajusteEgreso_debeDescontarElStock() throws Exception {
        Long idLote = ingresarStock(idMalta, "MAL-AJ-1", 100.0, LocalDate.now().plusYears(1));
        Long idMotivo = crearMotivoAjuste("Merma Integracion", TipoAjuste.EGRESO);

        mockMvc.perform(post("/ajustes-insumo").with(como(Rol.ENCARGADO_DE_DEPOSITO)).with(csrf())
                        .param("idLoteInsumo", idLote.toString())
                        .param("idMotivoAjuste", idMotivo.toString())
                        .param("cantidad", "15")
                        .param("observacion", "Bolsa rota en el deposito"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/ajustes-insumo"));
        sincronizar();

        assertThat(loteInsumo(idLote).getCantidadActual()).isEqualTo(85.0);
        assertThat(ajustesDelLote(idLote)).singleElement().satisfies(ajuste -> {
            assertThat(ajuste.getCantidad()).isEqualTo(15.0);
            assertThat(ajuste.getEstado()).isEqualTo(EstadoTransaccion.REGISTRADO);
            assertThat(ajuste.getMotivoAjuste().getId()).isEqualTo(idMotivo);
        });
    }

    @Test
    @DisplayName("CP-INT-COM-06: un ajuste de egreso mayor a la cantidad disponible se rechaza en el formulario y el stock no cambia")
    void ajusteEgresoMayorAlDisponible_debeRechazarse() throws Exception {
        Long idLote = ingresarStock(idMalta, "MAL-AJ-2", 100.0, LocalDate.now().plusYears(1));
        Long idMotivo = crearMotivoAjuste("Merma Integracion", TipoAjuste.EGRESO);

        MvcResult resultado = mockMvc.perform(post("/ajustes-insumo").with(como(Rol.ENCARGADO_DE_DEPOSITO)).with(csrf())
                        .param("idLoteInsumo", idLote.toString())
                        .param("idMotivoAjuste", idMotivo.toString())
                        .param("cantidad", "150")
                        .param("observacion", "Merma mayor al stock"))
                .andExpect(status().isOk())
                .andExpect(view().name("ingreso_insumo/ajuste-form"))
                .andReturn();
        sincronizar();

        // El rechazo del Service no indica campo: queda como error general del formulario con el código reglaNegocio
        BindingResult errores = (BindingResult) resultado.getModelAndView().getModel().get(BindingResult.MODEL_KEY_PREFIX + "ajusteForm");
        assertThat(errores.getFieldErrors()).isEmpty();
        assertThat(errores.getGlobalErrors()).singleElement().satisfies(error -> {
            assertThat(error.getCode()).isEqualTo("reglaNegocio");
            assertThat(error.getDefaultMessage()).isEqualTo("La cantidad a descontar no puede superar la cantidad actual del lote de insumo (100 kg)");
        });

        assertThat(loteInsumo(idLote).getCantidadActual()).isEqualTo(100.0);
        assertThat(ajustesDelLote(idLote)).isEmpty();
    }

    // ==================== Apoyo ====================

    /**
     * El gerente de compras da de alta el proveedor (con la malta en bolsas de 25 kg en su catálogo) y registra una
     * orden de compra de 2 bolsas a $1000 cada una para la planificación, ambos por el Controller.
     */
    private OrdenDeCompra registrarProveedorYOrden() throws Exception {
        Long idPresentacion = crearPresentacionComercial("Bolsa 25 kg Integracion", 25.0, UnidadDeMedida.KILOGRAMO);
        Long idLocalidad = crearLocalidad();

        mockMvc.perform(post("/proveedores").with(como(Rol.GERENTE_DE_COMPRAS)).with(csrf())
                        .param("version.razonSocial", "Malteria Integracion SA")
                        .param("version.nombreComercial", "Malteria Integracion")
                        .param("version.cuit", CUIT)
                        .param("version.telefono", "3517654321")
                        .param("version.email", "ventas@malteria.test")
                        .param("version.direccion", "Ruta 9 km 10")
                        .param("version.idLocalidad", idLocalidad.toString())
                        .param("version.catalogoProveedor[0].idPresentacionComercial", idPresentacion.toString())
                        .param("version.catalogoProveedor[0].idInsumo", idMalta.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/proveedores"));
        Long idProveedor = entityManager.createQuery("SELECT v.proveedor.id FROM VersionProveedorEntity v "
                        + "WHERE v.cuit = :cuit AND v.esUltimaVersion = true", Long.class)
                .setParameter("cuit", CUIT_GUARDADO).getSingleResult();
        Long idCatalogo = entityManager.createQuery("SELECT c.id FROM CatalogoProveedorEntity c WHERE c.version.proveedor.id = :id", Long.class)
                .setParameter("id", idProveedor).getSingleResult();

        MvcResult resultado = mockMvc.perform(post("/ordenes-compra").with(como(Rol.GERENTE_DE_COMPRAS)).with(csrf())
                        .param("fechaEntregaEstimada", LocalDate.now().plusDays(7).toString())
                        .param("idPlanificacionProduccion", idPlanificacion.toString())
                        .param("idProveedor", idProveedor.toString())
                        .param("detallesCompra[0].cantidad", "2")
                        .param("detallesCompra[0].costoUnitario", "1000")
                        .param("detallesCompra[0].idCatalogoProveedor", idCatalogo.toString()))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        Long idOrden = Long.valueOf(resultado.getResponse().getRedirectedUrl().substring("/ordenes-compra/".length()));
        sincronizar();

        OrdenCompraEntity orden = entityManager.find(OrdenCompraEntity.class, idOrden);
        assertThat(orden.getEstado()).isEqualTo(EstadoSolicitud.PENDIENTE);
        assertThat(orden.getDetallesCompra()).singleElement().satisfies(detalle -> {
            assertThat(detalle.getCantidad()).isEqualTo(2);
            assertThat(detalle.getCostoUnitario()).isEqualByComparingTo(new BigDecimal("1000"));
        });
        return new OrdenDeCompra(idOrden, orden.getDetallesCompra().getFirst().getId());
    }

    private ResultActions registrarIngresoPorCompra(OrdenDeCompra orden, int presentaciones) throws Exception {
        return mockMvc.perform(post("/ingresos-insumo/compra").with(como(Rol.ENCARGADO_DE_DEPOSITO)).with(csrf())
                .param("idOrdenCompra", orden.idOrden().toString())
                .param("idDetalleCompra", orden.idDetalle().toString())
                .param("identificacionLoteProveedor", LOTE_COMPRA)
                .param("fechaIngreso", LocalDate.now().toString())
                .param("cantidadPresentaciones", String.valueOf(presentaciones))
                .param("fechaVencimiento", LocalDate.now().plusYears(1).toString()));
    }

    private List<IngresoInsumoEntity> ingresosDelLote(Long idLote) {
        entityManager.flush();
        return entityManager.createQuery("SELECT i FROM IngresoInsumoEntity i WHERE i.loteInsumo.id = :id ORDER BY i.id", IngresoInsumoEntity.class)
                .setParameter("id", idLote).getResultList();
    }

    private List<AjusteInsumoEntity> ajustesDelLote(Long idLote) {
        entityManager.flush();
        return entityManager.createQuery("SELECT a FROM AjusteInsumoEntity a WHERE a.loteInsumo.id = :id ORDER BY a.id", AjusteInsumoEntity.class)
                .setParameter("id", idLote).getResultList();
    }

    private record OrdenDeCompra(Long idOrden, Long idDetalle) {
    }
}
