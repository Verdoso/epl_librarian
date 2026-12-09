package org.greeneyed.epl.librarian.model;

import static com.googlecode.cqengine.query.QueryFactory.attribute;

import com.googlecode.cqengine.attribute.SimpleAttribute;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Idioma implements PuedeSerFavorito {
  private static final String IDIOMA_ID_PARAM = "idiomaID";
  private static final String IDIOMA_NOMBRE_PARAM = "idiomaNOMBRE";
  private static final String IDIOMA_FAVORITO_PARAM = "idiomaFAVORITO";
  private static final String IDIOMA_LIBROS_PARAM = "idiomaLIBROS";
  private static final String IDIOMA_LIBROS_CALIBRE_PARAM = "idiomaLIBROS_CALIBRE";

  public static final SimpleAttribute<Idioma, String> IDIOMA_ID = attribute(Idioma.class, String.class, IDIOMA_ID_PARAM, Idioma::getNombre);

  public static final SimpleAttribute<Idioma, String> IDIOMA_NOMBRE = attribute(Idioma.class, String.class, IDIOMA_NOMBRE_PARAM,
      Idioma::getNombreNormalizado);
  public static final SimpleAttribute<Idioma, Boolean> IDIOMA_FAVORITO = attribute(Idioma.class, Boolean.class, IDIOMA_FAVORITO_PARAM,
      Idioma::getFavorito);
  public static final SimpleAttribute<Idioma, Integer> IDIOMA_LIBROS = attribute(Idioma.class, Integer.class, IDIOMA_LIBROS_PARAM, Idioma::getLibros);
  public static final SimpleAttribute<Idioma, Integer> IDIOMA_LIBROS_CALIBRE = attribute(Idioma.class, Integer.class, IDIOMA_LIBROS_CALIBRE_PARAM,
      Idioma::getLibrosCalibre);

  @EqualsAndHashCode.Include
  private final String nombre;

  private final int libros;

  private final int librosCalibre;

  private Boolean favorito = Boolean.FALSE;

  /**
   * Crea un idioma sin libros en Calibre.
   *
   * @param nombre nombre del idioma
   * @param libros número de libros en el idioma en la biblioteca de EPL
   */
  public Idioma(String nombre, int libros) {
    this(nombre, libros, 0);
  }

  /**
   * Crea un idioma.
   *
   * @param nombre        nombre del idioma
   * @param libros        número de libros en el idioma en la biblioteca de EPL
   * @param librosCalibre número de libros en el idioma en la biblioteca de
   *                      Calibre
   */
  public Idioma(String nombre, int libros, int librosCalibre) {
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
