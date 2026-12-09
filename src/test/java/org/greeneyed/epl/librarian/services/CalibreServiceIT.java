package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.greeneyed.epl.librarian.model.LibroCalibre;
import org.greeneyed.epl.librarian.services.CalibreService.CALIBRE_LANGUAGE;
import org.greeneyed.epl.librarian.services.CalibreService.TriFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests de integración de {@link CalibreService} contra una base de datos
 * SQLite con el esquema mínimo de Calibre.
 */
class CalibreServiceIT {

  private static final String UUID_GOOD_OMENS = "0f8b7c2e-3d4a-4b5c-9d6e-7f8091a2b3c4";

  private static final String[] ESQUEMA = {
      "CREATE TABLE books (id INTEGER PRIMARY KEY, title TEXT, series_index REAL NOT NULL DEFAULT 1.0, uuid TEXT)",
      "CREATE TABLE ratings (id INTEGER PRIMARY KEY, rating INTEGER)",
      "CREATE TABLE books_ratings_link (id INTEGER PRIMARY KEY, book INTEGER, rating INTEGER)",
      "CREATE TABLE comments (id INTEGER PRIMARY KEY, book INTEGER, text TEXT)", "CREATE TABLE series (id INTEGER PRIMARY KEY, name TEXT)",
      "CREATE TABLE books_series_link (id INTEGER PRIMARY KEY, book INTEGER, series INTEGER)",
      "CREATE TABLE authors (id INTEGER PRIMARY KEY, name TEXT)",
      "CREATE TABLE books_authors_link (id INTEGER PRIMARY KEY, book INTEGER, author INTEGER)",
      "CREATE TABLE languages (id INTEGER PRIMARY KEY, lang_code TEXT)",
      "CREATE TABLE books_languages_link (id INTEGER PRIMARY KEY, book INTEGER, lang_code INTEGER)",
      "CREATE TABLE identifiers (id INTEGER PRIMARY KEY, book INTEGER, type TEXT, val TEXT)",
      "CREATE TABLE custom_columns (id INTEGER PRIMARY KEY, label TEXT)", "CREATE TABLE tags (id INTEGER PRIMARY KEY, name TEXT)",
      "CREATE TABLE books_tags_link (id INTEGER PRIMARY KEY, book INTEGER, tag INTEGER)" };

  private static final String[] DATOS = {
      "INSERT INTO books VALUES (1, 'Good Omens', 1.0, '" + UUID_GOOD_OMENS + "'), (2, 'Otro libro', 2.5, NULL), (3, 'Libro desconocido', 1.0, NULL)",
      "INSERT INTO ratings VALUES (1, 7)", "INSERT INTO books_ratings_link VALUES (1, 1, 1)",
      "INSERT INTO comments VALUES (1, 1, '<p>Muy <b>divertido</b> &amp; raro</p><p>Segundo párrafo</p>')",
      "INSERT INTO authors VALUES (1, 'Terry Pratchett'), (2, 'Neil Gaiman'), (3, 'Autor Dos')",
      "INSERT INTO books_authors_link VALUES (1, 1, 1), (2, 1, 2), (3, 2, 3), (4, 3, 3)",
      "INSERT INTO languages VALUES (1, 'eng'), (2, 'spa'), (3, 'xxx')", "INSERT INTO books_languages_link VALUES (1, 1, 1), (2, 2, 2), (3, 3, 3)",
      "INSERT INTO identifiers VALUES (1, 2, 'epl', '777')", "INSERT INTO series VALUES (1, 'Serie de prueba')",
      "INSERT INTO books_series_link VALUES (1, 2, 1)", "INSERT INTO tags VALUES (1, 'Humor'), (2, 'Fantasía'), (3, 'Novela')",
      "INSERT INTO books_tags_link VALUES (1, 1, 1), (2, 1, 2), (3, 2, 3)" };

  @TempDir
  File directorioTemporal;

  private File metadata;

  private PreferencesService preferencesService;

  private final List<String> titulosBuscados = new ArrayList<>();

  private final List<CALIBRE_LANGUAGE> idiomasBuscados = new ArrayList<>();

  private final TriFunction<String, String, CALIBRE_LANGUAGE, List<Integer>> busqueda = (titulo,
      autores,
      idioma) -> {
    titulosBuscados.add(titulo);
    idiomasBuscados.add(idioma);
    return "Good Omens".equals(titulo) ? List.of(3) : null;
  };

  @BeforeEach
  void setUp() throws SQLException {
    metadata = new File(directorioTemporal, "metadata.db");
    ejecuta(ESQUEMA);
    ejecuta(DATOS);
    preferencesService = mock(PreferencesService.class);
    when(preferencesService.getBDDCalibre()).thenReturn(Optional.of(metadata));
  }

