package com.gotremi.modules.condominio.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum CondominioErrorCode {

    // ========================================================================
    // CASAS (COND-CASA-*)
    // ========================================================================
    SUCCESS_CASA("COND-CASA-000", HttpStatus.OK, "Operación sobre casa ejecutada exitosamente."),
    ERR_CASA_NUMERO_INVALIDO("COND-CASA-002", HttpStatus.BAD_REQUEST, "El número identificador de la casa es obligatorio y debe tener formato válido."),
    ERR_CASA_DATOS_INVALIDOS("COND-CASA-003", HttpStatus.BAD_REQUEST, "Los datos de la unidad residencial (metraje, cuota o tipo) son inválidos."),
    ERR_CASA_NOT_FOUND("COND-CASA-004", HttpStatus.NOT_FOUND, "La casa especificada no existe en el condominio actual."),
    ERR_CASA_DUPLICADA("COND-CASA-005", HttpStatus.CONFLICT, "Ya existe una casa registrada con ese número en este condominio."),
    ERR_CASA_INACTIVA("COND-CASA-006", HttpStatus.BAD_REQUEST, "La casa se encuentra inactiva o suspendida para esta operación."),

    // ========================================================================
    // VINCULACIÓN DE RESIDENTES (COND-VINC-*)
    // ========================================================================
    SUCCESS_VINCULACION("COND-VINC-000", HttpStatus.OK, "Operación de vinculación de residente procesada exitosamente."),
    ERR_VINC_RELACION_INVALIDA("COND-VINC-002", HttpStatus.BAD_REQUEST, "El tipo de relación o parentesco del residente no es válido."),
    ERR_VINC_COMPROBANTE_REQUERIDO("COND-VINC-003", HttpStatus.BAD_REQUEST, "El documento o comprobante de acreditación es obligatorio."),
    ERR_VINC_NOT_FOUND("COND-VINC-004", HttpStatus.NOT_FOUND, "La solicitud de vinculación de residente no fue encontrada."),
    ERR_VINC_SOLICITUD_DUPLICADA("COND-VINC-005", HttpStatus.CONFLICT, "El usuario ya cuenta con una solicitud o vinculación activa para esta casa."),
    ERR_VINC_NO_AUTORIZADO_APROBAR("COND-VINC-006", HttpStatus.FORBIDDEN, "Solo el propietario principal o la administración pueden aprobar esta solicitud."),
    ERR_VINC_YA_RESUELTA("COND-VINC-007", HttpStatus.CONFLICT, "La solicitud ya fue aprobada o rechazada previamente."),
    ERR_VINC_SOLICITUD_NO_CANCELABLE("COND-VINC-008", HttpStatus.CONFLICT, "La solicitud no puede ser cancelada en su estatus actual."),
    ERR_VINC_NO_AUTORIZADO_CANCELAR("COND-VINC-009", HttpStatus.FORBIDDEN, "Solo el usuario solicitante o un administrador pueden cancelar esta solicitud."),
    ERR_VINC_CASA_NO_APROBADA_FAVORITA("COND-VINC-010", HttpStatus.CONFLICT, "Solo es posible marcar como favorita una casa con vinculación aprobada y activa."),

    // ========================================================================
    // CARGOS Y COBRANZA (COND-CARG-*)
    // ========================================================================
    SUCCESS_CARGO("COND-CARG-000", HttpStatus.OK, "Cargo o consulta de cobranza ejecutada exitosamente."),
    ERR_CARGO_MONTO_INVALIDO("COND-CARG-002", HttpStatus.BAD_REQUEST, "El monto del cargo debe ser mayor a cero."),
    ERR_CARGO_FECHA_INVALIDA("COND-CARG-003", HttpStatus.BAD_REQUEST, "La fecha de vencimiento no puede ser anterior a la fecha de emisión."),
    ERR_CARGO_NOT_FOUND("COND-CARG-004", HttpStatus.NOT_FOUND, "El cargo o cuenta por cobrar solicitada no existe."),
    ERR_CARGO_YA_LIQUIDADO("COND-CARG-005", HttpStatus.CONFLICT, "El cargo ya se encuentra totalmente liquidado o cancelado."),
    ERR_CARGO_PERIODO_RECURRENTE_NO_PERMITIDO("COND-CARG-006", HttpStatus.BAD_REQUEST, "Operación bloqueada por seguridad contable: no se permite emitir o reconciliar cargos recurrentes para fechas futuras ni fuera del período mensual en curso."),
    ERR_CARGO_MULTA_REQUIERE_MODULO_MULTAS("COND-CARG-007", HttpStatus.BAD_REQUEST, "Las multas deben emitirse desde el módulo de Multas e Infracciones (/api/v1/condominio/multas) para garantizar evidencia y trazabilidad."),

    // ========================================================================
    // PAGOS Y PASARELAS (COND-PAGO-*)
    // ========================================================================
    SUCCESS_PAGO("COND-PAGO-000", HttpStatus.OK, "Pago o preferencia procesada exitosamente."),
    ERR_PAGO_MONTO_INVALIDO("COND-PAGO-002", HttpStatus.BAD_REQUEST, "El monto del pago es inválido o menor al mínimo permitido."),
    ERR_PAGO_METODO_NO_SOPORTADO("COND-PAGO-003", HttpStatus.BAD_REQUEST, "El método de pago indicado no es soportado."),
    ERR_PAGO_NOT_FOUND("COND-PAGO-004", HttpStatus.NOT_FOUND, "La transacción de pago no existe."),
    ERR_PAGO_YA_CONCILIADO("COND-PAGO-005", HttpStatus.CONFLICT, "El pago ya fue conciliado o aprobado previamente."),
    ERR_PAGO_PASARELA_NO_CONFIGURADA("COND-PAGO-006", HttpStatus.FORBIDDEN, "La pasarela de pago (Mercado Pago) no está configurada o activa para este condominio."),
    ERR_PAGO_WEBHOOK_SIGNATURE("COND-PAGO-007", HttpStatus.UNAUTHORIZED, "Firma criptográfica de webhook de pasarela inválida o alterada."),
    ERR_PAGO_EXTERNO_FALLO("COND-PAGO-008", HttpStatus.BAD_GATEWAY, "Error de comunicación con la pasarela de pagos externa."),
    ERR_PAGO_PASARELA_DUPLICADA("COND-PAGO-009", HttpStatus.CONFLICT, "Ya existe una configuración de pasarela registrada para este proveedor en este condominio."),
    ERR_PAGO_PASARELA_PROVEEDOR_NO_SOPORTADO("COND-PAGO-010", HttpStatus.BAD_REQUEST, "El proveedor de pasarela especificado no está soportado. Proveedores permitidos: MERCADO_PAGO, STRIPE, OPENPAY."),
    ERR_PAGO_PASARELA_NOT_FOUND("COND-PAGO-011", HttpStatus.NOT_FOUND, "La configuración de pasarela de pago solicitada no existe o no pertenece a este condominio."),
    ERR_PAGO_PASARELA_CREDENCIALES_PROD_FALTANTES("COND-PAGO-012", HttpStatus.BAD_REQUEST, "No se puede activar el modo Producción porque no se han configurado las credenciales de producción (Public Key y Access Token)."),
    ERR_PAGO_PASARELA_CREDENCIALES_SANDBOX_FALTANTES("COND-PAGO-013", HttpStatus.BAD_REQUEST, "No se puede activar el modo Sandbox porque no se han configurado las credenciales de pruebas (Public Key y Access Token)."),
    ERR_PAGO_COMPROBANTE_REQUERIDO("COND-PAGO-014", HttpStatus.BAD_REQUEST, "El comprobante de pago es obligatorio para transferencias SPEI y depósitos en ventanilla."),
    ERR_PAGO_NO_AUTORIZADO("COND-PAGO-015", HttpStatus.FORBIDDEN, "No tiene permisos para registrar este método de pago o operar sobre esta vivienda."),
    ERR_PAGO_CARGO_NO_PERTENECE_CASA("COND-PAGO-016", HttpStatus.BAD_REQUEST, "Uno o más cargos indicados no pertenecen a la vivienda seleccionada."),

    // ========================================================================
    // SALDO A FAVOR / PREPAGO (COND-SLDO-*)
    // ========================================================================
    SUCCESS_SALDO("COND-SLDO-000", HttpStatus.OK, "Movimiento de saldo a favor aplicado exitosamente."),
    ERR_SALDO_MONTO_INVALIDO("COND-SLDO-002", HttpStatus.BAD_REQUEST, "El monto del movimiento debe ser estrictamente positivo."),
    ERR_SALDO_INSUFICIENTE("COND-SLDO-003", HttpStatus.CONFLICT, "Saldo a favor insuficiente para cubrir la operación solicitada."),
    ERR_SALDO_MOVIMIENTO_NOT_FOUND("COND-SLDO-004", HttpStatus.NOT_FOUND, "El movimiento de saldo especificado no fue encontrado."),
    ERR_SALDO_NO_REVERSABLE("COND-SLDO-005", HttpStatus.CONFLICT, "El movimiento no puede ser reversado (ya fue reversado previamente o no es un abono válido)."),
    ERR_SALDO_MOTIVO_REQUERIDO("COND-SLDO-006", HttpStatus.BAD_REQUEST, "El motivo de la justificación administrativa es obligatorio (mínimo 10 caracteres)."),
    ERR_SALDO_DEVOLUCION_EXCEDE("COND-SLDO-007", HttpStatus.CONFLICT, "El monto a devolver excede el saldo a favor disponible en la casa."),

    // ========================================================================
    // AGUA Y MEDIDORES (COND-AGUA-*)
    // ========================================================================
    SUCCESS_AGUA("COND-AGUA-000", HttpStatus.OK, "Lectura o cálculo tarifario de agua registrado exitosamente."),
    ERR_AGUA_LECTURA_MENOR("COND-AGUA-002", HttpStatus.BAD_REQUEST, "La lectura actual del medidor no puede ser menor a la lectura anterior registrada."),
    ERR_AGUA_FOTO_REQUERIDA("COND-AGUA-003", HttpStatus.BAD_REQUEST, "La fotografía de evidencia del medidor es requerida."),
    ERR_AGUA_TARIFA_NOT_FOUND("COND-AGUA-004", HttpStatus.NOT_FOUND, "La tarifa o regla de agua no fue encontrada."),
    ERR_AGUA_LECTURA_DUPLICADA("COND-AGUA-005", HttpStatus.CONFLICT, "Ya existe una lectura registrada para esta casa en el mismo período."),
    ERR_AGUA_LECTURA_NOT_FOUND("COND-AGUA-006", HttpStatus.NOT_FOUND, "La lectura de agua especificada no fue encontrada."),
    ERR_AGUA_MACRO_NOT_FOUND("COND-AGUA-007", HttpStatus.NOT_FOUND, "El registro del macro-medidor para el período no fue encontrado."),
    ERR_AGUA_CARGO_YA_PAGADO("COND-AGUA-008", HttpStatus.CONFLICT, "No se puede modificar o eliminar una lectura cuyo cargo ya cuenta con pagos registrados."),
    ERR_AGUA_MACRO_DUPLICADO("COND-AGUA-009", HttpStatus.CONFLICT, "Ya existe una lectura de macro-medidor registrada para este período."),
    ERR_AGUA_PERIODO_INCOMPLETO("COND-AGUA-010", HttpStatus.CONFLICT, "Existen casas activas sin captura de lectura en este período. Requiere completar o forzar aprobación parcial."),
    ERR_AGUA_PERIODO_YA_APROBADO("COND-AGUA-011", HttpStatus.CONFLICT, "Todas las lecturas de este período ya fueron aprobadas y facturadas previamente."),
    ERR_AGUA_SIN_LECTURAS("COND-AGUA-012", HttpStatus.BAD_REQUEST, "No hay lecturas en borrador pendientes de aprobación para el período indicado."),
    ERR_AGUA_LECTURA_APROBADA_NO_ELIMINABLE("COND-AGUA-013", HttpStatus.CONFLICT, "No se puede eliminar una lectura ya aprobada. Solo se permite editarla si su cargo no tiene pagos registrados."),

    // ========================================================================
    // DISPOSITIVOS Y ACCESOS (COND-DISP-*)
    // ========================================================================
    SUCCESS_DISPOSITIVO("COND-DISP-000", HttpStatus.OK, "Dispositivo de acceso gestionado exitosamente."),
    ERR_DISP_CODIGO_INVALIDO("COND-DISP-002", HttpStatus.BAD_REQUEST, "El número de serie o código del tag RFID es inválido."),
    ERR_DISP_NOT_FOUND("COND-DISP-003", HttpStatus.NOT_FOUND, "El dispositivo o tag de acceso no fue encontrado."),
    ERR_DISP_DUPLICADO("COND-DISP-004", HttpStatus.CONFLICT, "El número de serie del tag ya se encuentra asignado en este condominio."),
    ERR_DISP_SOLICITUD_NO_CANCELABLE("COND-DISP-005", HttpStatus.CONFLICT, "La solicitud no puede ser cancelada en su estatus actual."),
    ERR_DISP_SOLICITUD_YA_RESUELTA("COND-DISP-006", HttpStatus.CONFLICT, "La solicitud ya fue resuelta previamente y no puede procesarse de nuevo."),
    ERR_DISP_SOLICITUD_NO_ENTREGABLE("COND-DISP-007", HttpStatus.CONFLICT, "La solicitud debe encontrarse en estatus PAGADO para registrar su entrega física."),
    ERR_DISP_SIN_STOCK("COND-DISP-008", HttpStatus.CONFLICT, "No hay existencias suficientes del dispositivo solicitado. Comunícate con la Administración."),
    ERR_DISP_INVENTARIO_INVALIDO("COND-DISP-009", HttpStatus.BAD_REQUEST, "El movimiento de inventario no es válido o dejaría el stock por debajo de las unidades reservadas."),

    // ========================================================================
    // AMENIDADES Y RESERVACIONES (COND-AMEN-*)
    // ========================================================================
    SUCCESS_AMENIDAD("COND-AMEN-000", HttpStatus.OK, "Amenidad o reservación gestionada exitosamente."),
    ERR_AMEN_HORARIO_INVALIDO("COND-AMEN-002", HttpStatus.BAD_REQUEST, "El rango de horarios de la reservación es inválido."),
    ERR_AMEN_NOT_FOUND("COND-AMEN-003", HttpStatus.NOT_FOUND, "La amenidad o área común especificada no existe."),
    ERR_AMEN_TRASLAPE("COND-AMEN-004", HttpStatus.CONFLICT, "La amenidad ya se encuentra reservada en el horario seleccionado."),
    ERR_AMEN_RESERVA_NOT_FOUND("COND-AMEN-005", HttpStatus.NOT_FOUND, "La reservación especificada no fue encontrada."),
    ERR_AMEN_RESERVA_NO_CANCELABLE("COND-AMEN-006", HttpStatus.CONFLICT, "La reservación no puede ser cancelada en su estatus actual."),
    ERR_AMEN_NO_AUTORIZADO("COND-AMEN-007", HttpStatus.FORBIDDEN, "No cuenta con autorización para gestionar o cancelar esta reservación."),
    ERR_AMEN_INACTIVA("COND-AMEN-008", HttpStatus.BAD_REQUEST, "La amenidad seleccionada se encuentra inactiva y no admite nuevas reservaciones."),
    ERR_AMEN_TIENE_RESERVAS_ACTIVAS("COND-AMEN-009", HttpStatus.CONFLICT, "No se puede eliminar la amenidad porque cuenta con reservaciones activas o pendientes."),
    ERR_AMEN_DUPLICADA("COND-AMEN-010", HttpStatus.CONFLICT, "Ya existe una amenidad registrada con ese nombre en este condominio."),

    // ========================================================================
    // MULTAS Y SANCIONES (COND-MULT-*)
    // ========================================================================
    SUCCESS_MULTA("COND-MULT-000", HttpStatus.OK, "Multa o sanción aplicada exitosamente."),
    ERR_MULT_DATOS_INVALIDOS("COND-MULT-002", HttpStatus.BAD_REQUEST, "Los datos de la multa o motivo son inválidos."),
    ERR_MULT_EVIDENCIA_REQUERIDA("COND-MULT-003", HttpStatus.BAD_REQUEST, "La evidencia fotográfica de la infracción es obligatoria."),
    ERR_MULT_NOT_FOUND("COND-MULT-004", HttpStatus.NOT_FOUND, "La multa especificada no fue encontrada."),
    ERR_MULT_YA_PAGADA("COND-MULT-005", HttpStatus.CONFLICT, "No se puede modificar ni cancelar una multa que ya cuenta con pagos registrados."),
    ERR_MULT_YA_CANCELADA("COND-MULT-006", HttpStatus.CONFLICT, "La multa ya se encuentra cancelada o condonada."),
    ERR_MULT_CONCEPTO_NO_ES_MULTA("COND-MULT-007", HttpStatus.BAD_REQUEST, "El concepto seleccionado del catálogo no corresponde al tipo de cargo MULTA."),

    // ========================================================================
    // CAJA Y EGRESOS (COND-CAJA-*)
    // ========================================================================
    SUCCESS_CAJA("COND-CAJA-000", HttpStatus.OK, "Movimiento de caja registrado exitosamente."),
    ERR_CAJA_DATOS_INVALIDOS("COND-CAJA-002", HttpStatus.BAD_REQUEST, "Los datos del movimiento de caja o comprobantes son inválidos."),
    ERR_CAJA_MONTO_INVALIDO("COND-CAJA-003", HttpStatus.BAD_REQUEST, "El monto del movimiento de caja debe ser mayor a cero."),
    ERR_CAJA_NOT_FOUND("COND-CAJA-004", HttpStatus.NOT_FOUND, "El movimiento de caja especificado no fue encontrado."),
    ERR_CAJA_PAGO_VINCULADO("COND-CAJA-005", HttpStatus.CONFLICT, "No se puede modificar el monto ni eliminar un movimiento generado automáticamente por conciliación de pago."),
    ERR_CAJA_TRASPASO_INVALIDO("COND-CAJA-006", HttpStatus.BAD_REQUEST, "El fondo de origen y destino del traspaso deben ser distintos."),
    ERR_CAJA_SALDO_FONDO_INSUFICIENTE("COND-CAJA-007", HttpStatus.CONFLICT, "El fondo de origen no cuenta con saldo suficiente para realizar el traspaso."),
    ERR_CAJA_TRASPASO_NO_EDITABLE("COND-CAJA-008", HttpStatus.CONFLICT, "Un traspaso interno entre fondos no puede editarse directamente; elimínelo para anular ambos asientos y regístrelo nuevamente."),

    // ========================================================================
    // REPOSITORIO DOCUMENTAL (COND-DOCS-*)
    // ========================================================================
    SUCCESS_DOCUMENTO("COND-DOCS-000", HttpStatus.OK, "Documento del condominio gestionado exitosamente."),
    ERR_DOCS_URL_INVALIDA("COND-DOCS-002", HttpStatus.BAD_REQUEST, "La URL o referencia del archivo del documento no es válida o utiliza un esquema no permitido."),
    ERR_DOCS_NO_AUTORIZADO("COND-DOCS-003", HttpStatus.FORBIDDEN, "No tiene permisos para acceder a este documento interno del condominio."),
    ERR_DOCS_NOT_FOUND("COND-DOCS-004", HttpStatus.NOT_FOUND, "El documento solicitado no fue encontrado."),

    // ========================================================================
    // CONSTANCIAS DE NO ADEUDO (COND-CNA-*)
    // ========================================================================
    SUCCESS_CONSTANCIA("COND-CNA-000", HttpStatus.OK, "Operación de constancia de no adeudo procesada exitosamente."),
    ERR_CNA_NOT_FOUND("COND-CNA-001", HttpStatus.NOT_FOUND, "La solicitud o constancia de no adeudo no fue encontrada."),
    ERR_CNA_CON_ADEUDO("COND-CNA-002", HttpStatus.CONFLICT, "La vivienda presenta adeudos pendientes. No es posible solicitar ni descargar la constancia hasta liquidar el saldo total."),
    ERR_CNA_EXPIRADA("COND-CNA-003", HttpStatus.CONFLICT, "La constancia superó su fecha de corte y perdió vigencia. Debe iniciar una nueva solicitud para el período actual."),
    ERR_CNA_NO_AUTORIZADO("COND-CNA-004", HttpStatus.FORBIDDEN, "No tiene permisos para operar o consultar constancias de esta vivienda."),
    ERR_CNA_ESTATUS_INVALIDO("COND-CNA-005", HttpStatus.CONFLICT, "La constancia no se encuentra en un estatus válido para esta operación."),
    ERR_CNA_FIRMANTE_NOT_FOUND("COND-CNA-006", HttpStatus.NOT_FOUND, "El firmante autorizado especificado no existe o se encuentra inactivo."),
    ERR_CNA_SOLICITUD_ACTIVA("COND-CNA-007", HttpStatus.CONFLICT, "Ya existe una solicitud de constancia en proceso o una constancia vigente para esta vivienda en el período actual."),

    // ========================================================================
    // REGLAS DE MOROSIDAD Y RECARGOS (COND-MORO-*)
    // ========================================================================
    SUCCESS_MOROSIDAD("COND-MORO-000", HttpStatus.OK, "Operación de morosidad procesada exitosamente."),
    ERR_MORO_NOT_FOUND("COND-MORO-004", HttpStatus.NOT_FOUND, "La regla de morosidad especificada no existe."),
    ERR_MORO_GLOBAL_NO_ELIMINABLE("COND-MORO-005", HttpStatus.CONFLICT, "No se puede eliminar la regla global por defecto del condominio."),
    ERR_MORO_CARGO_SIN_RECARGO("COND-MORO-006", HttpStatus.BAD_REQUEST, "El cargo no cuenta con recargos por morosidad para condonar."),
    ERR_MORO_MOTIVO_REQUERIDO("COND-MORO-007", HttpStatus.BAD_REQUEST, "El motivo de condonación de recargo es obligatorio."),

    // ========================================================================
    // CATÁLOGO DE CONCEPTOS Y CUOTAS (COND-CONC-*)
    // ========================================================================
    SUCCESS_CONCEPTO("COND-CONC-000", HttpStatus.OK, "Concepto de cuota o cobro gestionado exitosamente."),
    ERR_CONCEPTO_NOT_FOUND("COND-CONC-004", HttpStatus.NOT_FOUND, "El concepto del catálogo no fue encontrado."),
    ERR_CONCEPTO_CLAVE_DUPLICADA("COND-CONC-005", HttpStatus.CONFLICT, "Ya existe un concepto registrado con la misma clave en este condominio."),
    ERR_CONCEPTO_MONTO_INVALIDO("COND-CONC-006", HttpStatus.BAD_REQUEST, "El monto base del concepto debe ser mayor o igual a cero."),
    ERR_CONCEPTO_INACTIVO("COND-CONC-007", HttpStatus.BAD_REQUEST, "El concepto solicitado se encuentra inactivo."),

    // ========================================================================
    // GENERALES Y SERVIDOR (COND-GENR-*)
    // ========================================================================
    SUCCESS_GENERAL("COND-GENR-000", HttpStatus.OK, "Operación general realizada exitosamente."),
    ERR_GENR_PAGINACION_INVALIDA("COND-GENR-002", HttpStatus.BAD_REQUEST, "Parámetros de paginación inválidos (tamaño de página entre 1 y 100)."),
    ERR_GENR_TENANT_ACCESS_DENIED("COND-GENR-003", HttpStatus.FORBIDDEN, "No tiene permisos para consultar o modificar datos de este condominio."),
    ERR_GENR_INTERNAL_SERVER_ERROR("COND-GENR-500", HttpStatus.INTERNAL_SERVER_ERROR, "Ha ocurrido un error interno en el módulo de condominio.");

    private final String codError;
    private final HttpStatus httpStatus;
    private final String defaultMessage;
}
