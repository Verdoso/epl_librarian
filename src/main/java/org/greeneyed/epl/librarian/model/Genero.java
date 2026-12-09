package org.greeneyed.epl.librarian.model;

import static com.googlecode.cqengine.query.QueryFactory.attribute;

import com.googlecode.cqengine.attribute.SimpleAttribute;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Genero implements PuedeSerFavorito {
  private static final String GENERO_ID_PARAM = "generoID";
  private static final String GENERO_NOMBRE_PARAM = "generoNOMBRE";
  private static final String GENERO_FAVORITO_PARAM = "generoFAVORITO";
  private static final String GENERO_LIBROS_PARAM = "generoLIBROS";
  private static final String GENERO_LIBROS_CALIBRE_PARAM = "generoLIBROS_CALIBRE";

  public static final SimpleAttribute<Genero, String> GENERO_ID = attribute(Genero.class, String.class, GENERO_ID_PARAM, Genero::getNombre);

  public static final SimpleAttribute<Genero, String> GENERO_NOMBRE = attribute(Genero.class, String.class, GENERO_NOMBRE_PARAM,
      Genero::getNombreNormalizado);
  public static final SimpleAttribute<Genero, Boolean> GENERO_FAVORITO = attribute(Genero.class, Boolean.class, GENERO_FAVORITO_PARAM,
      Genero::getFavorito);
  public static final SimpleAttribute<Genero, Integer> GENERO_LIBROS = attribute(Genero.class, Integer.class, GENERO_LIBROS_PARAM, Genero::getLibros);
  public static final SimpleAttribute<Genero, Integer> GENERO_LIBROS_CALIBRE = attribute(Genero.class, Integer.class, GENERO_LIBROS_CALIBRE_PARAM,
      Genero::getLibrosCalibre);

  @EqualsAndHashCode.Include
  private final String nombre;

  private final int libros;

  private final int librosCalibre;

  private Boolean favorito = Boolean.FALSE;

  /**
   * Crea un género sin libros en Calibre.
   *
   * @param nombre nombre del género
   * @param libros número de libros del género en la biblioteca de EPL
   */
  public Genero(String nombre, int libros) {
    this(nombre, libros, 0);
  }

  /**
   * Crea un género.
   *
   * @param nombre        nombre del género
   * @param libros        número de libros del género en la biblioteca de EPL
   * @param librosCalibre número de libros del género (etiqueta) en la biblioteca
   *                      de Calibre
   */
  public Genero(String nombre, int libros, int librosCalibre) {
    this.nombre = nombre;
    this.libros = libros;
    this.librosCalibre = librosCalibre;
  }

  public boolean tieneLibros() {
    return libros > 0;
  }

  public String getNombreNormalizado() {
    return Libro.flattenToAscii(nombre);
  }
}
