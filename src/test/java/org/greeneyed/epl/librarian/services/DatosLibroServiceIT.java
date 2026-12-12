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
import java.util.Map;

import org.greeneyed.epl.librarian.model.DatosLibro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests de integración de {@link DatosLibroService} contra una base de datos
 * SQLite en un directorio temporal.
 */
class DatosLibroServiceIT {

  private static final String UUID_1 = "11111111-1111-1111-1111-111111111111";
  private static final String UUID_2 = "22222222-2222-2222-2222-222222222222";

  @TempDir
  File directorioDatos;

  private PreferencesService preferencesService;

  private DatosLibroService datosLibroService;

  @BeforeEach
  void setUp() {
    preferencesService = mock(PreferencesService.class);
    when(preferencesService.getDirectorioDatos()).thenReturn(directorioDatos);
    datosLibroService = new DatosLibroService(new BaseDatosLibrarian(preferencesService));
  }

  private File ficheroBdd() {
    return new File(directorioDatos, BaseDatosLibrarian.NOMBRE_BDD);
  }

  private List<Integer> versionesEsquema() throws SQLException {
    try (Connection con = DriverManager.getConnection("jdbc:sqlite:" + ficheroBdd().getAbsolutePath());
        Statement st = con.createStatement();
        ResultSet rs = st.executeQuery("SELECT version FROM version_esquema ORDER BY version")) {
      List<Integer> versiones = new ArrayList<>();
      while (rs.next()) {
        versiones.add(rs.getInt(1));
      }
      return versiones;
    }
  }

  @Test
  void obtener_sinBaseDeDatos_devuelveVacioSinCrearla() {
    Map<String, DatosLibro> datos = datosLibroService.obtener(List.of(UUID_1));

    assertThat(datos).as("Sin datos guardados no hay datos")
        .isEmpty();
    assertThat(ficheroBdd()).as("Leer no debe crear la base de datos")
        .doesNotExist();
  }

  @Test
  void guardar_datosNuevos_seLeenDespues() {
    DatosLibro guardados = datosLibroService.guardar(UUID_1, 3, new DatosLibro(4, " Muy bueno "));

    assertThat(guardados).as("Se devuelven los datos normalizados")
        .isEqualTo(new DatosLibro(4, "Muy bueno"));
    assertThat(datosLibroService.obtener(List.of(UUID_1, UUID_2))).as("Solo el libro guardado tiene datos")
        .containsExactly(Map.entry(UUID_1, new DatosLibro(4, "Muy bueno")));
  }

  @Test
  void guardar_datosExistentes_losSustituye() {
    datosLibroService.guardar(UUID_1, 3, new DatosLibro(4, "Primera nota"));

    datosLibroService.guardar(UUID_1, 3, new DatosLibro(2, null));

    assertThat(datosLibroService.obtener(List.of(UUID_1))).as("Los nuevos datos sustituyen a los anteriores")
        .containsExactly(Map.entry(UUID_1, new DatosLibro(2, null)));
  }

  @Test
  void guardar_datosVacios_borraLosDatos() {
    datosLibroService.guardar(UUID_1, null, new DatosLibro(4, "Nota"));

    DatosLibro guardados = datosLibroService.guardar(UUID_1, null, new DatosLibro(0, " "));

    assertThat(guardados).as("Sin datos no se devuelve nada")
        .isNull();
    assertThat(datosLibroService.obtener(List.of(UUID_1))).as("Los datos se deben borrar")
        .isEmpty();
  }

  @Test
  void guardar_variasInstancias_creaEsquemaUnaSolaVez() throws SQLException {
    datosLibroService.guardar(UUID_1, null, new DatosLibro(1, null));
    DatosLibroService otraInstancia = new DatosLibroService(new BaseDatosLibrarian(preferencesService));

    otraInstancia.guardar(UUID_2, null, new DatosLibro(5, null));

    assertThat(versionesEsquema()).as("Cada migración se aplica una sola vez")
        .containsExactly(1, 2, 3);
    assertThat(otraInstancia.obtener(List.of(UUID_1, UUID_2))).as("Los datos persisten entre instancias")
        .hasSize(2);
  }

  @Test
  void obtenerTodos_variosLibrosGuardados_devuelveLosDeTodos() {
    datosLibroService.guardar(UUID_1, null, new DatosLibro(4, null));
    datosLibroService.guardar(UUID_2, 7, new DatosLibro(null, "Nota"));

    assertThat(datosLibroService.obtenerTodos()).as("Se devuelven los datos de todos los libros")
        .containsOnly(Map.entry(UUID_1, new DatosLibro(4, null)), Map.entry(UUID_2, new DatosLibro(null, "Nota")));
  }

  @Test
  void obtenerTodos_sinBaseDeDatos_devuelveVacioSinCrearla() {
    assertThat(datosLibroService.obtenerTodos()).as("Sin datos guardados no hay datos")
        .isEmpty();
    assertThat(ficheroBdd()).as("Leer no debe crear la base de datos")
        .doesNotExist();
  }
}
