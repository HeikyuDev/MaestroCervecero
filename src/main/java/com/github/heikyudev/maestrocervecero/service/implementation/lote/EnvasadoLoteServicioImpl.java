package com.github.heikyudev.maestrocervecero.service.implementation.lote;

import java.util.List;
import com.github.heikyudev.maestrocervecero.persistence.entity.audit.AccionAuditoria;
import com.github.heikyudev.maestrocervecero.persistence.entity.audit.ConceptoAuditoria;
import com.github.heikyudev.maestrocervecero.persistence.entity.barril.BarrilEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.barril.EstadoOperativoBarril;
import com.github.heikyudev.maestrocervecero.persistence.entity.equipamiento.FermentadorEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.EnvasadoLoteEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.EstadoEtapaLote;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.EstadoLote;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.EtapaLoteEntity;
import com.github.heikyudev.maestrocervecero.persistence.entity.lote.LoteEntity;
import com.github.heikyudev.maestrocervecero.persistence.enums.EstadoTransaccion;
import com.github.heikyudev.maestrocervecero.persistence.enums.TipoEtapa;
import com.github.heikyudev.maestrocervecero.persistence.repository.barril.IBarrilRepository;
import com.github.heikyudev.maestrocervecero.persistence.repository.barril.IDespachoBarrilRepository;
import com.github.heikyudev.maestrocervecero.persistence.repository.barril.IDevolucionBarrilRepository;
import com.github.heikyudev.maestrocervecero.persistence.repository.barril.IFallaBarrilRepository;
import com.github.heikyudev.maestrocervecero.persistence.repository.barril.IFraccionamientoBarrilRepository;
import com.github.heikyudev.maestrocervecero.persistence.repository.barril.ILimpiezaBarrilRepository;
import com.github.heikyudev.maestrocervecero.persistence.repository.barril.IMantenimientoBarrilRepository;
import com.github.heikyudev.maestrocervecero.persistence.repository.lote.IEnvasadoLoteRepository;
import com.github.heikyudev.maestrocervecero.persistence.repository.lote.IEtapaLoteRepository;
import com.github.heikyudev.maestrocervecero.persistence.repository.lote.ILoteRepository;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.lote.AnularEnvasadoLoteFormDTO;
import com.github.heikyudev.maestrocervecero.presentation.form_dto.lote.RegistrarEnvasadoLoteFormDTO;
import com.github.heikyudev.maestrocervecero.service.aspect.AuditableAction;
import com.github.heikyudev.maestrocervecero.service.exception.RecursoNoEncontradoException;
import com.github.heikyudev.maestrocervecero.service.exception.ReglaNegocioException;
import com.github.heikyudev.maestrocervecero.service.interfaces.lote.IEnvasadoLoteServicio;
import com.github.heikyudev.maestrocervecero.service.response_dto.lote.EnvasadoLoteResponseDTO;
import com.github.heikyudev.maestrocervecero.service.response_dto.lote.ResumenEnvasadoResponseDTO;
import com.github.heikyudev.maestrocervecero.util.mapper.lote.MapperEnvasadoLote;
import com.github.heikyudev.maestrocervecero.util.method.MetodosCicloVida;
import com.github.heikyudev.maestrocervecero.util.validacion.LimitesTecnicos;
import com.github.heikyudev.maestrocervecero.util.validacion.NormalizacionTexto;
import com.github.heikyudev.maestrocervecero.util.validacion.Redondeo;
import com.github.heikyudev.maestrocervecero.util.validacion.ValidacionesNumericas;
import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Implementación de {@link IEnvasadoLoteServicio}.
 */
@Service
@RequiredArgsConstructor
public class EnvasadoLoteServicioImpl implements IEnvasadoLoteServicio {

    private final IEnvasadoLoteRepository envasadoLoteRepository;
    private final IEtapaLoteRepository etapaLoteRepository;
    private final ILoteRepository loteRepository;
    private final IBarrilRepository barrilRepository;
    private final IFallaBarrilRepository fallaBarrilRepository;
    private final IMantenimientoBarrilRepository mantenimientoBarrilRepository;
    private final ILimpiezaBarrilRepository limpiezaBarrilRepository;
    private final IDespachoBarrilRepository despachoBarrilRepository;
    private final IDevolucionBarrilRepository devolucionBarrilRepository;
    private final IFraccionamientoBarrilRepository fraccionamientoBarrilRepository;

