package org.greeneyed.epl.librarian.model;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.With;

/**
 * Libro de la biblioteca de Calibre integrada, con los identificadores de EPL
 * que le corresponden y si alguno de ellos está en la biblioteca de EPL.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@With
@JsonInclude(Include.NON_NULL)
public class LibroCalibre {

  private int idCalibre;

  private String titulo;

  private String autor;

  private String idioma;

  private String coleccion;

  private BigDecimal volumen;

  private List<Integer> idsEpl = List.of();

  private boolean enBiblioteca;

  private String uuid;

  private BigDecimal puntuacionCalibre;

  private String notasCalibre;

  /**
   * Etiquetas del libro en Calibre, que hacen de géneros, separadas por comas.
   */
  private String generos;

  private DatosLibro datosPropios;

  /**
   * Crea un libro de Calibre que todavía no se ha cruzado con la biblioteca de
   * EPL.
   *
   * @param idCalibre identificador del libro en Calibre
   * @param titulo    título del libro
   * @param autor     autores del libro, separados por " &amp; "
   * @param idioma    nombre del idioma del libro o código de Calibre si no se
   *                  reconoce
   * @param coleccion nombre de la colección (serie de Calibre) o nulo si no
   *                  pertenece a ninguna
   * @param volumen   número del libro dentro de la colección o nulo
   * @param idsEpl    identificadores de EPL que corresponden al libro
   */
  public LibroCalibre(int idCalibre, String titulo, String autor, String idioma, String coleccion, BigDecimal volumen, List<Integer> idsEpl) {
    this(idCalibre, titulo, autor, idioma, coleccion, coleccion == null ? null : volumen, idsEpl == null ? List.of() : List.copyOf(idsEpl), false,
        null, null, null, null, null);
  }

  /**
   * Crea un libro de Calibre sin colección que todavía no se ha cruzado con la
   * biblioteca de EPL.
   *
   * @param idCalibre identificador del libro en Calibre
   * @param titulo    título del libro
   * @param autor     autores del libro, separados por " &amp; "
   * @param idioma    nombre del idioma del libro o código de Calibre si no se
   *                  reconoce
   * @param idsEpl    identificadores de EPL que corresponden al libro
   */
  public LibroCalibre(int idCalibre, String titulo, String autor, String idioma, List<Integer> idsEpl) {
    this(idCalibre, titulo, autor, idioma, null, null, idsEpl);
  }

  /**
   * Devuelve la colección con el número de volumen entre corchetes, con el mismo
   * formato que los libros de la biblioteca de EPL.
   *
   * @return colección y volumen, o nulo si el libro no pertenece a ninguna
   */
  public String getColeccionCompleta() {
    if (coleccion == null) {
      return null;
    }
    return volumen == null ? coleccion : coleccion + " [" + volumen.toPlainString() + "]";
  }

  /**
   * Devuelve la colección normalizada para búsquedas y ordenaciones.
   *
   * @return colección en minúsculas y sin acentos
   */
  @JsonIgnore
  public String getColeccionNormalizada() {
    return normaliza(coleccion);
  }

  /**
   * Devuelve la puntuación propia para ordenar: 0 si el libro no tiene.
   *
   * @return puntuación propia, de 0 a 5
   */
  @JsonIgnore
  public int getPuntuacionPropia() {
    return datosPropios == null || datosPropios.getPuntuacion() == null ? 0 : datosPropios.getPuntuacion();
  }

  /**
   * Devuelve los nombres de los autores normalizados para compararlos con los de
   * otras fuentes.
   *
   * @return nombres comparables de los autores
   */
  @JsonIgnore
  public List<String> getAutoresComparables() {
    return getListaAutores().stream()
        .map(Autor::getNombreComparable)
        .toList();
  }

  /**
   * Devuelve los nombres de los autores del libro, sin espacios sobrantes o
   * repetidos ni nombres vacíos.
   *
   * @return lista de autores
   */
  @JsonIgnore
  public List<String> getListaAutores() {
    if (autor == null) {
      return List.of();
    }
    return Arrays.stream(autor.split(" & "))
        .map(nombre -> nombre.trim()
            .replaceAll("\\s+", " "))
        .filter(nombre -> !nombre.isEmpty())
        .toList();
  }

  /**
   * Devuelve los géneros (etiquetas de Calibre) del libro, sin espacios sobrantes
   * ni géneros vacíos.
   *
   * @return lista de géneros
   */
  @JsonIgnore
  public List<String> getListaGeneros() {
    if (generos == null) {
      return List.of();
    }
    return Arrays.stream(generos.split(","))
        .map(String::trim)
        .filter(genero -> !genero.isEmpty())
        .toList();
  }

  /**
   * Devuelve los géneros normalizados para búsquedas.
   *
   * @return géneros en minúsculas y sin acentos
   */
  @JsonIgnore
  public List<String> getListaGenerosNormalizados() {
    return getListaGeneros().stream()
        .map(Libro::flattenToAscii)
        .toList();
  }

  /**
   * Devuelve el título normalizado para búsquedas y ordenaciones.
   *
   * @return título en minúsculas y sin acentos
   */
  @JsonIgnore
  public String getTituloNormalizado() {
    return normaliza(titulo);
  }

  /**
   * Devuelve los autores normalizados para búsquedas y ordenaciones.
   *
   * @return autores en minúsculas y sin acentos
   */
  @JsonIgnore
  public String getAutorNormalizado() {
    return normaliza(autor);
  }

  /**
   * Devuelve el idioma normalizado para búsquedas y ordenaciones.
   *
   * @return idioma en minúsculas y sin acentos
   */
  @JsonIgnore
  public String getIdiomaNormalizado() {
    return normaliza(idioma);
  }

  private static String normaliza(String texto) {
    return texto == null ? "" : Libro.flattenToAscii(texto);
  }
}
