package org.greeneyed.epl.librarian.services.model;

import java.util.Comparator;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.greeneyed.epl.librarian.model.Autor;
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
    POR_BIBLIOTECA(Comparator.comparing(LibroCalibre::isEnBiblioteca)),
    /** Por la puntuación propia; los libros han de llevar sus datos propios. */
    POR_PUNTUACION(Comparator.comparingInt(LibroCalibre::getPuntuacionPropia));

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
  private final String filtroGenero;
  private final boolean soloNoEnBiblioteca;
  private final boolean soloAutoresFavoritos;
  private final boolean soloIdiomasFavoritos;
  private final boolean soloGenerosFavoritos;
  private final boolean soloPuntuados;

  /**
   * Devuelve el filtro que han de cumplir los libros según los criterios de la
   * búsqueda. Los filtros de favoritos no se aplican si no hay favoritos
   * definidos.
   *
   * @param autoresFavoritos nombres de los autores favoritos
   * @param idiomasFavoritos nombres de los idiomas favoritos
   * @param generosFavoritos nombres de los géneros favoritos
   * @return predicado sobre los libros de Calibre
   */
  public Predicate<LibroCalibre> getFiltro(Set<String> autoresFavoritos,
      Set<String> idiomasFavoritos,
      Set<String> generosFavoritos) {
    Predicate<LibroCalibre> filtro = contiene(LibroCalibre::getTituloNormalizado, filtroTitulo)
        .and(contiene(LibroCalibre::getColeccionNormalizada, filtroColeccion))
        .and(contiene(LibroCalibre::getAutorNormalizado, filtroAutor))
        .and(contiene(LibroCalibre::getIdiomaNormalizado, filtroIdioma))
        .and(conGeneroQueContiene(filtroGenero))
        .and(deAutorFavorito(autoresFavoritos))
        .and(enIdiomaFavorito(idiomasFavoritos))
        .and(deGeneroFavorito(generosFavoritos));
    return soloNoEnBiblioteca ? filtro.and(libro -> !libro.isEnBiblioteca()) : filtro;
  }

  private Predicate<LibroCalibre> deAutorFavorito(Set<String> autoresFavoritos) {
    if (!soloAutoresFavoritos || autoresFavoritos.isEmpty()) {
      return libro -> true;
    }
    Set<String> favoritos = normaliza(autoresFavoritos, Autor::getNombreComparable);
    return libro -> libro.getAutoresComparables()
        .stream()
        .anyMatch(favoritos::contains);
  }

  private Predicate<LibroCalibre> enIdiomaFavorito(Set<String> idiomasFavoritos) {
    if (!soloIdiomasFavoritos || idiomasFavoritos.isEmpty()) {
      return libro -> true;
    }
    Set<String> favoritos = normaliza(idiomasFavoritos, Libro::flattenToAscii);
    return libro -> favoritos.contains(libro.getIdiomaNormalizado());
  }

  private Predicate<LibroCalibre> deGeneroFavorito(Set<String> generosFavoritos) {
    if (!soloGenerosFavoritos || generosFavoritos.isEmpty()) {
      return libro -> true;
    }
    Set<String> favoritos = normaliza(generosFavoritos, Libro::flattenToAscii);
    return libro -> libro.getListaGenerosNormalizados()
        .stream()
        .anyMatch(favoritos::contains);
  }

  /**
   * El criterio se busca en cada género por separado, para que no coincida a
   * caballo entre dos géneros.
   */
  private static Predicate<LibroCalibre> conGeneroQueContiene(String criterio) {
    if (StringUtils.isBlank(criterio)) {
      return libro -> true;
    }
    String criterioNormalizado = Libro.flattenToAscii(criterio);
    return libro -> libro.getListaGenerosNormalizados()
        .stream()
        .anyMatch(genero -> genero.contains(criterioNormalizado));
  }

  private static Set<String> normaliza(Set<String> nombres,
      UnaryOperator<String> normalizacion) {
    return nombres.stream()
        .map(normalizacion)
        .collect(Collectors.toSet());
  }

  /**
   * Indica si para filtrar u ordenar hacen falta los datos propios de todos los
   * libros, guardados fuera de la lista de Calibre.
   *
   * @return verdadero si se filtra u ordena por la puntuación propia
   */
  public boolean requiereDatosPropios() {
    return soloPuntuados || ordering == LIBRO_CALIBRE_ORDERING.POR_PUNTUACION;
  }

  /**
   * Devuelve el filtro sobre los datos propios, que solo se puede aplicar a
   * libros que ya los llevan (ver {@link #requiereDatosPropios()}).
   *
   * @return predicado sobre los libros de Calibre con sus datos propios
   */
  public Predicate<LibroCalibre> getFiltroDatosPropios() {
    return soloPuntuados ? libro -> libro.getPuntuacionPropia() > 0 : libro -> true;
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
