package org.greeneyed.epl.librarian.model;

/**
 * País de un autor fijado a mano por el usuario.
 *
 * @param nombre nombre exacto del autor
 * @param pais   país o países separados por comas; vacío o nulo para volver a
 *               la búsqueda automática
 */
public record CambioPaisAutor(String nombre, String pais) {
}
