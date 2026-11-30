package com.ada.dominio;

import java.math.BigDecimal;

/**
 * Common behavior of anything the dealership can sell: it has a price and may or may
 * not be on sale right now.
 */
public interface Comercializable {

    /** Sale price (RN15: greater than zero). */
    BigDecimal getPrecio();

    /** Whether it can be sold now. */
    boolean estaALaVenta();
}
