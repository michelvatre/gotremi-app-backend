package com.gotremi.modules.condominio.enums;

/**
 * Define la política de cobro de comisiones por pasarela digital (Mercado Pago, Stripe, etc.).
 */
public enum ModoCobroComision {
    /**
     * El condominio absorbe el costo financiero de la pasarela.
     * El residente paga únicamente el monto nominal de sus adeudos.
     */
    ABSORBE_CONDOMINIO,

    /**
     * La comisión de la pasarela se traslada al residente como cargo adicional de procesamiento.
     * El residente paga: Subtotal de adeudos + Comisión calculada (% + fijo + IVA).
     */
    TRASLADA_RESIDENTE
}
