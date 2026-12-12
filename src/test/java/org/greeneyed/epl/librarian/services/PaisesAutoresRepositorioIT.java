package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.File;
import java.time.LocalDateTime;
import java.util.List;

import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests de integración de {@link PaisesAutoresRepositorio} contra una base de
 * datos SQLite en un directorio temporal.
 */
class PaisesAutoresRepositorioIT {

  private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 10, 12, 0);

  @TempDir
  File directorioDatos;

  private PaisesAutoresRepositorio repositorio;

  @BeforeEach
  void setUp() {
    PreferencesService preferencesService = mock(PreferencesService.class);
    when(preferencesService.getDirectorioDatos()).thenReturn(directorioDatos);
    repositorio = new PaisesAutoresRepositorio(new BaseDatosLibrarian(preferencesService));
  }

  private static PaisAutor encontrado(String nombre,
      String pais) {
    return new PaisAutor(nombre, "Q1", pais, EstadoPaisAutor.ENCONTRADO, AHORA);
  }

  @Test
  void leeTodos_sinBaseDeDatos_devuelveVacioSinCrearla() {
    assertThat(repositorio.leeTodos()).as("Sin base de datos no hay países")
        .isEmpty();
    assertThat(new File(directorioDatos, BaseDatosLibrarian.NOMBRE_BDD)).as("Leer no debe crear la base de datos")
        .doesNotExist();
  }

  @Test
  void guardaBusqueda_variosAutores_seLeenIgual() {
    PaisAutor asimov = encontrado("Isaac Asimov", "Estados Unidos, Rusia Soviética");
    PaisAutor smith = new PaisAutor("John Smith", null, null, EstadoPaisAutor.AMBIGUO, AHORA);

    repositorio.guardaBusqueda(List.of(asimov, smith));

    assertThat(repositorio.leeTodos()).as("Todos los datos se guardan y se leen")
        .containsOnlyKeys("Isaac Asimov", "John Smith")
        .containsEntry("Isaac Asimov", asimov)
        .containsEntry("John Smith", smith);
  }

  @Test
  void guardaBusqueda_autorYaGuardado_loSustituye() {
    repositorio.guardaBusqueda(List.of(new PaisAutor("Mercè Rodoreda", null, null, EstadoPaisAutor.NO_ENCONTRADO, AHORA.minusDays(100))));

    repositorio.guardaBusqueda(List.of(encontrado("Mercè Rodoreda", "España")));

    assertThat(repositorio.leeTodos()
        .get("Mercè Rodoreda")).as("La nueva búsqueda sustituye a la anterior")
        .isEqualTo(encontrado("Mercè Rodoreda", "España"));
  }

  @Test
  void guardaBusqueda_autorConPaisManual_noLoSustituye() {
    PaisAutor manual = new PaisAutor("Isaac Asimov", null, "Rusia", EstadoPaisAutor.MANUAL, AHORA);
    repositorio.guardaManual(manual);

    repositorio.guardaBusqueda(List.of(encontrado("Isaac Asimov", "Estados Unidos")));

    assertThat(repositorio.leeTodos()
        .get("Isaac Asimov")).as("Una búsqueda no pisa un país fijado a mano")
        .isEqualTo(manual);
  }

  @Test
  void guardaManual_autorEncontrado_loSustituye() {
    repositorio.guardaBusqueda(List.of(encontrado("Isaac Asimov", "Estados Unidos")));
    PaisAutor manual = new PaisAutor("Isaac Asimov", null, "Rusia", EstadoPaisAutor.MANUAL, AHORA);

    repositorio.guardaManual(manual);

    assertThat(repositorio.leeTodos()
        .get("Isaac Asimov")).as("El país manual sustituye al encontrado")
        .isEqualTo(manual);
  }

  @Test
  void borra_autorGuardado_dejaDeEstarGuardado() {
    repositorio.guardaBusqueda(List.of(encontrado("Isaac Asimov", "Estados Unidos"), encontrado("Mercè Rodoreda", "España")));

    repositorio.borra("Isaac Asimov");

    assertThat(repositorio.leeTodos()).as("Solo se borra el autor indicado")
        .containsOnlyKeys("Mercè Rodoreda");
  }

  @Test
  void lee_algunosNombres_devuelveSoloLosGuardadosDeEsosNombres() {
    repositorio.guardaBusqueda(List.of(encontrado("Isaac Asimov", "Estados Unidos"), encontrado("Mercè Rodoreda", "España")));

    assertThat(repositorio.lee(List.of("Mercè Rodoreda", "Desconocido"))).as("Solo los nombres pedidos que están guardados")
        .containsOnlyKeys("Mercè Rodoreda");
    assertThat(repositorio.lee(List.of())).as("Sin nombres no hay resultados")
        .isEmpty();
  }
}
