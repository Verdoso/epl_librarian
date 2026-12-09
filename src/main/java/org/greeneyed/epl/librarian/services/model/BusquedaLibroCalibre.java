package org.greeneyed.epl.librarian.services.model;

import java.util.Comparator;
import java.util.function.Function;
import java.util.function.Predicate;

import org.apache.commons.lang3.StringUtils;
import org.greeneyed.epl.librarian.model.Libro;
import org.greeneyed.epl.librarian.model.LibroCalibre;

import lombok.Data;

/**
 * Criterios de búsqueda, ordenación y paginación de los libros de la biblioteca
 * de Calibre.
 */
@Data
public class BusquedaLibroCalibre {

  /**
   * Ordenaciones disponibles para los libros de Calibre. Todas desempatan por
   * título.
   */
  public enum LIBRO_CALIBRE_ORDERING {
    POR_TITULO(Comparator.comparing(LibroCalibre::getTituloNormalizado)), POR_AUTOR(Comparator.comparing(LibroCalibre::getAutorNormalizado)),
    POR_IDIOMA(Comparator.comparing(LibroCalibre::getIdiomaNormalizado)), POR_COLECCION(Comparator.comparing(LibroCalibre::getColeccionNormalizada)
        .thenComparing(LibroCalibre::getVolumen, Comparator.nullsLast(Comparator.naturalOrder()))),
    POR_BIBLIOTECA(Comparator.comparing(LibroCalibre::isEnBiblioteca));

    private final Comparator<LibroCalibre> comparador;

    LIBRO_CALIBRE_ORDERING(Comparator<LibroCalibre> criterio) {
      this.comparador = criterio.thenComparing(LibroCalibre::getTituloNormalizado)
          .thenComparingInt(LibroCalibre::getIdCalibre);
    }

    /**
     * Devuelve el comparador de la ordenación.
     *
     * @param reversed si la ordenación es descendente
     * @return comparador de libros de Calibre
     */
    public Comparator<LibroCalibre> getComparador(boolean reversed) {
      return reversed ? comparador.reversed() : comparador;
    }
  }

  private final int numeroPagina;
  private final int porPagina;
  private final LIBRO_CALIBRE_ORDERING ordering;
  private final boolean reversed;
  private final String filtroTitulo;
  private final String filtroColeccion;
  private final String filtroAutor;
  private final String filtroIdioma;
  private final boolean soloNoEnBiblioteca;

  /**
   * Devuelve el filtro que han de cumplir los libros según los criterios de la
   * búsqueda.
   *
   * @return predicado sobre los libros de Calibre
   */
  public Predicate<LibroCalibre> getFiltro() {
    Predicate<LibroCalibre> filtro = contiene(LibroCalibre::getTituloNormalizado, filtroTitulo)
        .and(contiene(LibroCalibre::getColeccionNormalizada, filtroColeccion))
        .and(contiene(LibroCalibre::getAutorNormalizado, filtroAutor))
        .and(contiene(LibroCalibre::getIdiomaNormalizado, filtroIdioma));
    return soloNoEnBiblioteca ? filtro.and(libro -> !libro.isEnBiblioteca()) : filtro;
  }

  /**
   * Devuelve el comparador según la ordenación y el sentido de la búsqueda.
   *
   * @return comparador de libros de Calibre
   */
  public Comparator<LibroCalibre> getComparador() {
    return ordering.getComparador(reversed);
  }

  private static Predicate<LibroCalibre> contiene(Function<LibroCalibre, String> campo,
      String criterio) {
    if (StringUtils.isBlank(criterio)) {
      return libro -> true;
    }
    String criterioNormalizado = Libro.flattenToAscii(criterio);
    return libro -> campo.apply(libro)
        .contains(criterioNormalizado);
  }
}
