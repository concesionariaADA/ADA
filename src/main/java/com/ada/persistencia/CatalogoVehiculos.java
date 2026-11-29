package com.ada.persistencia;

import com.ada.dominio.TipoVehiculo;

import java.util.List;

/** Brands and models a vehicle can be registered with. */
public interface CatalogoVehiculos {

    /** Active brands offered in the type whose name contains the text, ignoring case, by name. */
    List<ElementoCatalogo> buscarMarcas(TipoVehiculo tipo, String texto);

    /** Active models of the brand in the type, by name. */
    List<ElementoCatalogo> listarModelos(int marcaId, TipoVehiculo tipo);

    /**
     * Adds a model to the brand in the type; the brand must be offered in that type (RN03 c).
     *
     * @return id of the new model
     */
    int crearModelo(int marcaId, TipoVehiculo tipo, String nombre);
}
