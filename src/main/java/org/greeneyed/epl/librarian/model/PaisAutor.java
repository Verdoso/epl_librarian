package org.greeneyed.epl.librarian.model;

import java.time.LocalDateTime;

/**
 * País de un autor guardado en la base de datos de la aplicación.
 *
 * @param nombre      nombre del autor, tal como aparece en la biblioteca
 * @param idWikidata  identificador del autor en Wikidata (p. ej. Q34981), o
 *                    nulo si no se conoce
 * @param pais        país o países del autor separados por comas, o nulo si no
 *                    se conoce
 * @param estado      resultado de la búsqueda
 * @param actualizado momento de la última búsqueda o corrección
 */
public record PaisAutor(String nombre, String idWikidata, String pais, EstadoPaisAutor estado, LocalDateTime actualizado) {
}
