package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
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

  private static final String[] ESQUEMA = { "CREATE TABLE books (id INTEGER PRIMARY KEY, title TEXT)",
      "CREATE TABLE authors (id INTEGER PRIMARY KEY, name TEXT)",
      "CREATE TABLE books_authors_link (id INTEGER PRIMARY KEY, book INTEGER, author INTEGER)",
      "CREATE TABLE languages (id INTEGER PRIMARY KEY, lang_code TEXT)",
      "CREATE TABLE books_languages_link (id INTEGER PRIMARY KEY, book INTEGER, lang_code INTEGER)",
      "CREATE TABLE identifiers (id INTEGER PRIMARY KEY, book INTEGER, type TEXT, val TEXT)",
      "CREATE TABLE custom_columns (id INTEGER PRIMARY KEY, label TEXT)" };

  private static final String[] DATOS = { "INSERT INTO books VALUES (1, 'Good Omens'), (2, 'Otro libro'), (3, 'Libro desconocido')",
      "INSERT INTO authors VALUES (1, 'Terry Pratchett'), (2, 'Neil Gaiman'), (3, 'Autor Dos')",
      "INSERT INTO books_authors_link VALUES (1, 1, 1), (2, 1, 2), (3, 2, 3), (4, 3, 3)",
      "INSERT INTO languages VALUES (1, 'eng'), (2, 'spa'), (3, 'xxx')", "INSERT INTO books_languages_link VALUES (1, 1, 1), (2, 2, 2), (3, 3, 3)",
      "INSERT INTO identifiers VALUES (1, 2, 'epl', '777')" };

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
    Set<Integer> enCalibre = creaServicioInicializado().updateLibros(busqueda);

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

    Set<Integer> enCalibre = creaServicioInicializado().updateLibros((titulo,
        autores,
        idioma) -> "Good Omens".equals(titulo) ? List.of(3, 4) : null);

    assertThat(enCalibre).as("Todas las coincidencias cuentan como presentes en Calibre")
        .contains(3, 4);
    assertThat(identificadoresEpl(1)).as("Con varias coincidencias no se debe guardar ningún identificador")
        .isEmpty();
  }

  @Test
  void updateLibros_columnaPersonalizadaEpg_usaIdentificadorDeLaColumna() throws SQLException {
    ejecuta("INSERT INTO custom_columns VALUES (5, 'epg_id')", "CREATE TABLE custom_column_5 (id INTEGER PRIMARY KEY, book INTEGER, value TEXT)",
        "INSERT INTO custom_column_5 VALUES (1, 3, '10000123')");

    Set<Integer> enCalibre = creaServicioInicializado().updateLibros(busqueda);

    assertThat(enCalibre).as("El identificador de la columna EPG se debe convertir restando 10000000")
        .containsExactlyInAnyOrder(777, 3, 123);
    assertThat(titulosBuscados).as("El libro con columna EPG no se debe buscar")
        .containsExactly("Good Omens");
  }
}
