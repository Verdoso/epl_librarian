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
 * Tests d'integració de {@link CalibreService} contra una base de dades SQLite
 * amb l'esquema mínim de Calibre.
 */
class CalibreServiceIT {

  private static final String[] ESQUEMA = { "CREATE TABLE books (id INTEGER PRIMARY KEY, title TEXT)",
      "CREATE TABLE authors (id INTEGER PRIMARY KEY, name TEXT)",
      "CREATE TABLE books_authors_link (id INTEGER PRIMARY KEY, book INTEGER, author INTEGER)",
      "CREATE TABLE languages (id INTEGER PRIMARY KEY, lang_code TEXT)",
      "CREATE TABLE books_languages_link (id INTEGER PRIMARY KEY, book INTEGER, lang_code INTEGER)",
      "CREATE TABLE identifiers (id INTEGER PRIMARY KEY, book INTEGER, type TEXT, val TEXT)",
      "CREATE TABLE custom_columns (id INTEGER PRIMARY KEY, label TEXT)" };

  private static final String[] DADES = { "INSERT INTO books VALUES (1, 'Good Omens'), (2, 'Otro libro'), (3, 'Llibre desconegut')",
      "INSERT INTO authors VALUES (1, 'Terry Pratchett'), (2, 'Neil Gaiman'), (3, 'Autor Dos')",
      "INSERT INTO books_authors_link VALUES (1, 1, 1), (2, 1, 2), (3, 2, 3), (4, 3, 3)",
      "INSERT INTO languages VALUES (1, 'eng'), (2, 'spa'), (3, 'xxx')", "INSERT INTO books_languages_link VALUES (1, 1, 1), (2, 2, 2), (3, 3, 3)",
      "INSERT INTO identifiers VALUES (1, 2, 'epl', '777')" };

  @TempDir
  File directoriTemporal;

  private File metadata;

  private PreferencesService preferencesService;

  private final List<String> titolsCercats = new ArrayList<>();

  private final List<CALIBRE_LANGUAGE> idiomesCercats = new ArrayList<>();

  private final TriFunction<String, String, CALIBRE_LANGUAGE, List<Integer>> cerca = (titulo,
      autores,
      idioma) -> {
    titolsCercats.add(titulo);
    idiomesCercats.add(idioma);
    return "Good Omens".equals(titulo) ? List.of(3) : null;
  };

  @BeforeEach
  void setUp() throws SQLException {
    metadata = new File(directoriTemporal, "metadata.db");
    executa(ESQUEMA);
    executa(DADES);
    preferencesService = mock(PreferencesService.class);
    when(preferencesService.getBDDCalibre()).thenReturn(Optional.of(metadata));
  }

  private void executa(String... sentencies) throws SQLException {
    try (Connection connexio = DriverManager.getConnection(url()); Statement statement = connexio.createStatement()) {
      for (String sentencia : sentencies) {
        statement.executeUpdate(sentencia);
      }
    }
  }

  private String url() {
    return "jdbc:sqlite:" + metadata.getAbsolutePath();
  }

  private CalibreService creaServeiInicialitzat() {
    CalibreService calibreService = new CalibreService(preferencesService);
    calibreService.postConstruct();
    return calibreService;
  }

  private List<String> identificadorsEpl(int llibre) throws SQLException {
    List<String> resultat = new ArrayList<>();
    try (Connection connexio = DriverManager.getConnection(url());
        Statement statement = connexio.createStatement();
        ResultSet rs = statement.executeQuery("SELECT val FROM identifiers WHERE type = 'epl' AND book = " + llibre)) {
      while (rs.next()) {
        resultat.add(rs.getString(1));
      }
    }
    return resultat;
  }

  @Test
  void postConstruct_baseDeDadesValida_habilitaIntegracio() {
    assertThat(creaServeiInicialitzat().isEnabled()).as("La integració s'ha d'habilitar amb una BDD vàlida")
        .isTrue();
  }

  @Test
  void postConstruct_senseBaseDeDades_noHabilitaIntegracio() {
    when(preferencesService.getBDDCalibre()).thenReturn(Optional.empty());

    CalibreService calibreService = creaServeiInicialitzat();

    assertThat(calibreService.isEnabled()).as("Sense BDD no hi ha integració")
        .isFalse();
    assertThat(calibreService.updateLibros(cerca)).as("Sense integració no hi ha llibres")
        .isEmpty();
    assertThat(titolsCercats).as("Sense integració no s'ha de cercar cap llibre")
        .isEmpty();
  }

  @Test
  void updateLibros_llibresAmbISenseIdentificador_retornaIdentificadorsEpl() {
    Set<Integer> enCalibre = creaServeiInicialitzat().updateLibros(cerca);

    assertThat(enCalibre).as("S'han d'incloure els identificadors existents i els trobats per cerca")
        .containsExactlyInAnyOrder(777, 3);
    assertThat(titolsCercats).as("Només s'han de cercar els llibres sense identificador EPL")
        .containsExactlyInAnyOrder("Good Omens", "Llibre desconegut");
    assertThat(idiomesCercats).as("Un idioma desconegut s'ha de passar com a nul")
        .containsExactlyInAnyOrder(CALIBRE_LANGUAGE.eng, null);
  }

  @Test
  void updateLibros_modeNomesLectura_noInsereixIdentificadors() throws SQLException {
    when(preferencesService.isUpdatingCalibre()).thenReturn(false);

    creaServeiInicialitzat().updateLibros(cerca);

    assertThat(identificadorsEpl(1)).as("En mode només lectura no s'ha de modificar Calibre")
        .isEmpty();
  }

  @Test
  void updateLibros_modeActualitzacio_insereixIdentificadorTrobat() throws SQLException {
    when(preferencesService.isUpdatingCalibre()).thenReturn(true);

    creaServeiInicialitzat().updateLibros(cerca);

    assertThat(identificadorsEpl(1)).as("S'ha de desar l'identificador EPL trobat a Calibre")
        .containsExactly("3");
  }

  @Test
  void updateLibros_diversesCoincidencies_noInsereixIdentificador() throws SQLException {
    when(preferencesService.isUpdatingCalibre()).thenReturn(true);

    Set<Integer> enCalibre = creaServeiInicialitzat().updateLibros((titulo,
        autores,
        idioma) -> "Good Omens".equals(titulo) ? List.of(3, 4) : null);

    assertThat(enCalibre).as("Totes les coincidències compten com a presents a Calibre")
        .contains(3, 4);
    assertThat(identificadorsEpl(1)).as("Amb diverses coincidències no s'ha de desar cap identificador")
        .isEmpty();
  }

  @Test
  void updateLibros_columnaPersonalitzadaEpg_usaIdentificadorDeLaColumna() throws SQLException {
    executa("INSERT INTO custom_columns VALUES (5, 'epg_id')", "CREATE TABLE custom_column_5 (id INTEGER PRIMARY KEY, book INTEGER, value TEXT)",
        "INSERT INTO custom_column_5 VALUES (1, 3, '10000123')");

    Set<Integer> enCalibre = creaServeiInicialitzat().updateLibros(cerca);

    assertThat(enCalibre).as("L'identificador de la columna EPG s'ha de convertir restant 10000000")
        .containsExactlyInAnyOrder(777, 3, 123);
    assertThat(titolsCercats).as("El llibre amb columna EPG no s'ha de cercar")
        .containsExactly("Good Omens");
  }
}
