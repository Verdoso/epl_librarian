package org.greeneyed.epl.librarian.e2e;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.greeneyed.epl.librarian.services.EplCSVProcessor.LibroCSV;

/**
 * Biblioteca de prueba de los tests e2e: suficientes libros para tener dos
 * páginas en la tabla principal (15 por página), autores compartidos, varios
 * idiomas y géneros, colecciones y libros anteriores y posteriores a la fecha
 * base de novedades.
 */
public final class DatosPruebaE2E {

  /** Fecha de la última actualización de la biblioteca que muestra el sumario. */
  public static final LocalDateTime FECHA_ACTUALIZACION = LocalDateTime.of(2026, 4, 28, 10, 30);

  /** Fecha base de novedades con la que empieza cada test. */
  public static final LocalDate FECHA_BASE = LocalDate.of(2020, 1, 1);

  /** Número total de libros. */
  public static final int TOTAL_LIBROS = 20;

  /** Número de autores diferentes (los coautores cuentan por separado). */
  public static final int TOTAL_AUTORES = 9;

  /** Número de idiomas diferentes. */
  public static final int TOTAL_IDIOMAS = 4;

  /** Número de géneros diferentes. */
  public static final int TOTAL_GENEROS = 6;

  /** Libros publicados en ePubLibre antes de {@link #FECHA_BASE}. */
  public static final int LIBROS_ANTERIORES_FECHA_BASE = 4;

  /** Número de antologías de autor colectivo. */
  public static final int TOTAL_ANTOLOGIAS = 8;

  /** Libro con dos enlaces magnet. */
  public static final String TITULO_CON_DOS_MAGNETS = "El nombre del viento";

  /** Sinopsis del libro con dos enlaces magnet. */
  public static final String SINOPSIS_CON_DOS_MAGNETS = "La historia de Kvothe contada por él mismo.";

  /** Identificador del libro con dos enlaces magnet. */
  public static final int ID_CON_DOS_MAGNETS = 1;

  /** Autor colectivo de las antologías, que el gráfico de autores no muestra. */
  public static final String AUTOR_COLECTIVO = "AA. VV.";

  private static final String ESPANOL = "Español";
  private static final String CATALAN = "Catalán";
  private static final String INGLES = "Inglés";
  private static final String FRANCES = "Francés";
  private static final String ROTHFUSS = "Patrick Rothfuss";
  private static final String RODOREDA = "Mercè Rodoreda";
  private static final String HERBERT = "Frank Herbert";
  private static final String ASIMOV = "Isaac Asimov";
  private static final String CIENCIA_FICCION = "Ciencia ficción";
  private static final String NOVELA = "Novela";

  /**
   * Países de algunos autores, para las pruebas de la columna y el gráfico de
   * países.
   */
  public static final Map<String, String> PAISES_AUTORES = Map.of(RODOREDA, "España", ASIMOV, "Estados Unidos, Rusia", HERBERT, "Estados Unidos",
      "Gabriel García Márquez", "Colombia");

  /** Autores con libros y país conocido en {@link #PAISES_AUTORES}. */
  public static final int TOTAL_AUTORES_CON_PAIS = 4;

  private DatosPruebaE2E() {
  }

  /**
   * Devuelve los libros de prueba en el formato del CSV de ePubLibre.
   *
   * @return lista nueva y modificable de libros
   */
  public static List<LibroCSV> libros() {
    List<LibroCSV> libros = new ArrayList<>();
    libros.add(libro(1, TITULO_CON_DOS_MAGNETS, ROTHFUSS, "Fantasía, Novela", "Crónica del asesino de reyes", 1, ESPANOL, "10-03-2021"));
    libros.add(libro(2, "El temor de un hombre sabio", ROTHFUSS, "Fantasía", "Crónica del asesino de reyes", 2, ESPANOL, "15-06-2022"));
    libros.add(libro(3, "Good Omens", "Terry Pratchett & Neil Gaiman", "Humor, Fantasía", null, null, INGLES, "01-02-2019"));
    libros.add(libro(4, "Mirall trencat", RODOREDA, NOVELA, null, null, CATALAN, "20-11-2018"));
    libros.add(libro(5, "La plaça del Diamant", RODOREDA, NOVELA, null, null, CATALAN, "05-05-2023"));
    libros.add(libro(6, "Dune", HERBERT, CIENCIA_FICCION, "Dune", 1, ESPANOL, "12-12-2020"));
    libros.add(libro(7, "El mesías de Dune", HERBERT, CIENCIA_FICCION, "Dune", 2, ESPANOL, "13-12-2020"));
    libros.add(libro(8, "Fundación", ASIMOV, CIENCIA_FICCION, "Fundación", 1, ESPANOL, "01-01-2021"));
    libros.add(libro(9, "Yo, robot", ASIMOV, "Ciencia ficción, Relatos", null, null, ESPANOL, "02-01-2021"));
    libros.add(libro(10, "The Colour of Magic", "Terry Pratchett", "Humor, Fantasía", "Mundodisco", 1, INGLES, "03-03-2017"));
    libros.add(libro(11, "Cien años de soledad", "Gabriel García Márquez", NOVELA, null, null, ESPANOL, "04-04-2022"));
    libros.add(libro(12, "Le Petit Prince", "Antoine de Saint-Exupéry", "Infantil, Novela", null, null, FRANCES, "05-05-2016"));
    IntStream.rangeClosed(1, TOTAL_ANTOLOGIAS)
        .mapToObj(numero -> libro(12 + numero, "Antología de relatos " + numero, AUTOR_COLECTIVO, "Relatos", "Antologías", numero, ESPANOL,
            String.format("%02d-07-2024", numero)))
        .forEach(libros::add);
    libros.get(0)
        .setMagnetId("0123456789ABCDEF0123456789ABCDEF01234567, 89ABCDEF0123456789ABCDEF0123456789ABCDEF");
    libros.get(0)
        .setSinopsis(SINOPSIS_CON_DOS_MAGNETS);
    return libros;
  }

  private static LibroCSV libro(int id,
      String titulo,
      String autor,
      String generos,
      String coleccion,
      Integer volumen,
      String idioma,
      String fechaPublicacion) {
    LibroCSV libro = new LibroCSV();
    libro.setId(id);
    libro.setTitulo(titulo);
    libro.setAutor(autor);
    libro.setGeneros(generos);
    libro.setColeccion(coleccion);
    libro.setVolumen(volumen == null ? null : BigDecimal.valueOf(volumen));
    libro.setAnyoPublicacion(1950 + id);
    libro.setSinopsis("Sinopsis de " + titulo + ".");
    libro.setPaginas(100 + id);
    libro.setRevision(BigDecimal.ONE);
    libro.setIdioma(idioma);
    libro.setPublicado("P:" + fechaPublicacion);
    libro.setEstado("Disp.");
    libro.setMagnetId(String.format("%040X", id));
    libro.setPortadaCompleta("http://i.imgur.com/portada" + id + ".jpg");
    return libro;
  }
}
