package org.greeneyed.epl.librarian.model;

import java.util.Arrays;
import java.util.List;

/**
 * Número de libros de los autores de un país o de un continente.
 *
 * @param nombre nombre del país o del continente
 * @param libros número de libros con algún autor de ese país o continente
 */
public record Pais(String nombre, int libros) {

  /** Separador de los países de un autor con varios. */
  public static final String SEPARADOR = ", ";

  /**
   * Separa los países de un autor.
   *
   * @param paises país o países separados por comas; puede ser nulo
   * @return países, sin vacíos ni espacios sobrantes; vacío si es nulo
   */
  public static List<String> separa(String paises) {
    if (paises == null) {
      return List.of();
    }
    return Arrays.stream(paises.split(","))
        .map(String::strip)
        .filter(pais -> !pais.isEmpty())
        .toList();
  }
}
