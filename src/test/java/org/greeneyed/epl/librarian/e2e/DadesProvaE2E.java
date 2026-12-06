package org.greeneyed.epl.librarian.e2e;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.greeneyed.epl.librarian.services.EplCSVProcessor.LibroCSV;

/**
 * Biblioteca de prova dels tests e2e: prou llibres per tenir dues pàgines a la
 * taula principal (15 per pàgina), autors compartits, diversos idiomes i
 * gèneres, col·leccions i llibres anteriors i posteriors a la data base de
 * novetats.
 */
public final class DadesProvaE2E {

  /** Data de l'última actualització de la biblioteca que mostra el sumari. */
  public static final LocalDateTime DATA_ACTUALITZACIO = LocalDateTime.of(2026, 4, 28, 10, 30);

  /** Data base de novetats amb què comença cada test. */
  public static final LocalDate DATA_BASE = LocalDate.of(2020, 1, 1);

  /** Nombre total de llibres. */
  public static final int TOTAL_LLIBRES = 20;

  /** Nombre d'autors diferents (els coautors compten per separat). */
  public static final int TOTAL_AUTORS = 9;

  /** Nombre d'idiomes diferents. */
  public static final int TOTAL_IDIOMES = 4;

  /** Nombre de gèneres diferents. */
  public static final int TOTAL_GENERES = 6;

  /** Llibres publicats a ePubLibre abans de {@link #DATA_BASE}. */
  public static final int LLIBRES_ANTERIORS_DATA_BASE = 4;

  /** Nombre d'antologies d'autor col·lectiu. */
  public static final int TOTAL_ANTOLOGIES = 8;

  /** Llibre amb dos enllaços magnet. */
  public static final String TITOL_AMB_DOS_MAGNETS = "El nombre del viento";

  /** Sinopsi del llibre amb dos enllaços magnet. */
  public static final String SINOPSI_AMB_DOS_MAGNETS = "La historia de Kvothe contada por él mismo.";

  /** Identificador del llibre amb dos enllaços magnet. */
  public static final int ID_AMB_DOS_MAGNETS = 1;

  /** Autor col·lectiu de les antologies, que el gràfic d'autors no mostra. */
  public static final String AUTOR_COLLECTIU = "AA. VV.";

  private static final String ESPANYOL = "Español";
  private static final String CATALA = "Catalán";
  private static final String ANGLES = "Inglés";
  private static final String FRANCES = "Francés";
  private static final String ROTHFUSS = "Patrick Rothfuss";
  private static final String RODOREDA = "Mercè Rodoreda";
  private static final String HERBERT = "Frank Herbert";
  private static final String ASIMOV = "Isaac Asimov";
  private static final String CIENCIA_FICCIO = "Ciencia ficción";
  private static final String NOVELA = "Novela";

  private DadesProvaE2E() {
  }

  /**
   * Retorna els llibres de prova en el format del CSV d'ePubLibre.
   *
   * @return llista nova i modificable de llibres
   */
  public static List<LibroCSV> llibres() {
    List<LibroCSV> llibres = new ArrayList<>();
    llibres.add(llibre(1, TITOL_AMB_DOS_MAGNETS, ROTHFUSS, "Fantasía, Novela", "Crónica del asesino de reyes", 1, ESPANYOL, "10-03-2021"));
    llibres.add(llibre(2, "El temor de un hombre sabio", ROTHFUSS, "Fantasía", "Crónica del asesino de reyes", 2, ESPANYOL, "15-06-2022"));
    llibres.add(llibre(3, "Good Omens", "Terry Pratchett & Neil Gaiman", "Humor, Fantasía", null, null, ANGLES, "01-02-2019"));
    llibres.add(llibre(4, "Mirall trencat", RODOREDA, NOVELA, null, null, CATALA, "20-11-2018"));
    llibres.add(llibre(5, "La plaça del Diamant", RODOREDA, NOVELA, null, null, CATALA, "05-05-2023"));
    llibres.add(llibre(6, "Dune", HERBERT, CIENCIA_FICCIO, "Dune", 1, ESPANYOL, "12-12-2020"));
    llibres.add(llibre(7, "El mesías de Dune", HERBERT, CIENCIA_FICCIO, "Dune", 2, ESPANYOL, "13-12-2020"));
    llibres.add(llibre(8, "Fundación", ASIMOV, CIENCIA_FICCIO, "Fundación", 1, ESPANYOL, "01-01-2021"));
    llibres.add(llibre(9, "Yo, robot", ASIMOV, "Ciencia ficción, Relatos", null, null, ESPANYOL, "02-01-2021"));
    llibres.add(llibre(10, "The Colour of Magic", "Terry Pratchett", "Humor, Fantasía", "Mundodisco", 1, ANGLES, "03-03-2017"));
    llibres.add(llibre(11, "Cien años de soledad", "Gabriel García Márquez", NOVELA, null, null, ESPANYOL, "04-04-2022"));
    llibres.add(llibre(12, "Le Petit Prince", "Antoine de Saint-Exupéry", "Infantil, Novela", null, null, FRANCES, "05-05-2016"));
    IntStream.rangeClosed(1, TOTAL_ANTOLOGIES)
        .mapToObj(numero -> llibre(12 + numero, "Antología de relatos " + numero, AUTOR_COLLECTIU, "Relatos", "Antologías", numero, ESPANYOL,
            String.format("%02d-07-2024", numero)))
        .forEach(llibres::add);
    llibres.get(0)
        .setMagnetId("0123456789ABCDEF0123456789ABCDEF01234567, 89ABCDEF0123456789ABCDEF0123456789ABCDEF");
    llibres.get(0)
        .setSinopsis(SINOPSI_AMB_DOS_MAGNETS);
    return llibres;
  }

  private static LibroCSV llibre(int id,
      String titol,
      String autor,
      String generes,
      String coleccio,
      Integer volum,
      String idioma,
      String dataPublicacio) {
    LibroCSV llibre = new LibroCSV();
    llibre.setId(id);
    llibre.setTitulo(titol);
    llibre.setAutor(autor);
    llibre.setGeneros(generes);
    llibre.setColeccion(coleccio);
    llibre.setVolumen(volum == null ? null : BigDecimal.valueOf(volum));
    llibre.setAnyoPublicacion(1950 + id);
    llibre.setSinopsis("Sinopsis de " + titol + ".");
    llibre.setPaginas(100 + id);
    llibre.setRevision(BigDecimal.ONE);
    llibre.setIdioma(idioma);
    llibre.setPublicado("P:" + dataPublicacio);
    llibre.setEstado("Disp.");
    llibre.setMagnetId(String.format("%040X", id));
    llibre.setPortadaCompleta("http://i.imgur.com/portada" + id + ".jpg");
    return llibre;
  }
}
