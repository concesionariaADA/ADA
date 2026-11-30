package catalogo;

import java.util.List;

/**
 * Una marca del catálogo local (RN12), tal como se lista en el módulo de marcas de
 * {@code /admin}.
 *
 * <p>[Record] clase inmutable de datos: Java genera el constructor canónico, los accesores
 * ({@code id()}, {@code nombre()}, ...), {@code equals}, {@code hashCode} y {@code toString}.
 *
 * <p>[Colecciones] la lista de tipos se copia con {@link List#copyOf} para que el record siga
 * siendo inmutable aunque quien lo creó modifique su lista original.
 *
 * <p>[Wrapper] {@code makeIdVpic} es {@link Integer} y no {@code int} para poder valer
 * {@code null} cuando la marca no proviene de vPIC.
 *
 * @param id         id local
 * @param makeIdVpic MakeId de vPIC, o null para una marca que no proviene de vPIC
 * @param nombre     nombre de la marca
 * @param tipos      tipos de vehículo en los que se ofrece la marca (marca_tipo_vehiculo),
 *                   ordenados por id de tipo: AUTOMOVIL, CAMIONETA, MOTOCICLETA
 * @param habilitada habilitada para la venta por el administrador (RN23)
 * @param baja       dada de baja lógicamente (RN24)
 * @param logoRuta   ruta pública de su logo ({@code /img/marcas/<uuid>.<ext>}), o null;
 *                   una marca habilitada siempre tiene uno (RN29)
 */
public record Marca(int id, Integer makeIdVpic, String nombre, List<String> tipos,
                    boolean habilitada, boolean baja, String logoRuta) {

    /**
     * Constructor compacto: guarda una copia inmodificable de {@code tipos}.
     *
     * @throws NullPointerException si {@code tipos} es null o contiene un null
     */
    public Marca {
        tipos = List.copyOf(tipos);
    }

    /**
     * Crea una marca sin logo ({@code logoRuta} queda en null).
     *
     * @param id         id local
     * @param makeIdVpic MakeId de vPIC, o null
     * @param nombre     nombre de la marca
     * @param tipos      tipos de vehículo en los que se ofrece
     * @param habilitada si está habilitada para la venta
     * @param baja       si está dada de baja
     */
    public Marca(int id, Integer makeIdVpic, String nombre, List<String> tipos, boolean habilitada, boolean baja) {
        this(id, makeIdVpic, nombre, tipos, habilitada, baja, null);
    }
}
