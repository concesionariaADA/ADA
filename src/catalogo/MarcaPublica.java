package catalogo;

import java.util.Objects;

/**
 * Una marca tal como la muestra el frontoffice (S2): solo marcas habilitadas y sin baja, siempre
 * con su logo. El id es el id de catálogo, que ya es público a través de los listados de admin.
 *
 * <p>[Record] clase inmutable de datos que se serializa a JSON en la API pública.
 *
 * @param id     id de catálogo de la marca
 * @param nombre nombre de la marca
 * @param logo   ruta del logo en el servidor, {@code /img/marcas/<uuid>.<ext>}
 */
public record MarcaPublica(int id, String nombre, String logo) {

    /**
     * Constructor compacto: exige nombre y logo.
     *
     * @throws NullPointerException si {@code nombre} o {@code logo} es null
     */
    public MarcaPublica {
        Objects.requireNonNull(nombre);
        Objects.requireNonNull(logo);
    }
}