  private void ejecuta(String... sentencias) throws SQLException {
    try (Connection conexion = DriverManager.getConnection(url()); Statement statement = conexion.createStatement()) {
      for (String sentencia : sentencias) {
        statement.executeUpdate(sentencia);
      }
    }
  }

  private String url() {
    return "jdbc:sqlite:" + metadata.getAbsolutePath();
  }

  private CalibreService creaServicioInicializado() {
    CalibreService calibreService = new CalibreService(preferencesService);
    calibreService.postConstruct();
    return calibreService;
  }

  private List<String> identificadoresEpl(int libro) throws SQLException {
    List<String> resultado = new ArrayList<>();
    try (Connection conexion = DriverManager.getConnection(url());
        Statement statement = conexion.createStatement();
        ResultSet rs = statement.executeQuery("SELECT val FROM identifiers WHERE type = 'epl' AND book = " + libro)) {
      while (rs.next()) {
        resultado.add(rs.getString(1));
      }
    }
    return resultado;
  }

  private static Set<Integer> idsEpl(List<LibroCalibre> librosCalibre) {
    return librosCalibre.stream()
        .flatMap(libro -> libro.getIdsEpl()
            .stream())
        .collect(Collectors.toSet());
  }

  @Test
  void postConstruct_baseDeDatosValida_habilitaIntegracion() {
    assertThat(creaServicioInicializado().isEnabled()).as("La integración se debe habilitar con una BDD válida")
        .isTrue();
  }

  @Test
  void postConstruct_sinBaseDeDatos_noHabilitaIntegracion() {
    when(preferencesService.getBDDCalibre()).thenReturn(Optional.empty());

    CalibreService calibreService = creaServicioInicializado();

    assertThat(calibreService.isEnabled()).as("Sin BDD no hay integración")
        .isFalse();
    assertThat(calibreService.updateLibros(busqueda)).as("Sin integración no hay libros")
        .isEmpty();
    assertThat(titulosBuscados).as("Sin integración no se debe buscar ningún libro")
        .isEmpty();
  }

  @Test
  void updateLibros_librosConYSinIdentificador_devuelveIdentificadoresEpl() {
    Set<Integer> enCalibre = idsEpl(creaServicioInicializado().updateLibros(busqueda));

    assertThat(enCalibre).as("Se deben incluir los identificadores existentes y los encontrados por búsqueda")
        .containsExactlyInAnyOrder(777, 3);
    assertThat(titulosBuscados).as("Solo se deben buscar los libros sin identificador EPL")
        .containsExactlyInAnyOrder("Good Omens", "Libro desconocido");
    assertThat(idiomasBuscados).as("Un idioma desconocido se debe pasar como nulo")
        .containsExactlyInAnyOrder(CALIBRE_LANGUAGE.eng, null);
  }

  @Test
  void updateLibros_modoSoloLectura_noInsertaIdentificadores() throws SQLException {
    when(preferencesService.isUpdatingCalibre()).thenReturn(false);

    creaServicioInicializado().updateLibros(busqueda);

    assertThat(identificadoresEpl(1)).as("En modo solo lectura no se debe modificar Calibre")
        .isEmpty();
  }

  @Test
  void updateLibros_modoActualizacion_insertaIdentificadorEncontrado() throws SQLException {
    when(preferencesService.isUpdatingCalibre()).thenReturn(true);

    creaServicioInicializado().updateLibros(busqueda);

    assertThat(identificadoresEpl(1)).as("Se debe guardar el identificador EPL encontrado en Calibre")
        .containsExactly("3");
  }

  @Test
  void updateLibros_variasCoincidencias_noInsertaIdentificador() throws SQLException {
    when(preferencesService.isUpdatingCalibre()).thenReturn(true);

    Set<Integer> enCalibre = idsEpl(creaServicioInicializado().updateLibros((titulo,
        autores,
        idioma) -> "Good Omens".equals(titulo) ? List.of(3, 4) : null));

    assertThat(enCalibre).as("Todas las coincidencias cuentan como presentes en Calibre")
        .contains(3, 4);
    assertThat(identificadoresEpl(1)).as("Con varias coincidencias no se debe guardar ningún identificador")
        .isEmpty();
  }

  @Test
  void updateLibros_columnaPersonalizadaEpg_usaIdentificadorDeLaColumna() throws SQLException {
    ejecuta("INSERT INTO custom_columns VALUES (5, 'epg_id')", "CREATE TABLE custom_column_5 (id INTEGER PRIMARY KEY, book INTEGER, value TEXT)",
        "INSERT INTO custom_column_5 VALUES (1, 3, '10000123')");

    Set<Integer> enCalibre = idsEpl(creaServicioInicializado().updateLibros(busqueda));

    assertThat(enCalibre).as("El identificador de la columna EPG se debe convertir restando 10000000")
        .containsExactlyInAnyOrder(777, 3, 123);
    assertThat(titulosBuscados).as("El libro con columna EPG no se debe buscar")
        .containsExactly("Good Omens");
  }

