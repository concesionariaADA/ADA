package persistencia;

import java.util.Objects;

/**
 * Una marca o un modelo que se ofrece para elegir: su id y su nombre.
 *
 * <p>Objeto inmutable (clase {@code final} y atributos {@code final}): una vez creado no cambia.
 *
 * <p>[Sobreescritura: equals/hashCode/toString] dos elementos son iguales cuando tienen el mismo
 * id y nombre; {@link #toString()} devuelve el nombre para mostrarlo directamente en un menú.
 */
public final class ElementoCatalogo {

    /** Id de la marca o del modelo en la base de datos. */
    private final int id;
    /** Nombre que se muestra al usuario. */
    private final String nombre;

    /**
     * Crea el elemento.
     *
     * @param id     id en la base de datos
     * @param nombre nombre a mostrar
     */
    public ElementoCatalogo(int id, String nombre) {
        this.id = id;
        this.nombre = nombre;
    }

    /**
     * Devuelve el id.
     *
     * @return id en la base de datos
     */
    public int getId() {
        return id;
    }

    /**
     * Devuelve el nombre.
     *
     * @return nombre a mostrar
     */
    public String getNombre() {
        return nombre;
    }

    /**
     * Compara por id y nombre.
     *
     * @param otro objeto a comparar
     * @return {@code true} si es un {@code ElementoCatalogo} con el mismo id y nombre
     */
    @Override
    public boolean equals(Object otro) {
        if (this == otro) {
            return true;
        }
        // Pattern matching de instanceof: comprueba el tipo y declara la variable en un paso.
        if (!(otro instanceof ElementoCatalogo elemento)) {
            return false;
        }
        return id == elemento.id && Objects.equals(nombre, elemento.nombre);
    }

    /**
     * Calcula el hash con los mismos campos que {@link #equals(Object)}.
     *
     * @return código hash
     */
    @Override
    public int hashCode() {
        return Objects.hash(id, nombre);
    }

    /**
     * Devuelve el nombre, para mostrar el elemento en listas y menús.
     *
     * @return el nombre
     */
    @Override
    public String toString() {
        return nombre;
    }
}
