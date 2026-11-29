package com.ada.persistencia;

import com.ada.dominio.Vehiculo;

import java.util.List;
import java.util.Optional;

/** Stock repository: the generic operations for vehicles plus the stock queries. */
public interface RepositorioVehiculos extends RepositorioGenerico<Vehiculo, Long> {

    /** Active vehicles whose brand name contains the text, ignoring case. */
    List<Vehiculo> buscarPorMarca(String texto);

    /**
     * The active vehicle with the serial number (VIN or frame number), ignoring case and blanks
     * around it; exact match, no wildcards. Empty when there is none or it was deleted.
     */
    Optional<Vehiculo> buscarPorNumeroSerie(String numeroSerie);

    /**
     * Whether a vehicle, even a deleted one, already uses the serial number (RN01), ignoring
     * case.
     *
     * @param excluirId id to ignore (the vehicle being modified), or null
     */
    boolean existeNumeroSerie(String numeroSerie, Long excluirId);
}