  @Test
  void updateLibros_librosConYSinCoincidencia_devuelveTodosLosLibrosDeCalibre() {
    List<LibroCalibre> librosCalibre = creaServicioInicializado().updateLibros(busqueda);

    assertThat(librosCalibre)
        .extracting(LibroCalibre::getIdCalibre, LibroCalibre::getTitulo, LibroCalibre::getAutor, LibroCalibre::getIdioma, LibroCalibre::getIdsEpl)
        .as("Se deben devolver todos los libros de Calibre, con el nombre del idioma o su código si no se reconoce")
        .containsExactlyInAnyOrder(tuple(1, "Good Omens", "Terry Pratchett & Neil Gaiman", "Inglés", List.of(3)),
            tuple(2, "Otro libro", "Autor Dos", "Español", List.of(777)), tuple(3, "Libro desconocido", "Autor Dos", "xxx", List.of()));
  }

  @Test
  void updateLibros_librosConEtiquetas_devuelveLasEtiquetasComoGeneros() {
    List<LibroCalibre> librosCalibre = creaServicioInicializado().updateLibros(busqueda);

    assertThat(librosCalibre).extracting(LibroCalibre::getIdCalibre, libro -> Set.copyOf(libro.getListaGeneros()), LibroCalibre::getAutor)
        .as("Las etiquetas son los géneros, sin repetir los autores del libro")
        .containsExactlyInAnyOrder(tuple(1, Set.of("Humor", "Fantasía"), "Terry Pratchett & Neil Gaiman"), tuple(2, Set.of("Novela"), "Autor Dos"),
            tuple(3, Set.of(), "Autor Dos"));
  }

  @Test
  void updateLibros_etiquetasIgnoradasEnPreferencias_noLasDevuelveComoGeneros() {
    when(preferencesService.getEtiquetasCalibreIgnoradas()).thenReturn(Set.of("FANTASIA", "Novela"));

    List<LibroCalibre> librosCalibre = creaServicioInicializado().updateLibros(busqueda);

    assertThat(librosCalibre).extracting(LibroCalibre::getIdCalibre, LibroCalibre::getGeneros)
        .as("Las etiquetas ignoradas no son géneros; si no queda ninguna, el libro no tiene géneros")
        .containsExactlyInAnyOrder(tuple(1, "Humor"), tuple(2, null), tuple(3, null));
  }

  @Test
  void updateLibros_columnaPersonalizadaEpgConEtiquetas_devuelveLasEtiquetasComoGeneros() throws SQLException {
    ejecuta("INSERT INTO custom_columns VALUES (5, 'epg_id')", "CREATE TABLE custom_column_5 (id INTEGER PRIMARY KEY, book INTEGER, value TEXT)");

    List<LibroCalibre> librosCalibre = creaServicioInicializado().updateLibros(busqueda);

    assertThat(librosCalibre).filteredOn(libro -> libro.getIdCalibre() == 2)
        .extracting(LibroCalibre::getGeneros)
        .as("La consulta con la columna EPG también lee las etiquetas")
        .containsExactly("Novela");
  }

  @Test
  void updateLibros_libroEnSerie_devuelveColeccionYVolumen() {
    List<LibroCalibre> librosCalibre = creaServicioInicializado().updateLibros(busqueda);

    assertThat(librosCalibre).extracting(LibroCalibre::getIdCalibre, LibroCalibre::getColeccionCompleta)
        .as("La serie de Calibre es la colección, con el índice como volumen; sin serie no hay colección")
        .containsExactlyInAnyOrder(tuple(1, null), tuple(2, "Serie de prueba [2.5]"), tuple(3, null));
  }

  @Test
  void updateLibros_libroConPuntuacionYNotas_devuelveUuidPuntuacionEnEstrellasYNotasEnTextoPlano() {
    List<LibroCalibre> librosCalibre = creaServicioInicializado().updateLibros(busqueda);

    LibroCalibre goodOmens = librosCalibre.stream()
        .filter(libro -> libro.getIdCalibre() == 1)
        .findFirst()
        .orElseThrow();
    assertThat(goodOmens.getUuid()).as("Uuid de Calibre")
        .isEqualTo(UUID_GOOD_OMENS);
    assertThat(goodOmens.getPuntuacionCalibre()).as("La puntuación de Calibre (0-10) se convierte a estrellas")
        .isEqualByComparingTo("3.5");
    assertThat(goodOmens.getNotasCalibre()).as("Las notas de Calibre se convierten a texto plano")
        .isEqualTo("Muy divertido & raro\nSegundo párrafo");
    assertThat(librosCalibre).filteredOn(libro -> libro.getIdCalibre() != 1)
        .as("Los libros sin puntuación ni notas no tienen ninguna")
        .allSatisfy(libro -> {
          assertThat(libro.getPuntuacionCalibre()).isNull();
          assertThat(libro.getNotasCalibre()).isNull();
        });
  }
}