    private static final String CAMPO_FECHA_ENVASADO = "fechaEnvasado";
    private static final String SUJETO_FECHA_ENVASADO = "La fecha y hora del envasado";

    /**
     * Filtra los envasados de lote de una etapa de lote puntual.
     *
     * @param idEtapaLote El ID de la etapa de lote (obligatorio).
     * @param idBarril El ID del barril utilizado a filtrar, o {@code null} para no filtrar por él.
     * @param estado El estado transaccional a filtrar, o {@code null} para no filtrar por él.
     * @param pageable Configuración de paginación y ordenamiento.
     * @return {@link Page} que contiene los objetos {@link EnvasadoLoteResponseDTO} correspondientes.
     * @throws ReglaNegocioException Si no se informó la etapa de lote.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<EnvasadoLoteResponseDTO> filtrarEnvasadosLote(Long idEtapaLote, Long idBarril, EstadoTransaccion estado, Pageable pageable) {
        if (idEtapaLote == null) {
            throw new ReglaNegocioException("La etapa del lote es obligatoria");
        }
        return envasadoLoteRepository.filtrarEnvasadosLote(idEtapaLote, idBarril, estado, pageable)
                .map(MapperEnvasadoLote::toDTO);
    }

    /**
     * Busca y retorna un envasado de lote mediante su identificador único.
     *
     * @param id El ID del envasado.
     * @return El envasado correspondiente al ID.
     * @throws RecursoNoEncontradoException Si no existe un envasado con el ID especificado.
     */
    @Override
    @Transactional(readOnly = true)
    public EnvasadoLoteResponseDTO buscarPorId(Long id) {
        return MapperEnvasadoLote.toDTO(envasadoLoteRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el envasado de lote con ID: " + id)));
    }

    /**
     * Registra el traspaso de cerveza desde el fermentador hacia el barril seleccionado, durante
     * la etapa de Envasado de un lote.
     * <p>
     * El barril se busca bloqueado para escritura ({@code buscarPorIdParaCambiarEstadoOperativo}):
     * dos envasados registrados en simultáneo sobre el mismo barril no deben poder pasar ambos.
     * </p>
     * <p>
     * El barril pasa a {@code EN_USO} con la cantidad envasada como contenido: no admite otras operaciones hasta que el
     * lote se finalice ({@code LoteServicioImpl#finalizarEnvasado}), momento en que pasa a {@code CON_CERVEZA}. La fecha
     * y hora del envasado es la fecha de participación del barril en el lote: no puede ser futura, anterior al inicio de
     * la etapa de Envasado ni igual o anterior a la última operación o envasado registrado del barril.
     * </p>
     * <p>
     * Orden de locks: el lote (que en el orden canónico del módulo de lotes va después de la planificación, el
     * fermentador y la cola pendiente) y, recién después, el barril. Los barriles van siempre después del lote.
     * </p>
     * <p>
     * El único tope del envasado, además de la capacidad del barril, es la capacidad útil del
     * fermentador del lote: el total envasado registrado de la etapa (lo ya registrado más esta
     * cantidad) no puede superarla. Sí se puede envasar más que el volumen objetivo, porque la
     * producción real puede superar lo planificado. Las cantidades se comparan redondeadas a 4 decimales.
     * </p>
     *
     * @param idEtapaLote El ID de la etapa de lote sobre la que se registra el envasado (obligatorio; no lo tipea el usuario, lo resuelve el Controller a partir del contexto de la pantalla).
     * @param registrarEnvasadoLoteFormDTO Los datos del envasado a registrar.
     * @return El envasado registrado.
     * @throws RecursoNoEncontradoException Si la etapa de lote o el barril referenciados no existen.
     * @throws ReglaNegocioException Si no se informó el barril, si la cantidad a envasar no se informó,
     *                               no es un número mayor a 0 o supera el máximo técnico, si la fecha y hora del
     *                               envasado no se informó o es posterior a la actual (estas
     *                               validaciones se hacen antes de consultar nada), si la fecha es anterior al
     *                               inicio de la etapa de Envasado o no es posterior a la última operación o
     *                               envasado registrado del barril, si el lote no se
     *                               encuentra en estado EN_EJECUCION, si la etapa no está EN_CURSO,
     *                               si el tipo de etapa no admite registrar envasados, si el barril no
     *                               se encuentra en estado operativo DISPONIBLE, si la cantidad a
     *                               envasar supera la capacidad del barril seleccionado, o si el total
     *                               envasado en la etapa (sumando esta cantidad) superaría la capacidad
     *                               útil del fermentador del lote.
     */
    @Override
    @Transactional
    @AuditableAction(accion = AccionAuditoria.CREAR, conceptoAuditoria = ConceptoAuditoria.ENVASADO_LOTE)
    public EnvasadoLoteResponseDTO registrarEnvasadoLote(Long idEtapaLote, RegistrarEnvasadoLoteFormDTO registrarEnvasadoLoteFormDTO) {
        // 1. Validar los datos del formulario antes de consultar nada: el barril y la cantidad a envasar
        Long idBarril = registrarEnvasadoLoteFormDTO.getIdBarril();
        if (idBarril == null) {
            throw new ReglaNegocioException("El barril es obligatorio");
        }
        double cantidad = validarCantidadAEnvasar(registrarEnvasadoLoteFormDTO.getCantidad());
        LocalDateTime fechaEnvasado = registrarEnvasadoLoteFormDTO.getFechaEnvasado();
        if (fechaEnvasado == null) {
            throw new ReglaNegocioException("La fecha y hora del envasado es obligatoria", CAMPO_FECHA_ENVASADO);
        }
        MetodosCicloVida.validarFechaNoFutura(SUJETO_FECHA_ENVASADO, fechaEnvasado, CAMPO_FECHA_ENVASADO);

        // 2. Validar que la etapa de lote esté registrada en el sistema y habilitada para envasar. El lote
        //    se bloquea para escritura antes de validarlo: no puede intercalarse con otro envasado, con la
        //    anulación de un envasado, con la finalización del envasado ni con la cancelación del mismo lote
        Long idLote = etapaLoteRepository.buscarIdLoteDeLaEtapa(idEtapaLote)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la etapa de lote con ID: " + idEtapaLote));
        LoteEntity lote = bloquearLote(idLote);
        EtapaLoteEntity etapaLote = etapaLoteRepository.findById(idEtapaLote)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la etapa de lote con ID: " + idEtapaLote));
        validarEtapaHabilitadaParaEnvasado(etapaLote, lote);
        // Se compara al minuto: el formulario envía la fecha sin segundos y el inicio de la etapa los conserva
        if (etapaLote.getFechaInicio() != null
                && fechaEnvasado.isBefore(etapaLote.getFechaInicio().truncatedTo(ChronoUnit.MINUTES))) {
            throw new ReglaNegocioException(SUJETO_FECHA_ENVASADO + " no puede ser anterior al inicio de la etapa de Envasado del lote", CAMPO_FECHA_ENVASADO);
        }

        // 3. Validar que el barril esté registrado en el sistema, bloqueándolo para escritura
        BarrilEntity barril = barrilRepository.buscarPorIdParaCambiarEstadoOperativo(idBarril)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el barril con ID: " + idBarril));

        // 4. Validar que el barril se encuentre en estado operativo DISPONIBLE
        if (barril.getEstadoOperativo() != EstadoOperativoBarril.DISPONIBLE) {
            throw new ReglaNegocioException("El barril debe encontrarse en estado operativo Disponible para poder envasar en él");
        }

        // 5. Validar que la fecha del envasado sea posterior a la última operación o envasado registrado del barril
        MetodosCicloVida.validarFechaPosteriorAUltimaOperacion(
                SUJETO_FECHA_ENVASADO,
                fechaEnvasado,
                "barril",
                CAMPO_FECHA_ENVASADO,
                fallaBarrilRepository.buscarFechaUltimaFallaRegistrada(idBarril).orElse(null),
                mantenimientoBarrilRepository.buscarFechaUltimoMantenimientoRegistrado(idBarril).orElse(null),
                limpiezaBarrilRepository.buscarFechaUltimaLimpiezaRegistrada(idBarril).orElse(null),
                despachoBarrilRepository.buscarFechaUltimoDespachoRegistrado(idBarril).orElse(null),
                devolucionBarrilRepository.buscarFechaUltimaDevolucionRegistrada(idBarril).orElse(null),
                fraccionamientoBarrilRepository.buscarFechaUltimoFraccionamientoRegistrado(idBarril).orElse(null),
                envasadoLoteRepository.buscarFechaUltimoEnvasadoRegistrado(idBarril).orElse(null));

        // 6. Validar que la cantidad a envasar no supere la capacidad del barril seleccionado
        double capacidadBarril = Redondeo.redondear(barril.getCapacidad());
        if (cantidad > capacidadBarril) {
            throw new ReglaNegocioException("La cantidad a envasar no puede superar la capacidad del barril seleccionado ("
                    + ValidacionesNumericas.formatearNumero(capacidadBarril) + " L)");
        }

        // 7. Validar que el total envasado en esta etapa (lo ya registrado más esta cantidad) no supere la
        //    capacidad útil del fermentador del lote. Es el único tope: se puede envasar más que el volumen objetivo
        double capacidadUtilFermentador = Redondeo.redondear(obtenerCapacidadUtilFermentador(etapaLote, lote));
        double totalEnvasadoPrevio = Redondeo.redondear(envasadoLoteRepository.sumarCantidadEnvasadaRegistrada(idEtapaLote));
        if (Redondeo.redondear(totalEnvasadoPrevio + cantidad) > capacidadUtilFermentador) {
            double disponibleParaEnvasar = Math.max(0.0, Redondeo.redondear(capacidadUtilFermentador - totalEnvasadoPrevio));
            throw new ReglaNegocioException("La cantidad a envasar supera la capacidad útil del fermentador (quedan "
                    + ValidacionesNumericas.formatearNumero(disponibleParaEnvasar) + " L disponibles para envasar)");
        }

        // 8. El barril pasa a contener la cerveza envasada y queda En uso hasta que el lote se finalice
        barril.setEstadoOperativo(EstadoOperativoBarril.EN_USO);
        barril.setContenidoActual(cantidad);
        barrilRepository.save(barril);

        // 9. Registrar el envasado y persistir
        EnvasadoLoteEntity envasadoLote = EnvasadoLoteEntity.builder()
                .cantidadEnvasada(cantidad)
                .fechaEnvasado(fechaEnvasado)
                .estado(EstadoTransaccion.REGISTRADO)
                .etapaLote(etapaLote)
                .barril(barril)
                .build();

        return MapperEnvasadoLote.toDTO(envasadoLoteRepository.save(envasadoLote));
    }

    /**
     * Anula un envasado de lote existente, revirtiendo el traspaso: el barril vuelve a estar
     * vacío y disponible. Solo procede mientras el barril sigue {@code EN_USO}, es decir, con el lote en ejecución.
     * <p>
     * El barril se busca bloqueado para escritura ({@code buscarPorIdParaCambiarEstadoOperativo}),
     * por el mismo motivo de concurrencia que en {@code registrarEnvasadoLote}.
     * </p>
     *
     * @param id El ID del envasado de lote a anular.
     * @param anularEnvasadoLoteFormDTO Los datos de la anulación (motivo).
     * @return El envasado de lote anulado.
     * @throws RecursoNoEncontradoException Si el envasado de lote o el barril asociado no existen.
     * @throws ReglaNegocioException Si el motivo de anulación no fue informado, si el envasado no
     *                               se encuentra en estado REGISTRADO, si el lote asociado no se
     *                               encuentra en estado EN_EJECUCION, o si el barril asociado ya
     *                               no se encuentra En uso con su contenido intacto.
     */
    @Override
    @Transactional
    @AuditableAction(accion = AccionAuditoria.ANULAR, conceptoAuditoria = ConceptoAuditoria.ENVASADO_LOTE)
    public EnvasadoLoteResponseDTO anularEnvasadoLote(Long id, AnularEnvasadoLoteFormDTO anularEnvasadoLoteFormDTO) {
        // 1. Validar que se haya informado el motivo de anulación
        String motivoAnulacion = NormalizacionTexto.nombrePropio(anularEnvasadoLoteFormDTO.getMotivoAnulacion());
        if (motivoAnulacion == null || motivoAnulacion.isEmpty()) {
            throw new ReglaNegocioException("El motivo de anulación es obligatorio");
        }
        ValidacionesNumericas.validarLongitudMaxima(motivoAnulacion, LimitesTecnicos.LONGITUD_MAXIMA_MOTIVO, "El motivo de anulación");

        // 2. Validar que el envasado de lote esté registrado en el sistema, bloqueando antes su lote para que la anulación
        //    no se intercale con otro envasado, con la finalización del envasado ni con la cancelación del lote
        Long idLote = envasadoLoteRepository.buscarIdLoteDelEnvasado(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el envasado de lote con ID: " + id));
        LoteEntity lote = bloquearLote(idLote);
        EnvasadoLoteEntity envasadoLote = envasadoLoteRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el envasado de lote con ID: " + id));

        // 3. Validar que el envasado se encuentre en estado REGISTRADO
        if (envasadoLote.getEstado() != EstadoTransaccion.REGISTRADO) {
            throw new ReglaNegocioException("Solo se pueden anular envasados en estado Registrado");
        }

        // 4. Validar que el lote asociado se encuentre en estado EN_EJECUCION
        if (lote.getEstado() != EstadoLote.EN_EJECUCION) {
            throw new ReglaNegocioException("El lote debe encontrarse en estado En ejecución para poder anular un envasado");
        }

        // 5. Recuperar el barril bloqueado para escritura y validar que mantenga su contenido intacto
        BarrilEntity barril = barrilRepository.buscarPorIdParaCambiarEstadoOperativo(envasadoLote.getBarril().getId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el barril con ID: " + envasadoLote.getBarril().getId()));

        if (barril.getEstadoOperativo() != EstadoOperativoBarril.EN_USO
                || !barril.getContenidoActual().equals(envasadoLote.getCantidadEnvasada())) {
            throw new ReglaNegocioException("No se puede anular el envasado porque el barril asociado ya no mantiene su contenido intacto");
        }

        // 6. Revertir el barril: vuelve a estar vacío y disponible
        barril.setEstadoOperativo(EstadoOperativoBarril.DISPONIBLE);
        barril.setContenidoActual(0.0);
        barrilRepository.save(barril);

        // 7. Aplicar la anulación sobre el envasado y persistir
        envasadoLote.setEstado(EstadoTransaccion.ANULADO);
        envasadoLote.setFechaAnulacion(LocalDateTime.now());
        envasadoLote.setMotivoAnulacion(motivoAnulacion);

        return MapperEnvasadoLote.toDTO(envasadoLoteRepository.save(envasadoLote));
    }

    /**
     * Valida la cantidad a envasar y la devuelve redondeada a la escala de las cantidades
     * ({@link LimitesTecnicos#ESCALA_CANTIDADES} decimales): debe informarse, ser un número finito
     * mayor a 0 (una vez redondeada) y no superar el máximo técnico. No consulta nada.
     *
     * @return La cantidad a envasar redondeada.
     * @throws ReglaNegocioException Si la cantidad es nula, no es un número mayor a 0 o supera el máximo técnico.
     */
    private double validarCantidadAEnvasar(Double cantidad) {
        if (cantidad == null) {
            throw new ReglaNegocioException("La cantidad a envasar es obligatoria");
        }
        double cantidadRedondeada = Redondeo.redondear(cantidad);
        if (cantidadRedondeada <= 0) {
            throw new ReglaNegocioException("La cantidad a envasar debe ser mayor a 0");
        }
        ValidacionesNumericas.validarMayorACeroConMaximo(cantidadRedondeada, LimitesTecnicos.CANTIDAD_ENVASADA_MAXIMA_LITROS,
                "La cantidad a envasar", "litros");
        return cantidadRedondeada;
    }

    /**
     * Resuelve la capacidad útil del fermentador del lote: la de la instantánea de escalado tomada al registrar el lote
     * y, si el lote no tiene instantánea, la vigente del fermentador.
     */
    private double obtenerCapacidadUtilFermentador(EtapaLoteEntity etapaEnvasado, LoteEntity lote) {
        if (lote.getEscaladoLote() != null) {
            return lote.getEscaladoLote().getCapacidadUtilFermentador();
        }
        return obtenerFermentador(etapaEnvasado).getCapacidadUtil();
    }

    /**
     * Resuelve el fermentador del lote: el equipamiento de su etapa de Envasado, que es el mismo de
     * Fermentación y Maduración. La relación de la etapa es perezosa, por lo que el equipamiento puede
     * ser un proxy de Hibernate de la clase abstracta {@code EquipamientoEntity}, que no es instancia de
     * {@code FermentadorEntity}: se desenvuelve ({@link Hibernate#unproxy(Object)}) antes de verificar su tipo.
     *
     * @param etapaEnvasado La etapa de Envasado del lote.
     * @return El fermentador de la etapa.
     * @throws ReglaNegocioException Si el equipamiento de la etapa no es un fermentador (dato corrupto:
     *                               no debería ocurrir bajo el invariante del dominio).
     */
    private FermentadorEntity obtenerFermentador(EtapaLoteEntity etapaEnvasado) {
        if (Hibernate.unproxy(etapaEnvasado.getEquipamiento()) instanceof FermentadorEntity fermentador) {
            return fermentador;
        }
        throw new ReglaNegocioException("La etapa de Envasado del lote " + etapaEnvasado.getLote().getId()
                + " no tiene un fermentador asociado como equipamiento");
    }

    /**
     * Recupera un lote bloqueándolo para escritura, para serializar las operaciones que modifican
     * su total envasado o su estado.
     *
     * @param idLote El ID del lote.
     * @return El lote bloqueado.
     * @throws RecursoNoEncontradoException Si no existe un lote con el ID especificado.
     */
    private LoteEntity bloquearLote(Long idLote) {
        return loteRepository.buscarPorIdParaActualizar(idLote)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el lote con ID: " + idLote));
    }

    /**
     * Valida que una etapa de lote esté habilitada para registrar envasados: el lote asociado
     * debe estar EN_EJECUCION, la etapa debe ser la etapa actual del lote (EN_CURSO), y su tipo de
     * etapa debe admitir el registro de envasados (solo ENVASADO lo admite).
     *
     * @param etapaLote La etapa de lote a validar.
     * @param lote El lote de la etapa, recuperado bloqueado para escritura.
     * @throws ReglaNegocioException Si alguna de las tres condiciones no se cumple.
     */
    private void validarEtapaHabilitadaParaEnvasado(EtapaLoteEntity etapaLote, LoteEntity lote) {
        if (lote.getEstado() != EstadoLote.EN_EJECUCION) {
            throw new ReglaNegocioException("El lote debe encontrarse en estado En ejecución para poder registrar un envasado");
        }

        if (etapaLote.getEstado() != EstadoEtapaLote.EN_CURSO) {
            throw new ReglaNegocioException("La etapa debe estar en curso para poder registrar un envasado");
        }

        TipoEtapa tipoEtapa = etapaLote.getEtapa();
        if (!tipoEtapa.isPermiteRegistrarEnvasado()) {
            throw new ReglaNegocioException("La etapa " + tipoEtapa.getEtiqueta() + " no admite el registro de envasados");
        }
    }

    /**
     * Resume el envasado de una etapa de Envasado frente a la capacidad útil del fermentador y al volumen objetivo.
     */
    @Override
    @Transactional(readOnly = true)
    public ResumenEnvasadoResponseDTO resumirEnvasado(Long idEtapaLote) {
        if (idEtapaLote == null) {
            throw new ReglaNegocioException("La etapa del lote es obligatoria");
        }
        EtapaLoteEntity etapaLote = etapaLoteRepository.findById(idEtapaLote)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la etapa de lote con ID: " + idEtapaLote));
        if (!etapaLote.getEtapa().isPermiteRegistrarEnvasado()) {
            throw new ReglaNegocioException("La etapa " + etapaLote.getEtapa().getEtiqueta() + " no admite el registro de envasados");
        }

        FermentadorEntity fermentador = obtenerFermentador(etapaLote);
        double capacidadUtil = Redondeo.redondear(obtenerCapacidadUtilFermentador(etapaLote, etapaLote.getLote()));
        double totalEnvasado = Redondeo.redondear(envasadoLoteRepository.sumarCantidadEnvasadaRegistrada(idEtapaLote));
        double volumenObjetivo = Redondeo.redondear(etapaLote.getLote().getVolumenObjetivo());

        return ResumenEnvasadoResponseDTO.builder()
                .totalEnvasado(totalEnvasado)
                .capacidadUtilFermentador(capacidadUtil)
                .restante(Math.max(0.0, Redondeo.redondear(capacidadUtil - totalEnvasado)))
                .excesoSobreVolumenObjetivo(Math.max(0.0, Redondeo.redondear(totalEnvasado - volumenObjetivo)))
                .identificadorFermentador(fermentador.getIdentificadorInterno())
                .volumenObjetivo(volumenObjetivo)
                .build();
    }

    /**
     * Indica si el lote tiene envasados en estado REGISTRADO.
     */
    @Override
    @Transactional(readOnly = true)
    public boolean existenEnvasadosRegistrados(Long idLote) {
        if (idLote == null) {
            throw new ReglaNegocioException("El lote es obligatorio");
        }
        if (!loteRepository.existsById(idLote)) {
            throw new RecursoNoEncontradoException("No se encontró el lote con ID: " + idLote);
        }
        return envasadoLoteRepository.existsByEtapaLote_Lote_IdAndEstado(idLote, EstadoTransaccion.REGISTRADO);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public List<EnvasadoLoteResponseDTO> listarEnvasadosDelLote(Long idLote) {
        return envasadoLoteRepository.listarDelLote(idLote).stream().map(MapperEnvasadoLote::toDTO).toList();
    }
}
