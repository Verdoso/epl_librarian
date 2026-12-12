package org.greeneyed.epl.librarian.model;

import static com.googlecode.cqengine.query.QueryFactory.attribute;

import com.googlecode.cqengine.attribute.SimpleAttribute;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Autor implements PuedeSerFavorito {
  private static final String AUTOR_ID_PARAM = "autorID";
  private static final String AUTOR_NOMBRE_PARAM = "autorNOMBRE";
  private static final String AUTOR_FAVORITO_PARAM = "autorFAVORITO";
  private static final String AUTOR_LIBROS_PARAM = "autorLIBROS";
  private static final String AUTOR_LIBROS_CALIBRE_PARAM = "autorLIBROS_CALIBRE";
  private static final String AUTOR_PAIS_PARAM = "autorPAIS";

  public static final SimpleAttribute<Autor, String> AUTOR_ID = attribute(Autor.class, String.class, AUTOR_ID_PARAM, Autor::getNombre);

  public static final SimpleAttribute<Autor, String> AUTOR_NOMBRE = attribute(Autor.class, String.class, AUTOR_NOMBRE_PARAM,
      Autor::getNombreNormalizado);
  public static final SimpleAttribute<Autor, Boolean> AUTOR_FAVORITO = attribute(Autor.class, Boolean.class, AUTOR_FAVORITO_PARAM,
      Autor::getFavorito);
  public static final SimpleAttribute<Autor, Integer> AUTOR_LIBROS = attribute(Autor.class, Integer.class, AUTOR_LIBROS_PARAM, Autor::getLibros);
  public static final SimpleAttribute<Autor, Integer> AUTOR_LIBROS_CALIBRE = attribute(Autor.class, Integer.class, AUTOR_LIBROS_CALIBRE_PARAM,
      Autor::getLibrosCalibre);
  /** País normalizado del autor; vacío si no se conoce. */
  public static final SimpleAttribute<Autor, String> AUTOR_PAIS = attribute(Autor.class, String.class, AUTOR_PAIS_PARAM, Autor::getPaisNormalizado);

  @EqualsAndHashCode.Include
  private final String nombre;

  private final int libros;

  private final int librosCalibre;

  private Boolean favorito = Boolean.FALSE;

  /** País o países del autor separados por comas, o nulo si no se conoce. */
  private String pais;

  /**
   * Crea un autor sin libros en Calibre.
   *
   * @param nombre nombre del autor
   * @param libros número de libros del autor en la biblioteca de EPL
   */
  public Autor(String nombre, int libros) {
    this(nombre, libros, 0);
  }

  /**
   * Crea un autor.
   *
   * @param nombre        nombre del autor
   * @param libros        número de libros del autor en la biblioteca de EPL
   * @param librosCalibre número de libros del autor en la biblioteca de Calibre
   */
  public Autor(String nombre, int libros, int librosCalibre) {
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

  /**
   * Devuelve el país normalizado para buscar y ordenar: sin acentos y en
   * minúsculas.
   *
   * @return país normalizado, o una cadena vacía si no se conoce
   */
  public String getPaisNormalizado() {
    return pais == null ? "" : Libro.flattenToAscii(pais);
  }

  /**
   * Devuelve el nombre normalizado para compararlo con el de otras fuentes: sin
   * acentos, en minúsculas, con los espacios repetidos reducidos a uno y sin
   * iniciales intermedias.
   *
   * @param unNombre nombre del autor
   * @return nombre comparable
   */
  public static String getNombreComparable(String unNombre) {
    final String flattened = Libro.flattenToAscii(unNombre)
        .replaceAll("\\s+", " ");
    return flattened.replaceAll("\\s+\\w\\.(?=\\s)", "");
  }
}
