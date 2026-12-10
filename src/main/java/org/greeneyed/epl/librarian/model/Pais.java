package org.greeneyed.epl.librarian.model;

/**
 * Número de libros de los autores de un país.
 *
 * @param nombre nombre del país
 * @param libros número de libros con algún autor de ese país
 */
public record Pais(String nombre, int libros) {
}
